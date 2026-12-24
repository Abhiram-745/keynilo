package app.safetykeyboard.detect

/**
 * Offline inspection for phishing links and spoofed email senders.
 *
 * Pure Kotlin, zero network calls, zero message logging. Runs alongside the regex rules so scams in
 * unfamiliar email clients, DMs, or QR codes are caught even before the local LLM finishes loading.
 */
object LinkInspector {
    data class Result(val verdict: Verdict?, val highlights: List<IntRange>)

    private data class Brand(val token: String, val label: String, val domains: Set<String>, val short: Boolean = false)

    // UK-first and common global impersonation targets. Official domains (and their subdomains) are never flagged.
    private val BRANDS = listOf(
        Brand("hmrc", "hmrc", setOf("gov.uk")),
        Brand("govuk", "gov.uk", setOf("gov.uk")),
        Brand("dvla", "dvla", setOf("gov.uk")),
        Brand("nhs", "nhs", setOf("nhs.uk", "nhs.net")),
        Brand("royalmail", "royal mail", setOf("royalmail.com", "royalmailgroup.com")),
        Brand("postoffice", "post office", setOf("postoffice.co.uk")),
        Brand("evri", "evri", setOf("evri.com")),
        Brand("dpd", "dpd", setOf("dpd.co.uk", "dpd.com", "dpdlocal.co.uk")),
        Brand("parcelforce", "parcelforce", setOf("parcelforce.com")),
        Brand("fedex", "fedex", setOf("fedex.com")),
        Brand("dhl", "dhl", setOf("dhl.com", "dhl.co.uk")),
        Brand("ups", "ups", setOf("ups.com"), short = true),
        Brand("barclays", "barclays", setOf("barclays.co.uk", "barclays.com")),
        Brand("hsbc", "hsbc", setOf("hsbc.co.uk", "hsbc.com")),
        Brand("lloyds", "lloyds", setOf("lloydsbank.com", "lloydsbankinggroup.com")),
        Brand("natwest", "natwest", setOf("natwest.com")),
        Brand("santander", "santander", setOf("santander.co.uk", "santander.com")),
        Brand("monzo", "monzo", setOf("monzo.com")),
        Brand("starling", "starling", setOf("starlingbank.com")),
        Brand("revolut", "revolut", setOf("revolut.com")),
        Brand("nationwide", "nationwide", setOf("nationwide.co.uk")),
        Brand("halifax", "halifax", setOf("halifax.co.uk")),
        Brand("tsb", "tsb", setOf("tsb.co.uk"), short = true),
        Brand("paypal", "paypal", setOf("paypal.com", "paypal.co.uk")),
        Brand("amazon", "amazon", setOf("amazon.co.uk", "amazon.com", "amzn.to", "amzn.eu")),
        Brand("apple", "apple", setOf("apple.com", "icloud.com")),
        Brand("icloud", "icloud", setOf("icloud.com", "apple.com")),
        Brand("microsoft", "microsoft", setOf("microsoft.com", "live.com", "outlook.com", "office.com", "office365.com")),
        Brand("google", "google", setOf("google.com", "google.co.uk", "googleapis.com")),
        Brand("netflix", "netflix", setOf("netflix.com")),
        Brand("vodafone", "vodafone", setOf("vodafone.co.uk", "vodafone.com")),
        Brand("virginmedia", "virgin media", setOf("virginmedia.com")),
        Brand("tvlicensing", "tv licensing", setOf("tvlicensing.co.uk")),
        Brand("britishgas", "british gas", setOf("britishgas.co.uk")),
        Brand("octopus", "octopus energy", setOf("octopus.energy")),
        Brand("ee", "ee", setOf("ee.co.uk"), short = true),
        Brand("o2", "o2", setOf("o2.co.uk"), short = true),
        Brand("bt", "bt", setOf("bt.com", "btgroup.com"), short = true),
        Brand("sky", "sky", setOf("sky.com"), short = true),
    )

    private val SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "rb.gy", "is.gd", "cutt.ly", "t.ly", "ow.ly",
        "shorturl.at", "rebrand.ly", "tiny.cc", "v.gd", "goo.gl", "buff.ly",
    )

    private val RISKY_TLDS = setOf(
        "xyz", "top", "click", "icu", "buzz", "rest", "vip", "gq", "tk", "ml", "cf", "ga", "site", "online", "live", "support",
    )

    private val PRESSURE_CUE = Regex(
        """(?i)\b(verif(y|ication)|log ?in|sign ?in|account|suspend(ed)?|locked|blocked|parcel|redeliver\w*|delivery|fee|tax|refund|rebate|hmrc|bank|card|code|pin|pass(word|code)|urgent\w*|immediately|expire\w*|unpaid|fine|penalty|invoice|claim|prize|confirm|update|security|alert)\b""",
    )

    private val PATH_CUE = Regex(
        """(?i)/(login|signin|sign-in|verify|account|secure|bank|refund|parcel|redeliver|pay|update|billing|auth|reset|confirm)\b""",
    )

    private val SCHEME_URL = Regex("""(?i)\b[a-z][a-z0-9+.-]*://([^\s/:?#@]+)(?::\d+)?([^\s]*)""")
    private val BARE_URL = Regex(
        """(?i)(?<![@/\w.-])((?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+(?:co\.uk|gov\.uk|org\.uk|nhs\.uk|com|net|org|uk|io|me|app|xyz|top|site|online|info|click|link|live|shop|vip|icu|buzz|rest|pro|cc|ly|gd|is|to|at|energy|support))(?::\d+)?(/[^\s]*)?(?=$|[\s,.;:!?)])""",
    )
    private val IPV4 = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")
    private val ANGLE_EMAIL = Regex("""([^<>\n]{2,80})<\s*[^@\s<>]+@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})\s*>""")
    private val HOST_LURE = Regex("""(?i)(verify|login|signin|secure|refund|redeliver|parcel|billing|account|update|support|helpdesk|alert|pay|tax|claim|auth|unlock|suspended)""")

    fun inspect(raw: String, direction: Direction, sender: String = ""): Result {
        if (raw.isBlank() && sender.isBlank()) return Result(null, emptyList())
        val pressure = PRESSURE_CUE.containsMatchIn(raw)
        val reasons = linkedSetOf<String>()
        val marks = mutableListOf<IntRange>()
        var severe = false

        // 1. URLs inside the message text (explicit scheme and bare domains).
        val seenRanges = mutableListOf<IntRange>()
        for (match in SCHEME_URL.findAll(raw)) {
            val range = match.range
            seenRanges += range
            val host = match.groupValues[1].lowercase().trimEnd('.')
            val path = match.groupValues[2]
            checkHost(host, path, pressure)?.let { (reason, isSevere) ->
                reasons += reason
                severe = severe || isSevere
                marks += range
            }
        }
        for (match in BARE_URL.findAll(raw)) {
            val range = match.range
            if (seenRanges.any { range.first in it || range.last in it }) continue
            val host = match.groupValues[1].lowercase().trimEnd('.')
            val path = match.groupValues[2]
            checkHost(host, path, pressure)?.let { (reason, isSevere) ->
                reasons += reason
                severe = severe || isSevere
                marks += range
            }
        }

        // 2. Spoofed email sender display names: "HMRC" <help84@gmail.com>.
        if (direction == Direction.INCOMING) {
            if (sender.isNotBlank() && isSpoofedSender(sender)) {
                reasons += "spoofed sender"
                severe = true
            }
            for (match in ANGLE_EMAIL.findAll(raw)) {
                // The screenshot reader can put the subject on the same line: "Grandma's apple pie. Anna Baker <anna@...>".
                val name = match.groupValues[1].substringAfterLast(". ")
                if (isSpoofedHeader(name, match.groupValues[2].lowercase().trimEnd('.'))) {
                    reasons += "spoofed sender"
                    severe = true
                    marks += match.range
                }
            }
        }

        if (reasons.isEmpty()) return Result(null, emptyList())
        val action = if (severe) Action.BLOCK_AND_PAUSE else Action.WARN
        val confidence = if (severe) 0.90 else 0.72
        return Result(
            Verdict(Label.FINANCIAL, confidence, reasons.take(3), action, Source.RULES),
            marks.distinct().sortedBy { it.first },
        )
    }

    private fun checkHost(host: String, path: String, pressure: Boolean): Pair<String, Boolean>? {
        if (host.isEmpty()) return null
        // Raw IP address URLs in chats or emails are a strong phishing signal.
        if (IPV4.matches(host) && !host.startsWith("127.") && !host.startsWith("10.") && !host.startsWith("192.168.")) {
            return "suspicious link" to true
        }
        // Punycode IDN homograph domains impersonate familiar names with lookalike letters.
        if (host.split('.').any { it.startsWith("xn--") }) {
            return "suspicious link" to true
        }
        // Shortened link combined with urgency, delivery, banking, or credential wording.
        if (host in SHORTENERS && pressure) {
            return "shortened link with pressure" to false
        }
        // Impersonation of known banks, couriers, tax agencies, or tech accounts on an unofficial domain.
        if (impersonatesBrand(host)) {
            return "suspicious link" to true
        }
        // High-abuse TLDs paired with login/payment paths or urgency wording.
        val tld = host.substringAfterLast('.', "")
        if (tld in RISKY_TLDS && (pressure || PATH_CUE.containsMatchIn(path))) {
            return "suspicious link" to false
        }
        return null
    }

    internal fun impersonatesBrand(rawHost: String): Boolean {
        val host = rawHost.lowercase().trimEnd('.')
        val labels = host.split('.')
        if (labels.size < 2) return false
        val hasLure = HOST_LURE.containsMatchIn(host)
        for (brand in BRANDS) {
            if (isOfficialDomain(host, brand)) continue
            val matched = if (brand.short) {
                // Short names like "ee", "bt", "o2", "sky" must match a whole label or hyphenated part alongside a lure word.
                hasLure && labels.dropLast(1).any { label ->
                    label.split('-').any { part -> foldLookalike(part) == brand.token }
                }
            } else {
                labels.dropLast(1).any { label ->
                    val folded = foldLookalike(label)
                    folded == brand.token || (brand.token.length >= 4 && brand.token in folded)
                }
            }
            if (matched) return true
        }
        return false
    }

    private fun isSpoofedSender(sender: String): Boolean {
        val match = ANGLE_EMAIL.find(sender) ?: return false
        return isSpoofedHeader(match.groupValues[1], match.groupValues[2].lowercase().trimEnd('.'))
    }

    private fun isSpoofedHeader(displayName: String, domain: String): Boolean {
        val cleaned = foldLookalike(displayName.lowercase())
        for (brand in BRANDS) {
            if (brand.short) continue
            val token = Regex("""\b${Regex.escape(brand.label)}\b""")
            if (token.containsMatchIn(displayName.lowercase()) || (brand.token.length >= 5 && brand.token in cleaned)) {
                if (!isOfficialDomain(domain, brand)) return true
            }
        }
        return false
    }

    private fun isOfficialDomain(host: String, brand: Brand): Boolean =
        brand.domains.any { official -> host == official || host.endsWith(".$official") }

    private fun foldLookalike(input: String): String = buildString(input.length) {
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == 'r' && i + 1 < input.length && input[i + 1] == 'n' -> {
                    append('m')
                    i += 2
                }
                c == 'v' && i + 1 < input.length && input[i + 1] == 'v' -> {
                    append('w')
                    i += 2
                }
                c == '0' -> { append('o'); i++ }
                c == '1' -> { append('l'); i++ }
                c == '3' -> { append('e'); i++ }
                c == '4' -> { append('a'); i++ }
                c == '5' -> { append('s'); i++ }
                c == '7' -> { append('t'); i++ }
                c == '8' -> { append('b'); i++ }
                c == '-' || c == '_' || c == ' ' -> i++
                else -> { append(c); i++ }
            }
        }
    }
}
