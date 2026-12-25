package app.safetykeyboard

import app.safetykeyboard.detect.NativeLlama
import app.safetykeyboard.insights.Summary
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The real model on a computer, writing the paragraph on the insights page. It only runs when asked, like NativeEngineTest and
 * with the same two settings. Run it before every release with a new model:
 *
 *     ./gradlew testDebugUnitTest --tests '*InsightsEngineTest' -Dsafety.engine.lib=/path/libsafety_llama.so -Dsafety.engine.model=/path/model.gguf
 */
class InsightsEngineTest {
    private val weeks = listOf(
        listOf("There were 6 alerts this week, up from 2 the week before.", "5 of the 6 were about Sam.", "4 of the 6 were possible scams.", "Most came in the evening."),
        listOf("There was 1 alert this week, down from 4 the week before.", "It was about Mia.", "It was a possible cry for help.", "It came at night."),
        listOf("There were 3 alerts this week, the same as the week before.", "All 3 were about Grandad Joe.", "2 of the 3 were possible requests to keep a secret.", "Most came in the morning."),
        listOf("There were 9 alerts this week, up from 1 the week before.", "5 of the 9 were about Sam.", "1 of the 9 was a possible cry for help.", "6 of the 9 were possible threats or bullying.", "5 of the 9 came on Tuesday."),
        listOf("There were 2 alerts this week, down from 7 the week before.", "Both were about Grandad Joe.", "Both were possible scams.", "Both came in the afternoon."),
        listOf("There were 5 alerts this week, up from none the week before.", "They were about Sam and Mia.", "2 of the 5 were possible cries for help.", "3 of the 5 were possible scams.", "Most came at night."),
        listOf("There were 4 alerts this week.", "3 of the 4 were about Dadi.", "All 4 were possible threats or bullying.", "All 4 came in the afternoon."),
        listOf("There was 1 alert this week.", "It was about Zoë.", "It was a possible scam.", "It came in the morning."),
        listOf("There were 12 alerts this week, down from 15 the week before.", "7 of the 12 were about Grandad Joe.", "11 of the 12 were possible scams.", "8 of the 12 came on Saturday.", "Most came in the morning."),
        listOf("There were 2 alerts this week, the same as the week before.", "They were about Ben and Asha.", "Both came in the evening."),
    )

    @Test
    fun theParagraphIsNearlyAlwaysGoodEnoughToShow() {
        val lib = System.getProperty("safety.engine.lib")
        val model = System.getProperty("safety.engine.model")
        assumeTrue("no engine given", lib != null && model != null)
        System.load(lib!!)
        val handle = NativeLlama.load(model!!.toByteArray(), Summary.PROMPT.toByteArray(), Summary.GRAMMAR.toByteArray(), 1024, 4, lean = true)
        assertNotEquals(0L, handle)
        try {
            val shown = weeks.count { notes ->
                val answer = NativeLlama.classify(handle, Summary.question(notes).toByteArray(), Summary.MAX_TOKENS)?.let { String(it) }
                (Summary.checked(notes, answer) != null).also { println("${if (it) "shown" else "TURNED DOWN"}: ${notes.joinToString(" ")}\n    $answer") }
            }
            println("$shown of ${weeks.size}")
            assertTrue("only $shown of ${weeks.size}", shown >= weeks.size * 7 / 10)
        } finally {
            NativeLlama.free(handle)
        }
    }
}
