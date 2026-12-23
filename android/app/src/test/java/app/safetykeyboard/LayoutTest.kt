package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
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
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.KeyboardSurface
import app.safetykeyboard.keyboard.Suggestion
import app.safetykeyboard.listen.ChatApps
import app.safetykeyboard.model.Connection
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
    private val choices = Settings.Snapshot(true, "Sam", true, true, Carefulness.CAREFUL, true, setOf("a"), 0, false, true, true, true, true)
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
        "model" to { Model(ModelState.NotDownloaded, Connection.MOBILE) },
        "model, offline" to { Model(ModelState.NotDownloaded, Connection.OFFLINE) },
        "model, waiting for the network" to { Model(ModelState.Waiting(5_000_000, wifiOnly = false), Connection.OFFLINE) },
        "model, waiting for Wi-Fi" to { Model(ModelState.Waiting(5_000_000, wifiOnly = true), Connection.MOBILE) },
        "model, dropped" to { Model(ModelState.Waiting(5_000_000, wifiOnly = true, again = true), Connection.WIFI) },
        "model, downloading" to { Model(ModelState.Downloading(400_000_000), Connection.WIFI) },
        "model, paused" to { Model(ModelState.Paused(400_000_000), Connection.MOBILE) },
        "model, no space" to { Model(ModelState.Failed(Failure.NO_SPACE, 0), Connection.WIFI) },
        "model, ready" to { Model(ModelState.Ready, Connection.WIFI) },
        "sheet, person" to { Sheet { PersonSheetContent(Sample.people.first(), {}, {}, {}) } },
        "sheet, new person" to { Sheet { EditPersonContent(null, {}, {}) } },
        "sheet, ask" to { Sheet { AskSheetContent(Sample.people) {} } },
        "sheet, block" to { Sheet { BlockSheetContent(Sample.bank, {}, {}) } },
        "sheet, consent" to { Sheet { ConsentContent(Disclosure.notifications, {}, {}) } },
        "sheet, apps" to { Sheet { AppsContent(ChatApps.known, setOf("com.whatsapp"), "Save") {} } },
        "keyboard" to { Board {} },
        "keyboard, signs" to { Board { toggleSymbols() } },
        "keyboard, numbers" to { Board { start(numbers = true, enter = "search", extra = "+") } },
        "privacy" to { AboutPrivacyScreen(true, {}, onPolicy = {}) {} },
        "home, offline" to { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(model = ModelState.Waiting(5_000_000, wifiOnly = true), offline = true), HomeActions()) } },
        "keyboard, words" to { Board { suggestions = listOf(Suggestion("tomoro", Suggestion.Kind.Typed), Suggestion("tomorrow", Suggestion.Kind.Fix), Suggestion("hi")) } },
        "check, short of memory" to { CheckScreen("See you at four", {}, {}) { text, _ -> CheckResult(app.safetykeyboard.detect.Verdict.SAFE, text, emptyList(), shortOfMemory = true) } },
        "settings, offline" to { MainTabs(Tab.Settings, {}) { SettingsScreen(choices, setup, 3, ModelState.NotDownloaded, SettingsActions(), offline = true) } },
        "check, rules only" to { CheckScreen(Sample.BANK, {}, {}, rulesOnly = true) { t, _ -> CheckResult(Sample.bank.verdict, t, emptyList()) } },
        "check" to { CheckScreen("", {}, {}) { t, _ -> CheckResult(Sample.bank.verdict, t, emptyList()) } },
    )

    @Composable private fun Model(state: ModelState, connection: Connection) = ModelScreen(state, 807_690_944, connection, false, ModelActions())
    @Composable private fun Sheet(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), content = content)
    @Composable private fun Board(setUp: KeyboardState.() -> Unit) = KeyboardSurface(KeyboardState().apply { start(false, "search") }.apply(setUp), NoKeys)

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
                if (screen != "practice" && !screen.startsWith("keyboard") && (size.first < 47.5.dp || size.second < 47.5.dp)) problems += "$screen: \"$words\" is only $size"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    /** TalkBack users jump from heading to heading, and hear what kind of thing they are on. */
    @Test
    fun screenReadersHearWhatThingsAre() {
        val problems = mutableListOf<String>()
        onEach(larger = false, fontScale = 1f) { screen ->
            val all = rule.onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes()
            if (!screen.startsWith("sheet") && !screen.startsWith("keyboard") && all.none { SemanticsProperties.Heading in it.config }) problems += "$screen: no heading"
            all.filter { SemanticsActions.OnClick in it.config && SemanticsProperties.EditableText !in it.config }.forEach { node ->
                val name = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString { it.text } + node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                if (SemanticsProperties.Role !in node.config) problems += "$screen: $name is not said to be a button"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    /** Long words leave little room for the ring. It may shrink, or scroll away, but not run into the title. */
    @Test
    fun theProgressRingStaysRoundAndClearOfTheWords() {
        val problems = mutableListOf<String>()
        var scale by mutableStateOf(1f)
        var name by mutableStateOf("model")
        rule.setContent { Frame(fontScale = scale) { key(name, scale) { screens.getValue(name)() } } }
        for (size in listOf(1f, 1.3f, 1.6f, 2f)) for (screen in screens.keys.filter { it.startsWith("model") }) {
            scale = size
            name = screen
            rule.waitForIdle()
            val ring = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).fetchSemanticsNode()
            val title = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).onFirst().fetchSemanticsNode()
            if (ring.size.width != ring.size.height || ring.size.width < 40 * rule.density.density) problems += "$screen at $size: the ring is ${ring.size}"
            if (ring.positionInRoot.y + ring.size.height > title.positionInRoot.y) problems += "$screen at $size: the ring runs into the title"
        }
        assertEquals(emptyList<String>(), problems)
    }

    /** Rows lie under the glass bar, so by position alone a screen reader would jump between the two. */
    @Test
    fun theTabsAreReadAfterThePage() {
        rule.setContent { Frame { MainTabs(Tab.Settings, {}) { SettingsScreen(choices, setup, 3, ModelState.Ready, SettingsActions()) } } }
        fun group(node: SemanticsNode): SemanticsNode? = generateSequence(node) { it.parent }.firstOrNull { it.config.getOrElse(SemanticsProperties.IsTraversalGroup) { false } }
        fun turn(node: SemanticsNode?) = node?.config?.getOrElse(SemanticsProperties.TraversalIndex) { 0f }
        val tab = group(rule.onAllNodesWithText("Help").onFirst().fetchSemanticsNode())
        val row = group(rule.onNodeWithText("Licences").fetchSemanticsNode())
        assertTrue("two groups", tab != null && row != null && tab.id != row.id)
        assertTrue("the page comes first", turn(row)!! < turn(tab)!!)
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
