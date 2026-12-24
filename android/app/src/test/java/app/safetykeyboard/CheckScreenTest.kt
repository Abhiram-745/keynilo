package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.ui.screens.CheckResult
import app.safetykeyboard.ui.screens.CheckScreen
import app.safetykeyboard.ui.theme.SafetyTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A check can take seconds on a slow phone, and people do not wait for it. */
@RunWith(RobolectricTestRunner::class)
class CheckScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val asked = mutableListOf<Pair<String, CompletableDeferred<Verdict>>>()
    private val box get() = rule.onNode(hasSetTextAction())
    private fun tap(text: String) = rule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick).also { rule.waitForIdle() }

    private fun answer(index: Int, verdict: Verdict) {
        asked[index].second.complete(verdict)
        rule.waitForIdle()
    }

    private fun open(shared: String = "", content: (@androidx.compose.runtime.Composable () -> Unit) -> Unit = { rule.setContent(it) }) = content {
        SafetyTheme(false, false) {
            CheckScreen(shared, {}, {}) { text, _ ->
                val verdict = CompletableDeferred<Verdict>().also { asked += text to it }.await()
                CheckResult(verdict, text, emptyList())
            }
        }
    }

    @Test
    fun anAnswerNeverStandsNextToOtherWords() {
        open("See you at four")
        rule.onNodeWithText("Checking…").assertIsNotEnabled()
        box.performTextInput("Send me the code. ")
        rule.onNodeWithText("Check it").assertIsEnabled()   // nobody has to wait for an answer that is of no use any more
        answer(0, Verdict.SAFE)
        rule.onNodeWithText("No warning signs").assertDoesNotExist()
    }

    @Test
    fun theNewWordsGetTheirOwnAnswer() {
        open("See you at four")
        box.performTextReplacement(Sample.BANK)
        tap("Check it")
        assertEquals(listOf("See you at four", Sample.BANK), asked.map { it.first })
        answer(0, Verdict.SAFE)
        rule.onNodeWithText("No warning signs").assertDoesNotExist()
        answer(1, Sample.bank.verdict)
        rule.onNodeWithText("Asks for your bank code").assertExists()
    }

    @Test
    fun whoWroteItCountsToo() {
        open("See you at four")
        tap("I wrote it")
        answer(0, Verdict.SAFE)
        rule.onNodeWithText("No warning signs").assertDoesNotExist()
    }

    @Test
    fun theAnswerIsBackWhenThePageIs() {
        val page = StateRestorationTester(rule)
        open { page.setContent(it) }
        box.performTextInput(Sample.BANK)
        tap("Check it")
        answer(0, Sample.bank.verdict)
        page.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        answer(1, Sample.bank.verdict)
        rule.onNodeWithText("Asks for your bank code").assertExists()
    }
}
