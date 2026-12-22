package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.model.Failure
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.MainTabs
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.screens.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A small phone, and the largest text that Android offers. No word may be cut off, and every button must be easy to hit. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w320dp-h568dp-xhdpi")
class LayoutTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val home = HomeData("Bartholomew", Protection.Unfinished, Sample.week, Sample.alerts, true, Sample.NOW, ModelState.Failed(Failure.NETWORK, 5))
    private val choices = Settings.Snapshot(true, "Sam", true, true, Carefulness.CAREFUL, true, setOf("a"), 0, false)
    private val setup = SetupStatus(true, false, false)

    private val screens: Map<String, @Composable () -> Unit> = mapOf(
        "welcome" to { WelcomeScreen({}, {}) },
        "how" to { HowScreen({}, {}, 1) },
        "promise" to { PromiseScreen({}, {}) },
        "turn on" to { TurnOnScreen(setup, {}, {}, {}, {}) },
        "all set" to { AllSetScreen({}, {}) },
        "home" to { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } },
        "people" to { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, {}) } },
        "help" to { MainTabs(Tab.Help, {}) { HelpScreen {} } },
        "settings" to { MainTabs(Tab.Settings, {}) { SettingsScreen(choices, setup, 3, ModelState.Ready, SettingsActions()) } },
        "alert" to { AlertDetailScreen(Sample.bank, emptyList(), AlertActions()) },
        "alert, done" to { AlertDetailScreen(Sample.chat.copy(state = AlertState.BLOCKED), emptyList(), AlertActions()) },
        "alerts" to { AlertListScreen(Sample.alerts, Sample.NOW, {}, {}) },
        "practice" to { PracticeScreen("Grandmother", {}, 0) },
        "model" to { ModelScreen(ModelState.NotDownloaded, 807_694_368, false, true, ModelActions()) },
        "privacy" to { AboutPrivacyScreen(true, {}, {}) },
        "check" to { CheckScreen("", {}, {}) { t, _ -> CheckResult(Sample.bank.verdict, t, emptyList()) } },
    )

    private fun onEach(larger: Boolean, fontScale: Float, look: (String) -> Unit) {
        var name by mutableStateOf(screens.keys.first())
        rule.setContent { Frame(larger, fontScale) { key(name) { screens.getValue(name)() } } }
        for (screen in screens.keys) {
            name = screen
            rule.waitForIdle()
            look(screen)
        }
    }

    /**
     * Not hasVisualOverflow: that is also true when a line is a fraction of a pixel wider than its box. Text that must
     * not wrap (headlines that shrink to fit, chart and tab labels) reports a layout that it does not use, so the
     * screenshots with huge text look after those.
     */
    private fun TextLayoutResult.isCutOff(): Boolean = layoutInput.softWrap && (
        (0 until lineCount).any { isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 2 } ||
            getLineBottom(lineCount - 1) > size.height + 2 || getLineEnd(lineCount - 1) < layoutInput.text.length
        )

    /** A word that is wider than its box is split anywhere, which looks like a mistake. */
    private fun TextLayoutResult.splitsAWord(): Boolean = (0 until lineCount - 1).any {
        val end = getLineEnd(it)
        val text = layoutInput.text
        end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter()
    }

    private fun cutOff(): List<String> = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes().mapNotNull { node ->
            val result = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(result)
            // The name on the home screen is the one text that may end in dots.
            result.firstOrNull()?.takeIf { (it.isCutOff() || it.splitsAWord()) && "Bartholomew" !in it.layoutInput.text }?.layoutInput?.text?.text
        }

    @Test
    fun nothingIsCutOffWithHugeText() {
        val problems = mutableListOf<String>()
        onEach(larger = false, fontScale = 2f) { screen -> cutOff().mapTo(problems) { "$screen: $it" } }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun nothingIsCutOffWithOurOwnLargerText() {
        val problems = mutableListOf<String>()
        onEach(larger = true, fontScale = 1.3f) { screen -> cutOff().mapTo(problems) { "$screen: $it" } }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun everyButtonIsBigEnoughAndHasAName() {
        val problems = mutableListOf<String>()
        onEach(larger = false, fontScale = 1f) { screen ->
            rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().forEach { node ->
                val words = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString { it.text } +
                    node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.joinToString()
                val size = with(rule.density) { node.size.let { it.width.toDp() to it.height.toDp() } }   // not the bounds, which are zero below the fold
                if (words.isBlank() && SemanticsProperties.EditableText !in node.config) problems += "$screen: a button has no name"
                // Keys are as wide as any keyboard's. Everything else is at least 48 by 48.
                if (screen != "practice" && (size.first < 47.5.dp || size.second < 47.5.dp)) problems += "$screen: \"$words\" is only $size"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun theWaysOutAreReachableOnASmallPhone() {
        rule.setContent { Frame(fontScale = 2f) { AlertDetailScreen(Sample.bank, emptyList(), AlertActions()) } }
        for (label in listOf("Block sender", "Ask someone I trust", "It’s fine")) rule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theLastRowScrollsClearOfTheTabBar() {
        rule.setContent { Frame { MainTabs(Tab.Settings, {}) { SettingsScreen(choices, setup, 3, ModelState.Unsupported, SettingsActions()) } } }
        val row = rule.onNodeWithText("Licences").scrollClear(rule).fetchSemanticsNode().boundsInRoot
        val bar = rule.onAllNodesWithText("Home").onFirst().fetchSemanticsNode().boundsInRoot
        assertTrue("row ends at ${row.bottom}, bar starts at ${bar.top}", row.bottom <= bar.top)
    }
}
