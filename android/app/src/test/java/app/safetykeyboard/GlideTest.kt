package app.safetykeyboard

import app.safetykeyboard.data.OwnWords
import app.safetykeyboard.keyboard.Glide
import app.safetykeyboard.keyboard.GlidePath
import app.safetykeyboard.keyboard.WordList
import java.io.File
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Reads the words that a finger slides over the letters, with the real word list. No phone needed. */
class GlideTest {
    private val list = WordList.read { File("src/main/assets/words", it).inputStream() }
    private val own = mutableMapOf<String, OwnWords.Word>()
    private val glide = Glide(list) { own }

    /** What people write most, without the words of one letter: those are a tap. */
    private val common = list.words.run { (0 until size).filter { number(it) >= 70 }.map(::key).filter { word -> word.lowercase().filter { it in 'a'..'z' }.toSet().size > 1 } }

    private fun read(word: String, before: String = "") = glide.read(slide(word), before)

    @Test
    fun readsWhatASteadyFingerWrites() {
        val words = """hello thanks tomorrow birthday please because appointment weekend grandad mum doctor surgery tonight dinner
            lovely Monday London football homework message password account money keyboard colour favourite
            it's don't I'm that's can't I'll you're didn't what's he's let's won't they're couldn't""".split(Regex("\\s+"))
        assertEquals(emptyList<String>(), words.filter { read(it).firstOrNull() != it }.map { "$it as ${read(it)}" })
    }

    /** Words that look alike on the keys, such as "of" and "if", cannot all come first. The strip has the others. */
    @Test
    fun readsWhatAShakyFingerWrites() {
        for ((shaky, first, offered) in listOf(Triple(.0, 95, 99), Triple(.2, 90, 98), Triple(.35, 75, 93))) {
            val random = Random(1)
            val found = common.map { it to glide.read(slide(it, shaky, random), "") }
            assertTrue("$shaky: right at once", found.count { (word, read) -> read.firstOrNull() == word } * 100 >= first * common.size)
            assertTrue("$shaky: right or offered", found.count { (word, read) -> word in read } * 100 >= offered * common.size)
        }
    }

    @Test
    fun theWordBeforeHelpsToChoose() {
        assertEquals("teen", read("ten").first())
        assertEquals("ten", read("ten", "in the top ").first())
        assertEquals("polls", read("pools").first())
        assertEquals("pools", read("pools", "Swimming ").first())
    }

    @Test
    fun offersWhatElseItCanBe() {
        assertEquals("to", read("to").first())
        assertTrue("a double letter looks the same", "too" in read("to"))
        assertEquals(1, read("tomorrow").size)
        for (word in common) read(word).let { assertEquals("$word twice", it.distinct(), it); assertTrue(it.size <= 4) }
    }

    /** If somebody writes these, they are written: the check has to see them. But the strip never brings them up. */
    @Test
    fun writesRudeAndDarkWordsButNeverOffersThem() {
        for (word in listOf("kill", "suicide", "murder", "bastard")) assertEquals(word, read(word).first())
        val hidden = list.words.run { (0 until size).filter { number(it) < 0 }.map(::key).toSet() }
        for (word in common + hidden) for (other in read(word).drop(1)) assertFalse("$other for $word", other in hidden)
        val turned = common.filter { read(it).first() in hidden }
        assertEquals("and a common word never turns into one", emptyList<String>(), turned)
    }

    @Test
    fun readsTheWordsThatThePersonHasTaughtIt() {
        assertFalse("Florbina" in read("florbina"))
        own["florbina"] = OwnWords.Word("Florbina", 2)
        own["zoë"] = OwnWords.Word("Zoë", 2)
        assertEquals("Florbina", read("florbina").first())
        assertEquals("the accent is not on the keys", "Zoë", read("zoe").first())
    }

    @Test
    fun aScribbleIsNoWord() {
        val keys = letterKeys()
        val round = FloatArray(400) { i -> if (i % 2 == 0) 500 + 300 * cos(i / 16f) else 200 + 150 * sin(i / 16f) }
        assertEquals("round and round", emptyList<String>(), glide.read(GlidePath(round, keys, 100f), ""))
        assertEquals("to and fro", emptyList<String>(), read("gfgfgfgf"))
        for (points in listOf(FloatArray(4), FloatArray(20) { 5f }, FloatArray(2_000) { 1e6f * it })) glide.read(GlidePath(points, keys, 100f), "")   // and nothing breaks
    }

    /** A glide is read when the finger lifts, and the next one is on its way. */
    @Test
    fun isQuick() {
        common.forEach { read(it) }
        val start = System.nanoTime()
        common.forEach { read(it) }
        val each = (System.nanoTime() - start) / 1_000_000.0 / common.size
        assertTrue("$each ms a word", each < 20)
    }

    /**
     * How it does with the fingers of real people. tools/words/glides.py says where to get their glides, because they are not in
     * this project. Run it after a change to the weights or to the list:
     *
     *     ./gradlew testDebugUnitTest --tests '*GlideTest' -Dsafety.glides=/path/glides.txt
     */
    @Test
    fun readsTheGlidesOfRealPeople() {
        val file = System.getProperty("safety.glides")
        assumeTrue("no glides given", file != null)
        var all = 0
        var known = 0
        var first = 0
        var offered = 0
        File(file!!).forEachLine { line ->
            val (word, before, row, points) = line.split('\t')
            all++
            if (list.words.find(word.lowercase()) < 0) return@forEachLine
            val finger = points.split(' ', ',').map { it.toFloat() }.toFloatArray()
            val read = glide.read(GlidePath(finger, letterKeys(row.toFloat()), minOf(100f, row.toFloat())), if (before == ".") "" else "$before ")
            known++
            if (read.firstOrNull().equals(word, ignoreCase = true)) first++
            if (read.any { it.equals(word, ignoreCase = true) }) offered++
        }
        println("%d glides, %d with a word from the list. Right at once: %.1f%%, right or offered: %.1f%%".format(all, known, 100.0 * first / known, 100.0 * offered / known))
        assertTrue("$first of $known right at once", first > known * .88)
        assertTrue("$offered of $known right or offered", offered > known * .96)
    }
}
