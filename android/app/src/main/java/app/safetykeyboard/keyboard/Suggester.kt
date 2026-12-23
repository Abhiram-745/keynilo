package app.safetykeyboard.keyboard

import app.safetykeyboard.data.OwnWords

/** One word in the strip above the keys. */
data class Suggestion(val word: String, val kind: Kind = Kind.Word) {
    /**
     * [Typed] keeps what was typed. [Fix] is what Space will put in its place. [Own] was learnt, and can be forgotten. [Other] is
     * another way to read the word that a finger has just slid.
     */
    enum class Kind { Word, Own, Typed, Fix, Other }
}

/**
 * Decides which words to offer, and which typing slips to mend. It only sees the few words before the cursor, remembers
 * nothing, and has no Android classes, so its judgement can be tested on lists of words.
 *
 * [own] gives the words that the person has taught it, in small letters, with how they are written and how often they came by.
 */
class Suggester(private val list: WordList, private val own: () -> Map<String, OwnWords.Word> = { emptyMap() }) {
    /** Up to three words for the strip. [capital] is true when the next letter would be a capital. */
    fun suggest(before: String, capital: Boolean, fixes: Boolean = true, kept: Set<String> = emptySet()): List<Suggestion> {
        val typed = wordAt(before) ?: return emptyList()
        if (typed.isEmpty()) {
            return next(before).filter { !hidden(it) }.map { Suggestion(if (capital) it.capital() else it) }
        }
        val key = typed.small()
        val likely = list.after(lastWord(before.dropLast(typed.length)))
        val best = Best()
        for (i in list.words.startingWith(key)) best.offer(i, list.words.number(i))
        for (word in likely) if (word.small().startsWith(key)) list.words.find(word.small()).let { if (it >= 0) best.offer(it, list.words.number(it) + LIKELY) }
        val mine = own().filterKeys { it.startsWith(key) && it != key }.values.map { it to 70 + it.times * 4 }
        val words = (best.found().map { (i, score) -> Suggestion(list.words.key(i)) to score } + mine.map { (w, score) -> Suggestion(w.word, Suggestion.Kind.Own) to score })
            .filter { (it, _) -> it.word.small() != key }.sortedByDescending { it.second }
            .map { (it, _) -> it.copy(word = it.word.like(typed)) }.distinctBy { it.word }

        val fix = if (fixes && key !in kept) fix(typed, startsSentence(before.dropLast(typed.length))) else null
        if (fix != null) {
            return (listOf(Suggestion(typed, Suggestion.Kind.Typed), Suggestion(fix, Suggestion.Kind.Fix)) + words.filter { it.word != fix }).take(3)
        }
        if (words.size >= 3 || knows(key) || key.length < 3) return words.take(3)
        val near = near(key).map { Suggestion(it.word.like(typed)) }
        return (words + near).distinctBy { it.word }.take(3)
    }

    /**
     * What was meant, or null to leave the word alone. Wrongly changing a name or a bit of slang is worse than leaving a
     * slip, so this only acts on words that nobody uses, when one common word is clearly the closest.
     */
    fun fix(typed: String, startsSentence: Boolean): String? {
        val key = typed.small()
        if (key == "i" && typed == "i") return "I"
        if (key.length < 2 || !key.all { it in 'a'..'z' || it == '\'' }) return null
        if (own().containsKey(key)) return null
        val capital = typed[0].isUpperCase()
        if (typed.drop(1).any { it.isUpperCase() } || capital && !startsSentence) return null   // MUM, iPhone, and names
        list.meant(key)?.let { return it.like(typed) }
        val at = list.words.find(key)
        if (at >= 0) {   // only the capital can be missing, as in "monday" or "i'm"
            val written = list.words.key(at)
            return written.takeIf { !capital && list.words.number(at) >= 0 && it != key }
        }
        if (key.removeSuffix("'s").removeSuffix("'").let { it != key && list.words.find(it) >= 0 }) return null
        if (THREE_ALIKE.containsMatchIn(key)) return null   // "sooo" and "hahaaa" are meant that way
        if (key.length < 3) return null
        val near = near(key)
        near.firstOrNull { it.cost == APOSTROPHE }?.let { return it.word.like(typed) }   // "wasnt" can only be one thing
        val first = near.firstOrNull() ?: return null
        val short = key.length <= 4   // so many short words are only one letter apart
        val needed = NEEDED + (if (capital) 16 else 0) + (if (short) 14 else 0)
        val clear = near.getOrNull(1)?.let { first.score - it.score >= if (short) 2 * MARGIN else MARGIN } ?: true
        return if (first.score >= needed && clear && (!short || first.cost <= if (key.length == 3 || capital) 8 else 13)) first.word.like(typed) else null
    }

    fun knows(key: String): Boolean = list.words.find(key) >= 0 || list.meant(key) != null || own().containsKey(key)

    /** Worth remembering: a new word made of letters. Never codes or numbers, and never a word from the list. */
    fun canLearn(word: String): Boolean {
        val key = word.small()
        return key.length in 2..24 && key.all { it.isLetter() || it == '\'' } && key.first().isLetter() && !THREE_ALIKE.containsMatchIn(key) &&
            list.words.find(key) < 0 && list.words.find(key.removeSuffix("'s")) < 0 && list.meant(key) == null
    }

    private fun hidden(word: String) = list.words.find(word.small()).let { it >= 0 && list.words.number(it) < 0 }

    private fun next(before: String): List<String> = list.after(if (startsSentence(before)) "." else lastWord(before))

    private class Near(val word: String, val cost: Int, val score: Int)

    /** Common words that are one slip away, best first, and for longer words two. The cheaper the slip, the likelier. */
    private fun near(key: String): List<Near> {
        val found = HashMap<Int, Int>()
        val word = StringBuilder(key)
        fun meet(cost: Int) {
            val i = list.words.find(word)
            if (i >= 0 && list.words.number(i) >= COMMON) found[i] = minOf(cost, found[i] ?: 99)
        }
        for (i in key.indices) {
            val c = key[i]
            val first = if (i == 0) 10 else 0
            word.deleteCharAt(i)   // one letter too many
            meet(first + if (key.getOrNull(i - 1) == c) 7 else if (beside(c, key.getOrNull(i - 1)) || beside(c, key.getOrNull(i + 1))) 9 else 15)
            word.insert(i, c)
            for (other in 'a'..'z') if (other != c) {   // the key next to it
                word.setCharAt(i, other)
                meet(first + if (beside(c, other)) 11 else if (c in VOWELS && other in VOWELS) 14 else 23)
            }
            word.setCharAt(i, c)
            if (i > 0 && key[i - 1] != c) {   // two letters the wrong way round
                word.setCharAt(i - 1, c)
                word.setCharAt(i, key[i - 1])
                meet(if (i == 1) 12 else 8)
                word.setCharAt(i - 1, key[i - 1])
                word.setCharAt(i, c)
            }
        }
        for (i in 0..key.length) for (extra in LETTERS) {   // one letter missing
            if (extra == '\'' && (i == 0 || i == key.length)) continue
            word.insert(i, extra)
            meet(if (extra == '\'') APOSTROPHE else if (key.getOrNull(i - 1) == extra || key.getOrNull(i) == extra) 7 else if (i == 0) 24 else if (extra in VOWELS) 11 else 13)
            word.deleteCharAt(i)
        }
        if (found.isEmpty() && key.length >= 7) for (i in list.words.startingWith(key.take(1))) {
            if (list.words.number(i) >= COMMON && distance(key, list.words.key(i).small()) == 2) found[i] = 24
        }
        return found.map { (i, cost) -> Near(list.words.key(i), cost, list.words.number(i) - cost) }.sortedByDescending { it.score }.take(4)
    }

    /** How many slips apart, up to 2. A swap of two letters is one. */
    private fun distance(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        var before = IntArray(b.length + 1)
        var last = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            var least = i
            for (j in 1..b.length) {
                val same = a[i - 1] == b[j - 1]
                var n = minOf(row[j - 1] + 1, last[j] + 1, last[j - 1] + if (same) 0 else 1)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) n = minOf(n, before[j - 2] + 1)
                row[j] = n
                least = minOf(least, n)
            }
            if (least > 2) return 3
            before = last
            last = row
        }
        return last[b.length]
    }

    /** The best few lines out of thousands, without sorting or making strings for all of them. */
    private class Best {
        private val lines = IntArray(5) { -1 }
        private val scores = IntArray(5) { -1 }

        fun offer(line: Int, score: Int) {
            if (score <= scores[4]) return
            var at = lines.indexOf(line).let { if (it < 0) 4 else it }
            if (lines[at] == line && scores[at] >= score) return
            while (at > 0 && scores[at - 1] < score) {
                lines[at] = lines[at - 1]
                scores[at] = scores[at - 1]
                at--
            }
            lines[at] = line
            scores[at] = score
        }

        fun found() = lines.indices.filter { lines[it] >= 0 }.map { lines[it] to scores[it] }
    }

    companion object {
        private const val COMMON = 42
        private const val NEEDED = 38
        private const val MARGIN = 5
        private const val APOSTROPHE = 2
        private const val LIKELY = 25
        private const val VOWELS = "aeiou"
        private const val LETTERS = "abcdefghijklmnopqrstuvwxyz'"
        private val THREE_ALIKE = Regex("(.)\\1\\1")
        private val ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        private val PLACES = buildMap { ROWS.forEachIndexed { y, row -> row.forEachIndexed { x, c -> put(c, x + y * .5f to y) } } }

        private fun beside(a: Char, b: Char?): Boolean {
            val (ax, ay) = PLACES[a] ?: return false
            val (bx, by) = PLACES[b] ?: return false
            return a != b && kotlin.math.abs(ay - by) <= 1 && kotlin.math.abs(ax - bx) <= 1f
        }

        /**
         * The word that is being typed: empty between two words, and null when this is no ordinary word, such as an
         * address, a tag or something with a number in it.
         */
        fun wordAt(before: String): String? {
            val word = before.takeLastWhile { it.isLetter() || it == '\'' || it == '’' }
            val previous = before.getOrNull(before.length - word.length - 1)
            return when {
                word.isEmpty() && previous != null && !previous.isWhitespace() -> null
                word.isNotEmpty() && !word[0].isLetter() -> null
                previous != null && !previous.isWhitespace() && previous !in OPENERS -> null
                else -> word
            }
        }

        private const val OPENERS = "(\"“‘-–—/…"

        /** The word before this one, in small letters, if they belong to the same sentence. */
        internal fun lastWord(before: String): String {
            val text = before.trimEnd()
            return if (startsSentence(before)) "." else text.takeLastWhile { it.isLetter() || it == '\'' || it == '’' }.small()
        }

        /** Whether a word can start right here. After most other things it needs a space first. */
        fun startsHere(before: String): Boolean = when (val last = before.lastOrNull() ?: return true) {
            in "([{<“‘'/@#*_~" -> true
            in "-–—" -> before.getOrNull(before.length - 2)?.isLetterOrDigit() == true   // "well-known", but "well - known"
            '"' -> inQuotes(before)
            else -> last.isWhitespace()
        }

        /** Straight quotes look the same at both ends. The last one opened something if it has a space before it. */
        fun inQuotes(before: String): Boolean = before.lastIndexOf('"').let { it == 0 || it > 0 && before[it - 1].isWhitespace() }

        fun startsSentence(before: String): Boolean = before.trimEnd(' ', '"', '“', '(').let { it.isEmpty() || it.last() in ".!?\n…" }

        internal fun String.small() = lowercase(java.util.Locale.ROOT).replace('’', '\'')
        internal fun String.capital() = replaceFirstChar { it.titlecase(java.util.Locale.ROOT) }

        /** With the capitals of what was typed. */
        private fun String.like(typed: String) = when {
            typed.length > 1 && typed.none { it.isLowerCase() } -> uppercase(java.util.Locale.ROOT)
            typed[0].isUpperCase() -> capital()
            else -> this
        }
    }
}
