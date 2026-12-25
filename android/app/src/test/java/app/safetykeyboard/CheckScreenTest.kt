package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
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
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
            CheckScreen(shared, {}, {}, visionOffered = true, checkImage = { error("no picture was given") }) { text, _ ->
                val verdict = CompletableDeferred<Verdict>().also { asked += text to it }.await()
                CheckResult(verdict, text, emptyList())
            }
        }
    }

    @Test
    fun anAnswerNeverStandsNextToOtherWords() {
        open("See you at four")
        rule.onNodeWithText("Checking").assertIsNotEnabled()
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
    fun theAnswerIsBackWhenThePageIs() {
        val page = StateRestorationTester(rule)
        open { page.setContent(it) }
        tap("Type it instead")
        box.performTextInput(Sample.BANK)
        tap("Check it")
        answer(0, Sample.bank.verdict)
        page.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        answer(1, Sample.bank.verdict)
        rule.onNodeWithText("Asks for your bank code").assertExists()
    }

    /** Someone shares a message, and is already in the text box when the answer comes. */
    @Test
    @Config(qualifiers = "w393dp-h450dp")   // what the keyboard leaves of the screen
    fun theBoxStaysWhereSomeoneIsTyping() {
        open("See you at four")
        tapTheBox()
        answer(0, Verdict.SAFE)
        rule.onNodeWithText("No warning signs").assertExists()
        box.assertIsFocused().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w393dp-h450dp")
    fun theAnswerComesIntoViewOnceItIsAskedFor() {
        open()
        tap("Type it instead")
        tapTheBox()
        box.performTextInput(Sample.BANK)
        tap("Check it")
        answer(0, Sample.bank.verdict)
        rule.onNodeWithText("Asks for your bank code").assertIsDisplayed()
    }

    private fun tapTheBox() {
        box.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        box.assertIsFocused()
    }

    /** The page moves when the answer comes. A finger on its way to the text box must not start something else then. */
    @Test
    @Config(qualifiers = "w393dp-h700dp")
    fun aTapThatComesTooLateStartsNothing() {
        open("See you at four")
        val finger = box.fetchSemanticsNode().boundsInRoot.center
        answer(0, Verdict.SAFE)
        rule.onNodeWithText("No warning signs").assertIsDisplayed()
        for (button in listOf("Ask someone I trust")) {
            val place = rule.onNodeWithText(button).fetchSemanticsNode().boundsInRoot
            assertFalse("$button is at $place now, under a finger at $finger", place.contains(finger))
        }
    }

    @Test
    fun whatWasCopiedIsCheckedInOneTap() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        app.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("", Sample.BANK))
        open()
        tap("Paste a message")
        answer(0, Sample.bank.verdict)
        assertEquals(Sample.BANK, asked.single().first)
        rule.onNodeWithText("Asks for your bank code").assertExists()
    }
}
