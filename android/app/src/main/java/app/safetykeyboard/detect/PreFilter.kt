package app.safetykeyboard.detect

import java.text.Normalizer
import org.json.JSONObject

/**
 * Cleans a message exactly like normalise() in safety_common.py, so the model sees the same kind of
 * text it was trained on. Links, numbers and addresses are replaced before anything else happens,
 * which also keeps them out of the model.
 */
object TextNormaliser {
    private const val HEAD = 400
    private const val TAIL = 200
    private const val TLDS =
        "com|net|org|info|biz|co|uk|io|ly|gd|cc|tv|xyz|top|shop|site|online|app|link|click|live|vip|club|" +
            "icu|store|website|space|cloud|page|dev|gov|edu|mobi|pro|life|world|today|support|help|email|" +
            "eu|us|ca|au|nz|ie|fr|de|es|nl|ch|br|ru|cn|jp|kr|ph|sg|hk|za|ng|ke|gh|gs|sh|pk|lk|bd|id|mx|ae|pl|se|dk|fi|cz|" +
            "ro|gr|pt|tr|cfd|sbs|bond|lol|fun|win"

    private val ignoreCase = RegexOption.IGNORE_CASE
    private val invisible = Regex(
        "[\u00ad\u034f\u061c\u115f\u1160\u17b4\u17b5\u180e\u200b-\u200f\u202a-\u202e\u2060-\u206f\ufeff]",
    )
    private val controlTokens = Regex("""<\|[^|<>]{0,40}\|>""")
    private val placeholders = listOf(
        Regex("""<\s*PHONE[_ ]?(?:NUMBER)?\s*>""", ignoreCase) to "<PHONE>",
        Regex("""<\s*EMAIL[_ ]?(?:ADDRESS)?\s*>""", ignoreCase) to "<EMAIL>",
        Regex("""<\s*(?:URL|LINK|WEBSITE)\s*>""", ignoreCase) to "<URL>",
    )
    private val email = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)+""")
    val url = Regex(
        """(?:https?://|www\.)[^\s<>]+""" +
            """|(?<![A-Za-z0-9@.])(?:[A-Za-z0-9][A-Za-z0-9\-]*\.)+(?:$TLDS)(?![A-Za-z0-9\-])(?:[/?#:][^\s<>]*)?""" +
            """|(?<![A-Za-z0-9@.])(?:[A-Za-z0-9][A-Za-z0-9\-]*\.)+(?:com?|gov|org|net|ac|edu)\.[A-Za-z]{2}(?![A-Za-z0-9\-])(?:[/?#:][^\s<>]*)?""" +
            """|(?<![A-Za-z0-9@.])(?:[A-Za-z0-9][A-Za-z0-9\-]*\.)+[A-Za-z]{2,}/[^\s<>]+""",
        ignoreCase,
    )
    private val phone = Regex(
        """(?<![A-Za-z0-9<£$€₹.,])(?!(?:19|20)[0-9]{2}-[0-9]{2})\+?\(?[0-9](?:[ ()\-]{0,2}[0-9]){8,14}(?![A-Za-z0-9])""",
    )
    private val longNumber = Regex("""(?<![0-9£$€₹.,])[0-9]{5,}(?![0-9])""")
    private val spaces = Regex("""\s+""")

    fun clean(raw: String): String {
        var t = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        t = invisible.replace(t, "")
        t = controlTokens.replace(t, " ")
        for ((pattern, token) in placeholders) t = pattern.replace(t, token)
        t = email.replace(t, "<EMAIL>")
        t = url.replace(t, "<URL>")
        t = phone.replace(t, "<PHONE>")
        t = longNumber.replace(t, "<NUMBER>")
        t = spaces.replace(t, " ").trim()
        // Count whole characters, not UTF-16 halves, so an emoji is never cut in two.
        val length = t.codePointCount(0, t.length)
        if (length > HEAD + TAIL) {
            val head = t.substring(0, t.offsetByCodePoints(0, HEAD)).trimEnd()
            val tail = t.substring(t.offsetByCodePoints(0, length - TAIL)).trimStart()
            t = "$head ... $tail"
        }
        return t
    }
}

/** Where somebody wants a closer look, because that is what people of their age are tricked with most. */
enum class Focus(val id: String) { MONEY("money"), STRANGERS("strangers") }

/** One group of patterns from prefilter_rules.json. label is null for groups that only open the gate. The options below are for safety_net.json. */
class RuleGroup(
    val id: String, val label: Label?, val reason: String?, val weight: Int, val patterns: List<Regex>,
    /** For things that are risky to send but fine to get, such as a login code, or the other way round. */
    val only: Direction? = null,
    /** Stands unless the model is certain that the message is safe. */
    val firm: Boolean = false,
    /** Stands whatever the model says. For words that leave no doubt, about which the model was certain and wrong. */
    val final: Boolean = false,
    /**
     * The group does not count when one of these is anywhere in the message: a code for a door is not a login code. A group that
     * explains words then explains nothing, but the model still gets to see the message.
     */
    val unless: List<Regex> = emptyList(),
    /** The groups that do not get to see the words that this one found, because it knows better what they mean. */
    val insteadOf: Set<String> = emptySet(),
    /** Looks at the message as it was typed. In the cleaned text every long number is <number>, and a login code has six digits. */
    val asTyped: Boolean = false,
    /** Explains words on the setting Careful too, where the model otherwise has the last word. */
    val carefulToo: Boolean = false,
    /** Only counts for whoever wants a closer look at this. From age_rules.json. */
    val focus: Focus? = null,
) {
    /** Knows that these words are harmless, and has nothing against the message. The model still gets to see it. */
    val explains get() = label == null && insteadOf.isNotEmpty()

    /** Blanks out what this group found, letter for letter. No pattern reaches across the end of a line, so none reaches across the gap. */
    fun hide(text: String) = patterns.fold(text) { t, p -> p.replace(t) { "\n".repeat(it.value.length) } }
}

/**
 * Cheap regex gate. Most messages match nothing and never reach the model, which saves battery and
 * means ordinary chat is not analysed at all. The rules live in assets/prefilter_rules.json and are
 * shared with the Python scripts, so evaluate.py measures them exactly as they run here. The app adds a few of its own
 * in [more], from assets/safety_net.json and assets/age_rules.json.
 */
class PreFilter(rulesJson: String, vararg more: String) {
    private val spec = JSONObject(rulesJson)
    private val fallbackMin = spec.getInt("fallback_min")
    private val groups: List<RuleGroup> = (listOf(spec) + more.map(::JSONObject)).flatMap { file ->
        val list = file.getJSONArray("groups")
        (0 until list.length()).map { i ->
            val g = list.getJSONObject(i)
            RuleGroup(
                id = g.getString("id"),
                label = if (g.has("label")) Label.of(g.getString("label")) else null,
                reason = if (g.has("reason")) g.getString("reason") else null,
                weight = g.getInt("weight"),
                patterns = g.strings("patterns").map(::Regex),
                only = if (g.has("only")) Direction.valueOf(g.getString("only").uppercase()) else null,
                firm = g.optBoolean("firm"),
                final = g.optBoolean("final"),
                unless = g.strings("unless").map(::Regex),
                insteadOf = g.strings("instead_of").toSet(),
                asTyped = g.optBoolean("as_typed"),
                carefulToo = g.optBoolean("careful_too"),
                focus = if (g.has("focus")) Focus.entries.first { it.id == g.getString("focus") } else null,
            )
        }
    }

    private fun JSONObject.strings(name: String): List<String> = optJSONArray(name)?.let { list -> (0 until list.length()).map(list::getString) }.orEmpty()

    /** The groups that react to a message. [clean] is what the model gets to see of it, and [typed] is what was really written. */
    fun hits(clean: String, direction: Direction = Direction.INCOMING, typed: String = clean, closer: Set<Focus> = emptySet()): List<RuleGroup> {
        val (low, undone) = matchForms(clean)
        return look(if (undone == low) listOf(low) else listOf(low, undone), lower(typed), direction, closer).keys.toList()
    }

    /** Each group that reacts, with what it got to see of the message. In the order of the files. */
    private fun look(cleaned: List<String>, typed: String, direction: Direction, closer: Set<Focus>): Map<RuleGroup, List<String>> {
        val found = HashMap<RuleGroup, List<String>>()
        val hiding = ArrayList<RuleGroup>()
        // Those that explain words come first, because the others do not get to see these words.
        for (g in groups.sortedBy { it.insteadOf.isEmpty() }) {
            val views = if (g.asTyped) listOf(typed) else cleaned
            if (g.only != null && g.only != direction || g.focus != null && g.focus !in closer) continue
            val off = g.unless.any { p -> views.any(p::containsMatchIn) }
            if (off && !g.explains) continue
            val seen = views.map { view -> hiding.filter { g.id in it.insteadOf }.fold(view) { text, other -> other.hide(text) } }
            if (g.patterns.none { p -> seen.any(p::containsMatchIn) }) continue
            found[g] = seen
            if (g.insteadOf.isNotEmpty() && !off) hiding += g
        }
        return groups.filter { it in found }.associateWith { found.getValue(it) }
    }

    /**
     * Verdict from the rules alone, for when the model is missing, busy or too slow. It only ever warns.
     * [strictness] moves the bar: above 0 needs stronger signs, below 0 is satisfied with weaker ones.
     */
    fun fallback(hits: List<RuleGroup>, strictness: Int = 0): Verdict {
        val counted = hits.filter { it.label != null }
        if (counted.sumOf { it.weight } < (fallbackMin + strictness).coerceAtLeast(1)) return Verdict.SAFE
        val score = counted.groupBy { it.label!! }.mapValues { (_, g) -> g.sumOf { it.weight } }
        // Somebody who may be in crisis needs support first, however much else is in the message.
        val crisis = counted.filter { it.reason == Policy.MAY_BE_IN_CRISIS }.sumOf { it.weight } >= fallbackMin
        val label = if (crisis) Label.HARASSMENT else tieOrder.maxByOrNull { score[it] ?: 0 }!!   // the first one wins a tie
        val reasons = counted.sortedWith(compareBy({ it.label != label }, { crisis && it.reason != Policy.MAY_BE_IN_CRISIS }, { -it.weight }))
            .mapNotNull { it.reason }.distinct().take(3)
        return Verdict(label, 0.65, reasons, Policy.actionFor(label, 0.65, reasons), Source.RULES)
    }

    /**
     * Where the risky words are in the original message, as character ranges, in order and without overlaps.
     *
     * The rules run on cleaned text, so this runs them again on the original in lower case, which keeps every
     * position the same. Links are found on their own, because the rules only know them as <url>.
     */
    fun highlights(raw: String, direction: Direction = Direction.INCOMING, closer: Set<Focus> = emptySet()): List<IntRange> {
        val low = lower(raw)
        fun IntRange.holds(other: IntRange) = other.first >= first && other.last <= last && other != this
        val byGroup = look(listOf(low), low, direction, closer).filterKeys { it.label != null }.map { (group, seen) ->
            // Rules that scan the whole message ("^(?!...)...") say that it is risky, not where.
            val all = group.patterns.filter { !it.pattern.startsWith("^") }.flatMap { p -> p.findAll(seen.single()).map { it.range }.filter { !it.isEmpty() } }
            all.filter { mine -> all.none { it.holds(mine) } }   // the longest reading of one sign: "send us the 6-digit code"
        } + listOf(TextNormaliser.url.findAll(raw).map { it.range }.toList())
        // Some rules reach from one risky word to the next. Where another rule is more exact, marking half the message helps nobody.
        // A single word inside a longer phrase ("parcel" in a link) is not more exact, so it has to be a good part of it.
        fun IntRange.isVague(other: IntRange) = holds(other) && 3 * other.count() >= count()
        val found = byGroup.flatMapIndexed { i, mine -> mine.filter { m -> byGroup.withIndex().none { (j, other) -> j != i && other.any(m::isVague) } } }

        val spans = mutableListOf<IntRange>()
        for (r in found.sortedBy { it.first }) {
            var from = r.first
            var to = r.last
            while (from > 0 && raw[from].isWordPart() && raw[from - 1].isWordPart()) from--
            while (to < raw.lastIndex && raw[to].isWordPart() && raw[to + 1].isWordPart()) to++
            // "lose your" stops halfway: take the next word as well.
            if (raw.substring(from..to).substringAfterLast(' ').lowercase() in unfinished && raw.getOrNull(to + 1) == ' ') {
                to++
                while (to < raw.lastIndex && raw[to + 1].isWordPart()) to++
            }
            val last = spans.lastOrNull()
            // Join marks that touch or are one space apart, so the eye reads one phrase.
            if (last != null && from <= last.last + 2) spans[spans.lastIndex] = last.first..maxOf(last.last, to) else spans += from..to
        }
        return spans.mapNotNull { r ->
            val text = raw.substring(r)
            val start = r.first + (text.length - text.trimStart().length)
            val end = r.last - (text.length - text.trimEnd().length)
            if (end - start < 1) null else start..end
        }
    }

    private fun Char.isWordPart() = isLetterOrDigit() || this == '\'' || this == '\u2019'

    companion object {
        private val tieOrder = listOf(Label.HARASSMENT, Label.FINANCIAL, Label.IMPERSONATION, Label.URGENCY)
        private val leet = mapOf(
            '0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't',
            '@' to 'a', '$' to 's', '!' to 'i', '|' to 'l',
        )
        private val unfinished = setOf("your", "my", "our", "his", "her", "their", "the", "a", "an")
        private val hasLetter = Regex("[a-z]")
        private val spaced = Regex("""\b(?:[a-z][ .\-_*]){3,}[a-z]\b""")
        private val separators = Regex("""[ .\-_*]""")

        /** In lower case, letter for letter, so that every position stays the same. */
        private fun lower(raw: String) = String(CharArray(raw.length) { raw[it].lowercaseChar() }).replace('\u2019', '\'')

        /** Two lower-case views: as written, and with common disguises undone (p@ssw0rd becomes password). */
        fun matchForms(clean: String): Pair<String, String> {
            val low = clean.lowercase().replace('\u2019', '\'').replace('\u2018', '\'')
            val words = low.split(" ").joinToString(" ") { w ->
                val core = w.trimEnd('!', '?', '.', ',')   // "today!" is punctuation, "pa$$word" is a disguise
                if (hasLetter.containsMatchIn(core) && '<' !in core) {
                    core.map { leet[it] ?: it }.joinToString("") + w.substring(core.length)
                } else {
                    w
                }
            }
            return low to spaced.replace(words) { separators.replace(it.value, "") }
        }
    }
}
