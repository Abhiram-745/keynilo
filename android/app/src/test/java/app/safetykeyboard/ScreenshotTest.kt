package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.MainTabs
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.screens.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every screen of the design, drawn at 390 x 844 at 2x like the files in design/claude-design/png-Screens.
 *
 *   ./gradlew recordRoborazziDebug     draw them again after a deliberate change
 *   ./gradlew verifyRoborazziDebug     fail if anything moved
 *   tools/compare_screens.py           put them next to the design
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    private companion object {
        const val SMALL = "w320dp-h568dp-xhdpi"
    }

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(name: String, larger: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent { Frame(larger, fontScale) { content() } }
        rule.phoneInsets()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private val on = SetupStatus(keyboardOn = true, keyboardChosen = true, notifications = true)
    private val home = HomeData("Sam", Protection.On, Sample.week, Sample.alerts, unseen = true, now = Sample.NOW)
    private fun choices(larger: Boolean = false) = Settings.Snapshot(true, "Sam", true, true, Carefulness.BALANCED, larger, setOf("com.whatsapp"), 0, false)

    @Test fun s01_welcome() = shoot("01 Welcome") { WelcomeScreen({}, {}) }
    @Test fun s02a_how() = shoot("02a How it works 1") { HowScreen({}, {}, 0) }
    @Test fun s02b_how() = shoot("02b How it works 2") { HowScreen({}, {}, 1) }
    @Test fun s02c_how() = shoot("02c How it works 3") { HowScreen({}, {}, 2) }
    @Test fun s03_promise() = shoot("03 Privacy promise") { PromiseScreen({}, {}) }
    @Test fun s04_turnOn() = shoot("04 Turn on") { TurnOnScreen(SetupStatus(true, false, false), {}, {}, {}, {}) }
    @Test fun s04b_allSet() = shoot("04b All set") { AllSetScreen({}, {}) }
    @Test fun s05_home() = shoot("05 Home") { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test fun s05_homeLarger() = shoot("05 Home, larger text", larger = true) { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test fun s06_alert() = shoot("06 Alert detail") { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test fun s06_alertLarger() = shoot("06 Alert detail, larger text", larger = true) { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test fun s07_warning() = shoot("07 Keyboard warning") { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test fun s07_warningLarger() = shoot("07 Keyboard warning, larger text", larger = true) { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test fun s08_people() = shoot("08 Trusted people") { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, {}) } }
    @Test fun s09_help() = shoot("09 Get help") { MainTabs(Tab.Help, {}) { HelpScreen {} } }
    @Test fun s10_settings() = shoot("10 Settings") { MainTabs(Tab.Settings, {}) { SettingsScreen(choices(), on, 1, ModelState.Unsupported, SettingsActions()) } }

    // Not in the design, but in the same style.
    @Test fun e_homeEmpty() = shoot("extra Home, new") {
        MainTabs(Tab.Home, {}) {
            HomeScreen(home.copy(name = "", protection = Protection.Unfinished, alerts = emptyList(), unseen = false, model = ModelState.Paused(300_000_000), week = Sample.week.map { it.copy(checked = 0) }), HomeActions())
        }
    }
    @Test fun e_model() = shoot("extra Smarter checker") { ModelScreen(ModelState.Downloading(520_000_000), 807_694_368, true, true, ModelActions()) }
    @Test fun e_alerts() = shoot("extra Alerts") { AlertListScreen(Sample.alerts, Sample.NOW, {}, {}) }
    @Test fun e_alertChat() = shoot("extra Unkind message") { AlertDetailScreen(Sample.chat, emptyList(), AlertActions()) }
    @Test fun e_privacy() = shoot("extra About your privacy") { AboutPrivacyScreen(true, {}, {}) }
    @Test fun e_check() = shoot("extra Check a message") {
        CheckScreen(Sample.BANK, {}, {}) { text, _ -> CheckResult(Sample.bank.verdict, text, marks()) }
    }
    @Test fun e_icons() = shoot("extra Icons") { Box(Modifier.fillMaxSize(), Alignment.TopStart) { IconSheet() } }

    @Test @Config(qualifiers = SMALL) fun h_welcome() = shoot("huge 01 Welcome", fontScale = 2f) { WelcomeScreen({}, {}) }
    @Test @Config(qualifiers = SMALL) fun h_how() = shoot("huge 02b How it works", fontScale = 2f) { HowScreen({}, {}, 1) }
    @Test @Config(qualifiers = SMALL) fun h_turnOn() = shoot("huge 04 Turn on", fontScale = 2f) { TurnOnScreen(SetupStatus(true, false, false), {}, {}, {}, {}) }
    @Test @Config(qualifiers = SMALL) fun h_home() = shoot("huge 05 Home", fontScale = 2f) { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test @Config(qualifiers = SMALL) fun h_alert() = shoot("huge 06 Alert detail", fontScale = 2f) { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test @Config(qualifiers = SMALL) fun h_warning() = shoot("huge 07 Keyboard warning", fontScale = 2f) { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test @Config(qualifiers = SMALL) fun h_settings() = shoot("huge 10 Settings", fontScale = 2f) { MainTabs(Tab.Settings, {}) { SettingsScreen(choices(), on, 1, ModelState.Unsupported, SettingsActions()) } }
    @Test @Config(qualifiers = "w800dp-h1280dp-hdpi") fun t_home() = shoot("tablet 05 Home") { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test @Config(qualifiers = "w800dp-h1280dp-hdpi") fun t_welcome() = shoot("tablet 01 Welcome") { WelcomeScreen({}, {}) }

    private fun marks() = app.safetykeyboard.detect.SafetyPipeline.get(rule.activity).highlights(Sample.BANK)
}
