package app.safetykeyboard.keyboard

import android.content.Context
import java.io.InputStream

/**
 * A sorted text file in memory, one entry a line, looked up by its first word. It stays one block of bytes: as 45,000
 * separate strings it would need ten times the memory, and seconds to load on a slow phone.
 */
internal class Lines(private val bytes: ByteArray) {
    private val starts: IntArray

    init {
        var n = 0
        for (b in bytes) if (b == NEW_LINE) n++
        starts = IntArray(n + 1)
        var i = 1
        for (at in bytes.indices) if (bytes[at] == NEW_LINE) starts[i++] = at + 1
    }

    val size get() = starts.size - 1

    /** The first word of line [i], as it is written. */
    fun key(i: Int): String {
        var end = starts[i]
        while (bytes[end] != SPACE) end++
        return String(bytes, starts[i], end - starts[i], Charsets.US_ASCII)
    }

    /** What comes after the first word. */
    fun rest(i: Int): String = String(bytes, starts[i], starts[i + 1] - 1 - starts[i], Charsets.US_ASCII).substringAfter(' ')

    /** The line ends in a number, with a "!" after it or not. Read without making a string, because thousands are read for one key. */
    fun number(i: Int): Int {
        var at = starts[i + 1] - 2
        val marked = bytes[at] == MARK
        if (marked) at--
        val n = bytes[at] - ZERO + if (bytes[at - 1] == SPACE) 0 else (bytes[at - 1] - ZERO) * 10
        return if (marked) -n else n
    }

    /**
     * How a finger slides over the first word: its letters as numbers from 0 for a, without signs, and a double letter once.
     * They go [into] the array, because thousands are read for one glide. Returns how many there are.
     */
    fun slide(i: Int, into: ByteArray): Int {
        var n = 0
        var at = starts[i]
        while (bytes[at] != SPACE && n < into.size) {
            val letter = (bytes[at++].toInt() or 32) - 'a'.code
            if (letter in 0..25 && (n == 0 || into[n - 1].toInt() != letter)) into[n++] = letter.toByte()
        }
        return n
    }

    /** The line for this word in small letters, or -1. */
    fun find(word: CharSequence): Int = first(word).let { if (it < size && compare(it, word, whole = true) == 0) it else -1 }

    /** All lines whose first word starts like this. */
    fun startingWith(prefix: CharSequence): IntRange {
        val from = first(prefix)
        var low = from
        var high = size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (compare(mid, prefix, whole = false) <= 0) low = mid + 1 else high = mid
        }
        return from until low
    }

    private fun first(word: CharSequence): Int {
        var low = 0
        var high = size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (compare(mid, word, whole = true) < 0) low = mid + 1 else high = mid
        }
        return low
    }

    private fun compare(line: Int, word: CharSequence, whole: Boolean): Int {
        var at = starts[line]
        for (c in word) {
            val b = bytes[at++].toInt()
            if (b == SPACE.toInt()) return -1
            val small = if (b in 65..90) b + 32 else b
            if (small != c.code) return small - c.code
        }
        return if (!whole || bytes[at] == SPACE) 0 else 1
    }

    private companion object {
        const val NEW_LINE = '\n'.code.toByte()
        const val SPACE = ' '.code.toByte()
        const val MARK = '!'.code.toByte()
        const val ZERO = '0'.code
    }
}

/** The words that come with the app. tools/words/build.py makes the three files and explains them. */
class WordList internal constructor(internal val words: Lines, private val next: Lines, private val slips: Lines) {

    /** What often follows this word, best first. "." stands for the start of a sentence. */
    fun after(word: String): List<String> = next.find(word).let { if (it < 0) emptyList() else next.rest(it).split(' ') }

    /** What was meant, for the slips that spelling alone does not explain, such as "alot". */
    fun meant(word: String): String? = slips.find(word).let { if (it < 0) null else slips.rest(it) }

    companion object {
        @Volatile private var instance: WordList? = null

        /** Takes a moment the first time, so call it from a background thread. */
        fun get(context: Context): WordList = instance ?: synchronized(this) {
            instance ?: read { context.applicationContext.assets.open("words/$it") }.also { instance = it }
        }

        internal fun read(open: (String) -> InputStream): WordList {
            fun lines(name: String) = Lines(open(name).use { it.readBytes() })
            return WordList(lines("words.txt"), lines("next.txt"), lines("fixes.txt"))
        }
    }
}
