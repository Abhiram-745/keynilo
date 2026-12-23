package app.safetykeyboard.keyboard

import app.safetykeyboard.data.OwnWords
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Where a finger went, and where the letters were at that moment. Both are x, y, x, y and so on in pixels, from the same
 * corner: the [finger] in the order in which it moved, and the middle of the [letters] from a to z. [key] is the shorter side
 * of a key.
 */
class GlidePath(val finger: FloatArray, val letters: FloatArray, val key: Float)

/**
 * Finds the word that a finger wrote by sliding from letter to letter.
 *
 * A word is a line from the middle of its first letter, through the others, to its last one. This looks for the words whose line is
 * most like the path of the finger: it should come close to every letter, in the right order, and in between go the right way.
 * Common words get a head start, and so do words that often follow the one before. The weights below were tuned on real
 * glides from volunteers. GlideTest says how to measure it again.
 *
 * It has no Android classes, and remembers nothing. For one thread only, because it does its sums in the same few arrays every time.
 */
internal class Glide(private val list: WordList, private val own: () -> Map<String, OwnWords.Word> = { emptyMap() }) {
    /** The lines of the word list by their first and last letter, the common ones first. Those of one pair start at [from]. */
    private val lines: IntArray
    private val from = IntArray(26 * 26 + 1)

    init {
        val words = list.words
        val letters = ByteArray(LONGEST)
        fun place(i: Int): Int {
            val n = words.slide(i, letters)
            return if (n < 2) -1 else (letters[0] * 26 + letters[n - 1]) * 100 + 99 - abs(words.number(i))
        }
        val slots = IntArray(26 * 26 * 100 + 1)
        for (i in 0 until words.size) place(i).let { if (it >= 0) slots[it + 1]++ }
        for (i in 1 until slots.size) slots[i] += slots[i - 1]
        for (i in from.indices) from[i] = slots[i * 100]
        lines = IntArray(slots.last())
        for (i in 0 until words.size) place(i).let { if (it >= 0) lines[slots[it]++] = i }
    }

    /** The [score] is how common the word is, minus the [cost] of reading the path as this word. */
    private class Found(val word: String, val score: Float, val cost: Float, val hidden: Boolean)

    // The path as points that lie equally far apart, measured in keys, with the way that the finger goes at each of them.
    private var n = 0
    private var gap = 0f
    private val x = FloatArray(POINTS)
    private val y = FloatArray(POINTS)
    private val wayX = FloatArray(POINTS)
    private val wayY = FloatArray(POINTS)
    private val keyX = FloatArray(26)
    private val keyY = FloatArray(26)

    /** What it costs to touch a letter at a point, and to go from one letter to another up to that point. Filled when first asked for. */
    private val touch = FloatArray(26 * POINTS)
    private val along = FloatArray(26 * 26 * POINTS)
    private val known = BooleanArray(26 * 26)
    private var row = FloatArray(POINTS)
    private var next = FloatArray(POINTS)

    /**
     * The word that was most likely meant, and then up to three others. Empty when the path looks like no word at all. [before] is
     * the text in front of it.
     */
    fun read(path: GlidePath, before: String): List<String> {
        measure(path)
        val words = list.words
        val likely = list.after(Suggester.lastWord(before)).map { words.find(with(Suggester) { it.small() }) }
        val letters = ByteArray(LONGEST)
        val best = ArrayList<Found>(KEEP + 1)

        fun least() = if (best.size < KEEP) -FAR else best.last().score
        fun offer(start: Float, cost: Float, hidden: Boolean, word: () -> String) {
            val score = start - cost
            if (cost >= FAR || score <= least()) return
            best.add(best.indexOfFirst { it.score < score }.let { if (it < 0) best.size else it }, Found(word(), score, cost, hidden))
            if (best.size > KEEP) best.removeAt(KEEP)
        }

        val lasts = near(n - 1, LAST_REACH)
        for (first in near(0, FIRST_REACH)) for (last in lasts) {
            val ends = away(0, first) * FIRST + away(n - 1, last) * LAST
            val pair = first * 26 + last
            for (at in from[pair] until from[pair + 1]) {
                val i = lines[at]
                val number = words.number(i)
                if (abs(number) + FOLLOWS - ends <= least()) break   // and the rest are rarer still
                val start = abs(number) + (if (i in likely) FOLLOWS else 0f) - if (number < 0) HIDDEN else 0f
                val cost = ends + cost(letters, words.slide(i, letters), start - ends - least())
                offer(start, cost, number < 0) { words.key(i) }
            }
        }
        for (mine in own().values) {
            val count = slide(mine.word, letters)
            if (count < 2) continue
            val start = OWN + mine.times * 4
            val ends = away(0, letters[0].toInt()) * FIRST + away(n - 1, letters[count - 1].toInt()) * LAST
            if (start - ends > least()) offer(start, ends + cost(letters, count, start - ends - least()), false) { mine.word }
        }
        val first = best.firstOrNull()?.takeIf { it.cost < NO_WORD * (gap * (n - 1) + 1) } ?: return emptyList()
        // A rude or dark word can be what somebody wrote, but it is never something to offer.
        return (listOf(first) + best.drop(1).filter { !it.hidden && first.score - it.score < UNLIKELY }).map { it.word }.distinct()
    }

    /** The cheapest way to read the whole path as these letters, or [FAR] as soon as it is sure to cost more than [limit]. */
    private fun cost(letters: ByteArray, count: Int, limit: Float): Float {
        row.fill(FAR, 0, n)
        row[0] = 0f   // the first letter is touched where the path starts, and the last one where it ends
        for (j in 1 until count) {
            val line = line(letters[j - 1].toInt(), letters[j].toInt())
            val here = letters[j] * POINTS
            val end = j == count - 1
            var before = FAR
            var least = FAR
            for (i in 0 until n) {
                val way = along[line + i]
                val sum = before + way + if (end) 0f else touch[here + i]
                next[i] = sum
                if (sum < least) least = sum
                if (row[i] - way < before) before = row[i] - way
            }
            if (least > limit) return FAR
            row = next.also { next = row }
        }
        return row[n - 1]
    }

    /** Where in [along] the costs are for going straight from one letter to another. Every point adds what it strays, and how far it goes the wrong way. */
    private fun line(a: Int, b: Int): Int {
        val pair = a * 26 + b
        val start = pair * POINTS
        if (known[pair]) return start
        known[pair] = true
        val dx = keyX[b] - keyX[a]
        val dy = keyY[b] - keyY[a]
        val length = hypot(dx, dy)
        var sum = 0f
        for (i in 0 until n) {
            val share = (((x[i] - keyX[a]) * dx + (y[i] - keyY[a]) * dy) / (length * length)).coerceIn(0f, 1f)
            val offX = x[i] - keyX[a] - share * dx
            val offY = y[i] - keyY[a] - share * dy
            sum += gap * ((offX * offX + offY * offY) * STRAY + (1 - (wayX[i] * dx + wayY[i] * dy) / length) * WRONG_WAY)
            along[start + i] = sum
        }
        return start
    }

    private fun measure(path: GlidePath) {
        for (k in 0 until 26) {
            keyX[k] = path.letters[2 * k] / path.key
            keyY[k] = path.letters[2 * k + 1] / path.key
        }
        val finger = FloatArray(path.finger.size) { path.finger[it] / path.key }
        val count = finger.size / 2
        fun step(i: Int) = hypot(finger[2 * i] - finger[2 * i - 2], finger[2 * i + 1] - finger[2 * i - 1])
        var length = 0f
        for (i in 1 until count) length += step(i)
        n = (ceil(length / GAP).toInt() + 1).coerceIn(3, POINTS)
        gap = length / (n - 1)
        var i = 1
        var walked = 0f
        for (p in 0 until n) {
            val want = p * gap
            while (i < count - 1 && walked + step(i) < want) walked += step(i++)
            val share = step(i).let { if (it == 0f) 0f else ((want - walked) / it).coerceIn(0f, 1f) }
            x[p] = finger[2 * i - 2] + share * (finger[2 * i] - finger[2 * i - 2])
            y[p] = finger[2 * i - 1] + share * (finger[2 * i + 1] - finger[2 * i - 1])
        }
        for (p in 0 until n) {
            val dx = x[minOf(p + 1, n - 1)] - x[maxOf(p - 1, 0)]
            val dy = y[minOf(p + 1, n - 1)] - y[maxOf(p - 1, 0)]
            val length = hypot(dx, dy).coerceAtLeast(.001f)
            wayX[p] = dx / length
            wayY[p] = dy / length
        }
        known.fill(false)
        for (k in 0 until 26) for (p in 0 until n) touch[k * POINTS + p] = away(p, k) * TOUCH
    }

    /** How far a point is from a letter, squared. */
    private fun away(point: Int, letter: Int): Float {
        val dx = x[point] - keyX[letter]
        val dy = y[point] - keyY[letter]
        return dx * dx + dy * dy
    }

    private fun near(point: Int, reach: Float): List<Int> = (0 until 26).filter { away(point, it) < reach * reach }.sortedBy { away(point, it) }

    companion object {
        /** A finger that has moved this far from where it landed, in keys, is not tapping. Hardly any tap slips half as far. */
        const val STARTS = .7f

        private const val POINTS = 36
        private const val GAP = .45f
        private const val LONGEST = 24
        private const val KEEP = 4
        private const val FAR = 1e9f

        // How far off the first and the last letter may be, in keys.
        private const val FIRST_REACH = 1.5f
        private const val LAST_REACH = 1.7f

        // The costs. One point is as much as one step in how common a word is, from 0 to 99.
        private const val FIRST = 40f
        private const val LAST = 12.5f
        private const val TOUCH = 7.7f
        private const val STRAY = 4.3f
        private const val WRONG_WAY = 38f
        private const val FOLLOWS = 13f
        private const val HIDDEN = 17f
        private const val OWN = 70f
        private const val UNLIKELY = 60f
        private const val NO_WORD = 11f   // for every key that the finger passed. One right word in two hundred costs more, and two scribbles in five.

        /** The letters of any word as a finger slides over them: "Zoë" is z, o, e. */
        private fun slide(word: String, into: ByteArray): Int {
            var n = 0
            for (c in Normalizer.normalize(word, Normalizer.Form.NFD)) {
                val letter = (c.code or 32) - 'a'.code
                if (c.code < 128 && letter in 0..25 && n < into.size && (n == 0 || into[n - 1].toInt() != letter)) into[n++] = letter.toByte()
            }
            return n
        }
    }
}
