package app.safetykeyboard.detect

/**
 * Knows two kinds of web page by their words: the fake virus warning, and the prize that nobody entered for. Adverts lead to both.
 *
 * One sign is never enough. "Your phone may have a virus" is also in good advice, so there has to be a claim about this very phone or
 * person together with a push to do something at once, close to each other and on a page with few words. Articles have many.
 */
object Popups {
    /** More words than any of these pages have. */
    const val MOST = 3_000
    private const val NEAR = 400

    private const val DEVICE = """(?:phone|device|mobile|android|samsung|galaxy|xiaomi|pixel|iphone|tablet|system|browser|chrome|computer|pc|windows|sim(?: card)?|battery)"""
    private val scare = listOf(
        Regex("""\b(?:your|this) (?:\w+ ){0,3}?$DEVICE(?: \w+){0,4}? (?:has been |have been |is |was |may be |are |got )?(?:\w+ )?(?:infected|hacked|compromised|damaged|corrupted|locked|blocked|at risk)"""),
        Regex("""\b(?:virus(?:es)?|trojan|malware|spyware)\b.{0,60}\b(?:found|detected|(?:on|in) your|has (?:infected|damaged))"""),
        Regex("""\b(?:found|detected|we have detected)\b.{0,30}\b(?:virus(?:es)?|trojans?|malware|spyware|threats)\b"""),
    )
    private val scarePush = Regex(
        """\b(?:(?:call|contact|ring) (?:\w+ ){0,4}(?:now|immediately|support|technician|microsoft|toll|on \+?[\d(])|(?:remove|clean|repair|fix|scan|update|install|download|protect)(?: \w+){0,4} now|(?:tap|click|press|hit)(?: \w+){0,4} (?:remove|clean|repair|fix|scan|update|install|ok|continue|below|button)|\d+ (?:minutes?|seconds?|min|sec)\b|do not (?:close|ignore|leave|restart|shut)|don't (?:close|ignore|leave)|immediate(?:ly)? action|act (?:now|fast|immediately)|(?:remove|clean) (?:virus(?:es)?|threats?|it))""",
    )
    private val prize = Regex(
        """\b(?:you(?:'ve| have)?(?: just)? won\b|you(?:'re| are) (?:the |a |our |today's )*(?:lucky |\d[\d,.]*(?:st|nd|rd|th)? ?|\w+ )?(?:winner|visitor)|you(?:'ve| have) been (?:\w+ )?(?:selected|chosen)|(?:lucky|selected) (?:visitor|user|winner|customer)|congratulations)""",
    )
    private val prizePush = Regex(
        """\b(?:claim(?: \w+){0,4} (?:prize|reward|gift|now|iphone|card|voucher|it)|spin (?:the |to )|(?:gift ?card|voucher|iphone|galaxy s\d+|£ ?\d+|\$ ?\d+).{0,80}(?:claim|survey|questions|shipping|delivery|enter|pay|only)|answer (?:\w+ ){0,3}questions|(?:short|quick) survey|(?:pay|cover) (?:\w+ ){0,3}(?:shipping|delivery|postage))""",
    )
    private val space = Regex("""\s+""")

    /** What a page, or an alert that a website sends, is up to. Null for nearly everything. */
    fun judge(words: String): Danger? {
        if (words.length > MOST) return null
        val text = space.replace(words, " ").trim().lowercase().replace('\u2019', '\'')
        return when {
            scare.any { near(text, it, scarePush) } -> Danger.SCARE
            near(text, prize, prizePush) -> Danger.PRIZE
            else -> null
        }
    }

    private fun near(text: String, claim: Regex, push: Regex) = claim.findAll(text).any { found ->
        push.containsMatchIn(text.substring((found.range.first - NEAR).coerceAtLeast(0), (found.range.last + NEAR).coerceAtMost(text.length)))
    }

    /** The same finding, in the words that alerts have. */
    fun verdict(danger: Danger) = Verdict(Label.URGENCY, 0.8, listOf(if (danger == Danger.PRIZE) "too good to be true" else "scare tactic"), Action.WARN, Source.RULES)
}
