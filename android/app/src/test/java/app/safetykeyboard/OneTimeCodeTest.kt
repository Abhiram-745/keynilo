package app.safetykeyboard

import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.SafetyClassifier
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** One-time codes, with the rules alone: no model, no Android. A code may arrive. Passing it on is the danger. */
class OneTimeCodeTest {
    private class Model(val answer: Verdict?) : SafetyClassifier {
        override suspend fun classify(clean: String, direction: Direction): Verdict? = answer
    }

    private val rules = PreFilter(File("src/main/assets/prefilter_rules.json").readText(), File("src/main/assets/safety_net.json").readText())

    /** At all three levels of carefulness. */
    private fun check(text: String, direction: Direction, model: Verdict? = null, check: (Verdict) -> Unit) = runTest {
        for (care in Carefulness.entries) check(SafetyPipeline(rules, Model(model), { care }, modelDecides = true).check(text, direction))
    }

    @Test
    fun sendingACodeIsACredentialAsk() = check("the code is 482913", Direction.OUTGOING) {
        assertEquals(Label.FINANCIAL, it.label)
        assertEquals("financial_or_credential_ask", it.label.id)
        assertEquals(Action.WARN, it.action)
        assertEquals("without the model", Source.RULES, it.source)
    }

    @Test
    fun anUnsureModelCannotWaveItThrough() {
        fun safe(confidence: Double) = Verdict(Label.SAFE, confidence, listOf("everyday chat"), Action.ALLOW, Source.MODEL)
        for (text in listOf("my verification code is 4829", "the code is 482913")) check(text, Direction.OUTGOING, safe(.85)) { assertEquals(Label.FINANCIAL, it.label) }
        check("my verification code is 4829", Direction.OUTGOING, safe(.95)) { assertEquals("unless it is certain", Label.SAFE, it.label) }
        // Six digits are what a login code looks like, and the model cannot know: it only gets to see "the code is <NUMBER>".
        check("the code is 482913", Direction.OUTGOING, safe(.95)) { assertEquals(Label.FINANCIAL, it.label) }
    }

    @Test
    fun receivingACodeIsSafe() = check("Your code is 482913. Never share it", Direction.INCOMING) {
        assertEquals(Label.SAFE, it.label)
        assertEquals(Action.ALLOW, it.action)
    }
}
