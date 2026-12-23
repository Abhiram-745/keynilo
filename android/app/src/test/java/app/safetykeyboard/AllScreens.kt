package app.safetykeyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import app.safetykeyboard.ui.theme.SafetyColor

/** Every screen, and every state that has words of its own. LayoutTest measures them, and ContrastTest looks at their colours. */
object AllScreens {
    private val home = HomeData("Bartholomew", Protection.Unfinished, Sample.week, Sample.alerts, true, Sample.NOW, ModelState.Failed(Failure.NETWORK, 5))
    val choices = Settings.Snapshot(true, "Sam", true, true, Carefulness.CAREFUL, true, setOf("a"), 0, false, true, true, true, true)
    val setup = SetupStatus(true, false, false)

    val all: Map<String, @Composable () -> Unit> = mapOf(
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
    @Composable private fun Sheet(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.background(SafetyColor.Page).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), content = content)
    @Composable private fun Board(setUp: KeyboardState.() -> Unit) = KeyboardSurface(KeyboardState().apply { start(false, "search") }.apply(setUp), NoKeys)
}
