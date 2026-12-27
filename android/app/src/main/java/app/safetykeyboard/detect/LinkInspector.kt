package app.safetykeyboard.detect

import android.icu.text.IDNA

/** What is wrong with a website, the clearest sign first. */
enum class Danger {
    /** Somebody has reported it: see [KnownSites]. */
    REPORTED,

    /** Dresses up as a company that it is not. */
    PRETENDS,

    /** The address is written so that people misread it. */
    HIDDEN,

    /** The link is not a page but an app, from outside the places where apps come from. */
    APP,

    /** The page says that the phone is ill. No web page can know that. See [Popups]. */
    SCARE,

    /** The page hands out prizes to people who never entered for one. */
    PRIZE,
}

/**
 * Offline inspection for phishing links and spoofed email senders.
 *
 * Zero network calls, zero message logging. Runs alongside the regex rules so scams in
 * unfamiliar email clients, DMs, or QR codes are caught even before the local LLM finishes loading.
 *
 * [inspect] reads a message, and [danger] looks at a link that somebody has just tapped. The second one stands in the way, so it
 * needs stronger signs: tools/links/README.md has how often it is wrong.
 */
object LinkInspector {
    data class Result(val verdict: Verdict?, val highlights: List<IntRange>)

    /** A [common] name is a word that many others use too: nationwide, starling. It only counts when it stands by itself. */
    private data class Brand(val token: String, val label: String, val domains: Set<String>, val short: Boolean = false, val common: Boolean = false)

    // UK-first and common global impersonation targets. Official domains (and their subdomains) are never flagged.
    private val BRANDS = listOf(
        Brand("hmrc", "hmrc", setOf("gov.uk")),
        Brand("govuk", "gov.uk", setOf("gov.uk")),
        Brand("dvla", "dvla", setOf("gov.uk")),
        Brand("nhs", "nhs", setOf("nhs.uk", "nhs.net", "nhs.scot", "nhs.wales", "nhsinform.scot")),
        Brand("royalmail", "royal mail", setOf("royalmail.com", "royalmailgroup.com")),
        Brand("postoffice", "post office", setOf("postoffice.co.uk")),
        Brand("evri", "evri", setOf("evri.com")),
        Brand("dpd", "dpd", setOf("dpd.co.uk", "dpd.com", "dpdlocal.co.uk")),
        Brand("parcelforce", "parcelforce", setOf("parcelforce.com")),
        Brand("fedex", "fedex", setOf("fedex.com")),
        Brand("dhl", "dhl", setOf("dhl.com", "dhl.co.uk", "dhlparcel.nl", "dhlparcel.co.uk")),
        Brand("ups", "ups", setOf("ups.com"), short = true),
        Brand("barclays", "barclays", setOf("barclays.co.uk", "barclays.com", "barclays.net")),
        Brand("hsbc", "hsbc", setOf("hsbc.co.uk", "hsbc.com")),
        Brand("lloyds", "lloyds", setOf("lloydsbank.com", "lloydsbankinggroup.com")),
        Brand("natwest", "natwest", setOf("natwest.com")),
        Brand("santander", "santander", setOf("santander.co.uk", "santander.com")),
        Brand("monzo", "monzo", setOf("monzo.com", "monzo.me")),
        Brand("starling", "starling", setOf("starlingbank.com"), common = true),
        Brand("revolut", "revolut", setOf("revolut.com", "revolut.me")),
        Brand("nationwide", "nationwide", setOf("nationwide.co.uk", "nationwide.com"), common = true),
        Brand("halifax", "halifax", setOf("halifax.co.uk", "halifax.ca"), common = true),
        Brand("tsb", "tsb", setOf("tsb.co.uk"), short = true),
        Brand("paypal", "paypal", setOf("paypal.com", "paypal.co.uk", "paypal.me", "paypalobjects.com", "paypal-community.com")),
        Brand("amazon", "amazon", setOf("amazon.co.uk", "amazon.com", "amzn.to", "amzn.eu", "amazonaws.com", "amazonpay.com", "amazon.dev")),
        Brand("apple", "apple", setOf("apple.com", "icloud.com", "cdn-apple.com", "apple.news")),
        Brand("icloud", "icloud", setOf("icloud.com", "apple.com")),
        Brand("microsoft", "microsoft", setOf("microsoft.com", "live.com", "outlook.com", "office.com", "office365.com", "microsoftonline.com", "microsoft365.com", "windows.net")),
        Brand("google", "google", setOf("google.com", "google.co.uk", "googleapis.com", "googleusercontent.com", "withgoogle.com", "googlepay.com", "googleblog.com", "google.dev")),
        Brand("netflix", "netflix", setOf("netflix.com")),
        Brand("vodafone", "vodafone", setOf("vodafone.co.uk", "vodafone.com")),
        Brand("virginmedia", "virgin media", setOf("virginmedia.com")),
        Brand("tvlicensing", "tv licensing", setOf("tvlicensing.co.uk")),
        Brand("britishgas", "british gas", setOf("britishgas.co.uk")),
        Brand("octopus", "octopus energy", setOf("octopus.energy"), common = true),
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

    /** Where a country puts one more word in front of its own ending: co.uk, com.au. */
    private val SECOND_LEVEL = setOf("co", "com", "org", "net", "ac", "gov", "edu")

    /** Letters of other alphabets that nobody can tell from ours. */
    private val LOOKS_LIKE = "аaсcеeіiјjоoрpѕsхxуyһhԁdԛqԝwӏlɡgαaοoρpνvıiłløo".chunked(2).associate { it[0] to it[1] }

    /** Where people get apps on purpose. */
    private val APP_SOURCES = setOf("google.com", "github.com", "githubusercontent.com", "f-droid.org", "samsung.com", "mi.com", "amazon.com", "amazon.co.uk")

    private val PRESSURE_CUE = Regex(
        """(?i)\b(verif(y|ication)|log ?in|sign ?in|account|suspend(ed)?|locked|blocked|parcel|redeliver\w*|delivery|fee|tax|refund|rebate|hmrc|bank|card|code|pin|pass(word|code)|urgent\w*|immediately|expire\w*|unpaid|fine|penalty|invoice|claim|prize|confirm|update|security|alert)\b""",
    )

    private val PATH_CUE = Regex(
        """(?i)/(login|signin|sign-in|verify|account|secure|bank|refund|parcel|redeliver|pay|update|billing|auth|reset|confirm)\b""",
    )

    private val SCHEME_URL = Regex("""(?i)\b[a-z][a-z0-9+.-]*://(?:[^\s/\\?#@]*@)?([^\s/\\:?#@]+)(?::\d+)?([^\s]*)""")
    private val BARE_URL = Regex(
        """(?i)(?<![@/\w.-])((?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+(?:co\.uk|gov\.uk|org\.uk|nhs\.uk|com|net|org|uk|io|me|app|xyz|top|site|online|info|click|link|live|shop|vip|icu|buzz|rest|pro|cc|ly|gd|is|to|at|energy|support))(?::\d+)?(/[^\s]*)?(?=$|[\s,.;:!?)])""",
    )
    private val IPV4 = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")
    private val ANGLE_EMAIL = Regex("""([^<>\n]{2,80})<\s*[^@\s<>]+@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})\s*>""")
    private val LURE = Regex("""(verify|verif|login|logon|signin|secure|security|refund|rebate|redeliver|parcel|delivery|billing|account|update|support|helpdesk|alert|pay|tax|claim|auth(?!or)|unlock|suspended|confirm|customs|(?<!cof)fee|wallet|reward|gift|prize|tracking)""")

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

    /**
     * What is wrong with the address that somebody is about to open, or null. Everything here is about the address alone: the page
     * itself is not looked at, and nothing about it leaves the phone.
     */
    fun danger(link: String): Danger? {
        val address = Address.of(link) ?: return null
        val host = address.host
        return when {
            KnownSites.holds(host) -> Danger.REPORTED
            pretends(host) -> Danger.PRETENDS
            // "paypal.com@example.net" leads to example.net. The part in front only works if the site asks for it, and no bank does.
            '.' in address.before || isPublicNumber(host) -> Danger.HIDDEN
            address.path.endsWith(".apk", ignoreCase = true) && APP_SOURCES.none { host == it || host.endsWith(".$it") } -> Danger.APP
            else -> null
        }
    }

    /** The name of the site, the way that people should read it. */
    fun hostOf(link: String): String? = Address.of(link)?.host

    /** A web address in the parts that matter, cut where a browser cuts it: the site is what stands between the last @ and the first slash of either kind. */
    private class Address(val before: String, val host: String, val path: String) {
        companion object {
            private val web = Regex("""(?i)^\s*https?:[/\\]+([^/\\?#]*)([^?#]*)""")

            fun of(link: String): Address? {
                val (site, path) = web.find(link)?.destructured ?: return null
                val host = site.substringAfterLast('@').substringBefore(':').lowercase().trim('.')
                return if (host.isEmpty()) null else Address(site.substringBeforeLast('@', ""), host, path)
            }
        }
    }

    private fun isPublicNumber(host: String): Boolean {
        if (!IPV4.matches(host)) return false
        val (a, b) = host.split('.').map { it.toInt() }
        return !(a == 127 || a == 10 || a == 192 && b == 168 || a == 172 && b in 16..31 || a == 169 && b == 254)
    }

    private fun checkHost(host: String, path: String, pressure: Boolean): Pair<String, Boolean>? {
        if (host.isEmpty()) return null
        if (KnownSites.holds(host)) return "reported website" to true
        // Raw IP address URLs in chats or emails are a strong phishing signal.
        if (isPublicNumber(host)) return "suspicious link" to true
        // Lookalike letters. An honest name with an accent is only odd next to pressure.
        if (host.split('.').any { it.startsWith("xn--") } && (pressure || pretends(host))) return "suspicious link" to true
        // Shortened link combined with urgency, delivery, banking, or credential wording.
        if (host in SHORTENERS && pressure) return "shortened link with pressure" to false
        // Impersonation of known banks, couriers, tax agencies, or tech accounts on an unofficial domain.
        if (pretends(host, pressure)) return "suspicious link" to true
        // High-abuse TLDs paired with login/payment paths or urgency wording.
        val tld = host.substringAfterLast('.', "")
        if (tld in RISKY_TLDS && (pressure || PATH_CUE.containsMatchIn(path))) return "suspicious link" to false
        return null
    }

    /**
     * Whether a site uses the name of a company that it does not belong to. The name alone says little: pineapple.com holds "apple", and
     * microsoft.github.io is Microsoft's own. So there has to be something else: a word like "login" or "refund" in the address, an
     * ending that costs next to nothing, a letter that was swapped for another, or [pressure] in the message around it.
     */
    internal fun pretends(rawHost: String, pressure: Boolean = false): Boolean {
        val host = rawHost.lowercase().trimEnd('.')
        val labels = host.split('.')
        if (labels.size < 2 || BRANDS.any { isOfficialDomain(host, it) }) return false
        val names = labels.dropLast(1).map(::readable)
        val swapped = names.zip(labels).any { (seen, real) -> seen != real }
        val cheap = labels.last() in RISKY_TLDS
        val own = labels.dropLast(1).let { if (it.size > 1 && labels.last().length == 2 && it.last() in SECOND_LEVEL) it.dropLast(1) else it }.last()
        for (brand in BRANDS) {
            // The real address of the company in front of the real address of somebody else: gov.uk.refund-desk.com
            if (!brand.short && brand.domains.any { ".$host".contains(".$it.") && own != it.substringBefore('.') }) return true
            // amazon.fr is the real one, and we do not know every country's.
            if (own == brand.token && labels.last().length == 2 && !cheap) continue
            val parts = names.flatMap { it.split('-') }
            if (!brand.short && !brand.common && parts.any { foldLookalike(it) == brand.token && (it != brand.token || swapped) }) return true
            val alone = parts.any { it == brand.token } || !brand.short && names.any { foldLookalike(it) == brand.token }
            // "hmrcrefund.com": the name at one end, and one of those words in what is left of it.
            val glued = !brand.short && !brand.common && names.any {
                val word = foldLookalike(it)
                word.length > brand.token.length && (word.startsWith(brand.token) && LURE.containsMatchIn(word.removePrefix(brand.token)) || word.endsWith(brand.token) && LURE.containsMatchIn(word.removeSuffix(brand.token)))
            }
            if (glued) return true
            if (!alone) continue
            val lure = names.any { name -> name.split('-').any { it != brand.token && LURE.containsMatchIn(it) } }
            if (lure || (cheap || pressure) && !brand.short) return true
        }
        return false
    }

    /** Undoes the code that stands for letters outside a to z (xn--...), and turns those into what they look like. */
    private fun readable(label: String): String {
        if (!label.startsWith("xn--")) return label
        val written = StringBuilder().also { IDNA.getUTS46Instance(IDNA.DEFAULT).labelToUnicode(label, it, IDNA.Info()) }
        val plain = java.text.Normalizer.normalize(written, java.text.Normalizer.Form.NFD).filter { it.category != CharCategory.NON_SPACING_MARK }
        return plain.map { LOOKS_LIKE[it] ?: it }.joinToString("")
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
