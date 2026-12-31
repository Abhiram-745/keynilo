package app.safetykeyboard

import app.safetykeyboard.ui.screens.AccountScreen
import app.safetykeyboard.ui.screens.SimpleHomeScreen
import app.safetykeyboard.ui.screens.InviteScreen
import app.safetykeyboard.ui.screens.InviteActions
import app.safetykeyboard.ui.screens.WhoScreen
import app.safetykeyboard.ui.screens.WelcomeActions
import androidx.activity.ComponentActivity
import android.util.SizeF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Notice
import app.safetykeyboard.detect.Trial
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Action
import app.safetykeyboard.data.Audience
import app.safetykeyboard.detect.Danger
import app.safetykeyboard.connect.Given
import app.safetykeyboard.connect.ButtonsWidget
import app.safetykeyboard.connect.HomeWidget
import app.safetykeyboard.connect.Tip
import app.safetykeyboard.connect.TipWidget
import app.safetykeyboard.connect.WeekWidget
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Role
import app.safetykeyboard.insights.Insights
import app.safetykeyboard.island.Face
import app.safetykeyboard.island.Hole
import app.safetykeyboard.island.IslandActions
import app.safetykeyboard.island.IslandBody
import app.safetykeyboard.island.Kind
import app.safetykeyboard.island.Note
import app.safetykeyboard.island.PhoneIsland
import app.safetykeyboard.island.Place
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.KeyboardSurface
import app.safetykeyboard.keyboard.Suggestion
import app.safetykeyboard.model.Connection
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.MainTabs
import app.safetykeyboard.ui.components.SheetBody
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.screens.*
import app.safetykeyboard.ui.screens.WidgetsScreen
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyTheme
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.ZoneId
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
        const val TALL = "w390dp-h1300dp-xhdpi"
    }

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(name: String, larger: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        var ready by mutableStateOf(false)
        rule.setContent {
            Frame(larger, fontScale) {
                WindowInsets.statusBars   // asked for here, so that the page knows its edges from the first moment, as on a phone
                if (ready) content()
            }
        }
        rule.phoneInsets()
        ready = true
        rule.waitForIdle()
        capture(name)
    }

    private fun capture(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    private val on = SetupStatus(keyboardOn = true, keyboardChosen = true, notifications = true)
    private val home = HomeData("Sam", Protection.On, Sample.week, Sample.alerts, unseen = true, now = Sample.NOW, people = Sample.people)
    private fun choices(larger: Boolean = false) = Settings.Snapshot(true, "Sam", true, true, Carefulness.BALANCED, larger, setOf("com.whatsapp"), 0, false, true, true, true, true)

    @Test fun s01_welcome() = shoot("01 Welcome") { WelcomeScreen(WelcomeActions()) }
    @Test fun s02a_how() = shoot("02a How it works 1") { HowScreen({}, {}, 0) }
    @Test fun s02b_how() = shoot("02b How it works 2") { HowScreen({}, {}, 1) }
    @Test fun s02c_how() = shoot("02c How it works 3") { HowScreen({}, {}, 2) }
    @Test fun s03_promise() = shoot("03 Privacy promise") { PromiseScreen({}, {}) }
    @Test fun s03b_family() = shoot("02 Who is it for") { WhoScreen({}) {} }
    @Test @Config(qualifiers = "+night") fun d_s03b_family() = shoot("dark 02 Who is it for") { WhoScreen({}) {} }
    @Test @Config(qualifiers = SMALL) fun h_promise() = shoot("huge 02 Who is it for", fontScale = 2f) { WhoScreen({}) {} }
    @Test fun s04c_allSetWithSomebody() = shoot("04c All set, with somebody") { AllSetScreen("Sam", {}, {}, {}, trusted = "Mum") }
    @Test fun s04f_allSetFamily() = shoot("04f All set, looked out for") { AllSetScreen("Joe", {}, {}, {}, add = "Add Priya’s number", text = "With Priya’s number, calling them is one tap.") }
    @Test fun s04d_keep() = shoot("04d Keep it running") { KeepSetupScreen(KeepStatus(false), {}, {}) {} }
    @Test fun s04d_keepXiaomi() = shoot("04d Keep it running, Xiaomi") { KeepSetupScreen(KeepStatus(true, xiaomi = true, autostart = false, saver = false), {}, {}) {} }
    @Test @Config(qualifiers = SMALL) fun h_s04d_keep() = shoot("huge 04d Keep it running", fontScale = 2f) { KeepSetupScreen(KeepStatus(false), {}, {}) {} }
    @Test fun e_homeFamily() = shoot("extra Home, family mode") {
        MainTabs(Tab.Home, {}) { HomeScreen(home.copy(alerts = emptyList(), unseen = false, week = Sample.week.map { it.copy(checked = 0) }, familyWaiting = true), HomeActions()) }
    }
    // The setup chapter of the website tour uses these same screens.
    @Test fun setup_start() = shoot("04 Start") { TurnOnScreen(SetupStatus(false, false, false), {}, {}, {}, {}) }
    @Test fun setup_messages() = shoot("04 Messages") { TurnOnScreen(SetupStatus(true, true, false), {}, {}, {}, {}) }
    @Test fun setup_keyboardConsent() = setupConsent("04 Keyboard consent", false)
    @Test fun setup_messageConsent() = setupConsent("04 Message consent", true)

    private fun setupConsent(name: String, messages: Boolean) = shoot(name) {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
            TurnOnScreen(SetupStatus(messages, messages, false), {}, {}, {}, {})
            Box(Modifier.fillMaxSize().background(SafetyColor.Scrim))
            Column(Modifier.fillMaxWidth().background(SafetyColor.Page, SafetyShape.Sheet).padding(top = 25.dp)) {
                SheetBody("Before you turn this on") {
                    ConsentContent(if (messages) Disclosure.notifications else Disclosure.keyboard, {}, {})
                }
            }
        }
    }

    @Test fun s04_turnOn() = shoot("04 Turn on") { TurnOnScreen(SetupStatus(true, false, false), {}, {}, {}, {}) }
    @Test fun s04b_allSet() = shoot("04b All set") { AllSetScreen("Sam", {}, {}, {}) }
    @Test fun s05_home() = shoot("05 Home") { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    private val looked = home.copy(name = "Joe", unseen = false, alerts = Sample.alerts.take(1), family = Shahs.seenBy(Shahs.sam))
    @Test fun s05b_simple() = shoot("05b Simple home") { MainTabs(Tab.Home, {}) { SimpleHomeScreen(looked, HomeActions()) } }
    @Test @Config(qualifiers = "+night") fun d_s05b_simple() = shoot("dark 05b Simple home") { MainTabs(Tab.Home, {}) { SimpleHomeScreen(looked, HomeActions()) } }
    @Test @Config(qualifiers = SMALL) fun h_s05b_simple() = shoot("huge 05b Simple home", fontScale = 2f) { MainTabs(Tab.Home, {}) { SimpleHomeScreen(looked, HomeActions()) } }
    @Test fun s05b_simpleNew() = shoot("05b Simple home, nobody to call yet") { MainTabs(Tab.Home, {}) { SimpleHomeScreen(looked.copy(people = emptyList(), alerts = emptyList()), HomeActions()) } }
    @Test fun s05c_guardian() = shoot("05c Home of a guardian") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(name = "Priya", people = emptyList(), family = Shahs.seenBy(Shahs.priya), familyAlerts = Shahs.alerts), HomeActions()) } }
    @Test fun s05_homeLarger() = shoot("05 Home, larger text", larger = true) { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test fun s06_alert() = shoot("06 Alert detail") { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test fun s06_alertLarger() = shoot("06 Alert detail, larger text", larger = true) { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test fun s07_warning() = shoot("07 Keyboard warning") { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test fun s07_warningLarger() = shoot("07 Keyboard warning, larger text", larger = true) { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test fun s08_people() = shoot("08 Trusted people") { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, null, {}) {} } }
    @Test fun s09_help() = shoot("09 Get help") { MainTabs(Tab.Help, {}) { HelpScreen {} } }
    @Test fun s10_settings() = shoot("10 Settings") { SettingsScreen(choices(), on, SettingsActions(), {}, account = "sam@example.com") }

    @Test fun s10e_simple() = shoot("10e Settings, simple") { SettingsScreen(choices().copy(simpleHome = true), on, SettingsActions(), {}, account = "joe@example.com") }
    @Test @Config(qualifiers = SMALL) fun h_s10e_simple() = shoot("huge 10e Settings, simple", fontScale = 2f) { SettingsScreen(choices().copy(simpleHome = true), on, SettingsActions(), {}, account = "joe@example.com") }
    @Test fun s08b_peopleFamily() = shoot("08b People of a guardian") { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, Shahs.seenBy(Shahs.priya), {}) {} } }
    @Test fun s09b_helpSimple() = shoot("09b Get help, simple") { MainTabs(Tab.Help, {}) { HelpScreen(whose = app.safetykeyboard.data.Audience.OLDER) {} } }
    @Test fun s05d_alertsSimple() = shoot("05d Alerts, simple") { AlertListScreen(Sample.alerts.take(1), Sample.NOW, {}) {} }
    @Test fun f_person() = shoot("family 5e One person") { MemberScreen(Shahs.sam, Shahs.alerts.take(2), app.safetykeyboard.data.Person("Sam", "Family", "07700 900123"), Sample.NOW, MemberActions()) }
    @Test @Config(qualifiers = "+night") fun d_person() = shoot("dark family 5e One person") { MemberScreen(Shahs.sam, Shahs.alerts.take(2), app.safetykeyboard.data.Person("Sam", "Family", "07700 900123"), Sample.NOW, MemberActions()) }
    @Test @Config(qualifiers = "w390dp-h1500dp-xhdpi") fun f_personSettings() = shoot("family 5g One person, settings") { MemberScreen(Shahs.joe.copy(settings = app.safetykeyboard.family.SharedSettings(largerText = true, simpleHome = true, money = true)), Shahs.alerts.takeLast(1), app.safetykeyboard.data.Person("Joe", "Family", "07700 900123"), Sample.NOW, MemberActions()) }
    @Test fun s10f_older() = shoot("10f Age, over 65") { app.safetykeyboard.ui.screens.AgeScreen(choices().copy(audience = Audience.OLDER, closer = Audience.OLDER.closer, readAloud = true, largerText = true), SettingsActions(), {}) }
    @Test fun s10f_young() = shoot("10f Age, under 19") { app.safetykeyboard.ui.screens.AgeScreen(choices().copy(audience = Audience.YOUNG, closer = Audience.YOUNG.closer), SettingsActions(), {}) }
    @Test fun f_personOff() = shoot("family 5f One person, alerts off") { MemberScreen(Shahs.joe, emptyList(), null, Sample.NOW, MemberActions()) }

    // Not in the design, but in the same style.
    @Test fun s10a_checking() = shoot("10a Checking") { CheckingScreen(choices(), on, 1, ModelState.Ready, SettingsActions(), {}, vision = ModelState.NotDownloaded) }
    @Test fun s10b_typing() = shoot("10b Typing") { TypingScreen(choices(), 12, SettingsActions(), {}) }
    @Test fun s10c_look() = shoot("10c Look and language") { LookScreen(choices(), SettingsActions(), {}) }
    @Test fun s10d_setup() = shoot("10d Settings, not finished") { SettingsScreen(choices(), SetupStatus(true, false, false), SettingsActions(), {}, account = "sam@example.com") }
    @Test fun s04a_turnedOn() = shoot("04a Turned on") { TurnOnScreen(SetupStatus(true, true, true), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "+night") fun d_s04a_turnedOn() = shoot("dark 04a Turned on") { TurnOnScreen(SetupStatus(true, true, true), {}, {}, {}, {}) }
    @Test fun s04b_allSetNew() = shoot("04b All set, no name yet") { AllSetScreen("", {}, {}, {}) }
    @Test fun e_homeOnePerson() = shoot("05 Home, one person") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(people = Sample.people.take(1)), HomeActions()) } }
    @Test fun e_homeEmpty() = shoot("extra Home, new") {
        MainTabs(Tab.Home, {}) {
            HomeScreen(home.copy(name = "", protection = Protection.Unfinished, alerts = emptyList(), unseen = false, people = emptyList(), model = ModelState.Paused(300_000_000), week = Sample.week.map { it.copy(checked = 0) }), HomeActions())
        }
    }
    @Test fun e_model() = shoot("extra Smarter checker") { ModelScreen(ModelState.Downloading(520_000_000), 807_690_944, Connection.WIFI, true, ModelActions()) }
    @Test fun e_alerts() = shoot("extra Alerts") { AlertListScreen(Sample.alerts, Sample.NOW, {}, Sample.week) {} }
    @Test fun e_alertChat() = shoot("extra Unkind message") { AlertDetailScreen(Sample.chat, emptyList(), AlertActions()) }
    @Test fun e_privacy() = shoot("extra About your privacy") { AboutPrivacyScreen(true, true, {}) {} }
    @Test fun e_check() = shoot("extra Check a message") {
        CheckScreen(Sample.BANK, {}, {}) { text, _ -> CheckResult(Sample.bank.verdict, text, marks()) }
    }
    @Test fun e_checkEmpty() = shoot("extra Check a message, empty") { CheckScreen("", {}, {}, checkImage = { error("not here") }) { text, _ -> CheckResult(Verdict.SAFE, text, emptyList()) } }
    @Test @Config(qualifiers = "+night") fun d_e_icons() = shoot("dark extra Icons") { IconSheet() }
    @Test fun e_homeHushed() = shoot("extra Home, warnings hidden") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(protection = Protection.Partly, hushed = true), HomeActions()) } }
    @Test fun s04g_notYet() = shoot("04g All set, nothing on yet") { AllSetScreen("Sam", {}, {}, {}, ready = false, text = "Nothing is checked yet. Finish on Home.") }
    @Test fun s09_helpYoung() = shoot("09 Get help, under 19") { MainTabs(Tab.Help, {}) { HelpScreen(whose = app.safetykeyboard.data.Audience.YOUNG) {} } }
    @Test fun e_homeOff() = shoot("extra Home, off") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(protection = Protection.Off), HomeActions()) } }
    @Test fun e_homePartly() = shoot("extra Home, partly on") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(protection = Protection.Partly), HomeActions()) } }
    @Test @Config(qualifiers = "+night") fun d_e_homeOff() = shoot("dark extra Home, off") {
        MainTabs(Tab.Home, {}) { HomeScreen(home.copy(protection = Protection.Off), HomeActions()) }
    }
    @Test @Config(qualifiers = SMALL) fun h_privacy() = shoot("huge About your privacy", fontScale = 2f) { AboutPrivacyScreen(true, true, {}) {} }
    @Test fun e_icons() = shoot("extra Icons") { Box(Modifier.fillMaxSize(), Alignment.TopStart) { IconSheet() } }

    @Test @Config(qualifiers = SMALL) fun h_welcome() = shoot("huge 01 Welcome", fontScale = 2f) { WelcomeScreen(WelcomeActions()) }
    @Test @Config(qualifiers = SMALL) fun h_how() = shoot("huge 02b How it works", fontScale = 2f) { HowScreen({}, {}, 1) }
    @Test @Config(qualifiers = SMALL) fun h_turnOn() = shoot("huge 04 Turn on", fontScale = 2f) { TurnOnScreen(SetupStatus(true, false, false), {}, {}, {}, {}) }
    @Test @Config(qualifiers = SMALL) fun h_home() = shoot("huge 05 Home", fontScale = 2f) { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test @Config(qualifiers = SMALL) fun h_alert() = shoot("huge 06 Alert detail", fontScale = 2f) { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test @Config(qualifiers = SMALL) fun h_warning() = shoot("huge 07 Keyboard warning", fontScale = 2f) { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test @Config(qualifiers = SMALL) fun h_settings() = shoot("huge 10 Settings", fontScale = 2f) { SettingsScreen(choices(), on, SettingsActions(), {}, account = "sam@example.com") }
    @Test @Config(qualifiers = "w800dp-h1280dp-hdpi") fun t_home() = shoot("tablet 05 Home") { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test @Config(qualifiers = "w800dp-h1280dp-hdpi") fun t_welcome() = shoot("tablet 01 Welcome") { WelcomeScreen(WelcomeActions()) }

    @Test fun e_people() = shoot("empty People") { MainTabs(Tab.People, {}) { PeopleScreen(emptyList(), {}, null, {}) {} } }
    @Test fun e_noAlerts() = shoot("empty Alerts") { AlertListScreen(emptyList(), Sample.NOW, {}) {} }
    @Test fun e_download() = shoot("error Download") { ModelScreen(ModelState.Failed(app.safetykeyboard.model.Failure.NETWORK, 260_000_000), 807_690_944, Connection.WIFI, false, ModelActions()) }
    @Test fun e_offline() = shoot("error Offline") { ModelScreen(ModelState.Waiting(260_000_000, wifiOnly = true), 807_690_944, Connection.OFFLINE, false, ModelActions()) }
    @Test fun e_homeOffline() = shoot("error Home, offline") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(model = ModelState.Waiting(260_000_000, wifiOnly = true), offline = true), HomeActions()) } }
    @Test fun e_rulesOnly() = shoot("extra Check a message, rules only") { CheckScreen("See you at four, bring snacks", {}, {}, rulesOnly = true) { text, _ -> CheckResult(Verdict.SAFE, text, emptyList()) } }
    @Test fun e_dropped() = shoot("error Connection dropped") { ModelScreen(ModelState.Waiting(260_000_000, wifiOnly = true, again = true), 807_690_944, Connection.WIFI, false, ModelActions()) }
    @Test @Config(qualifiers = SMALL) fun h_offline() = shoot("huge Offline", fontScale = 2f) { ModelScreen(ModelState.Waiting(260_000_000, wifiOnly = true), 807_690_944, Connection.OFFLINE, true, ModelActions()) }
    @Test fun e_start() = shoot("extra Download on mobile data") { ModelScreen(ModelState.NotDownloaded, 807_690_944, Connection.MOBILE, true, ModelActions()) }
    @Test fun e_done() = shoot("extra Blocked alert") { AlertDetailScreen(Sample.bank.copy(state = app.safetykeyboard.data.AlertState.BLOCKED), marks(), AlertActions()) }

    @Test fun f_intro() = shoot("family 1 About") { FamilyIntroScreen(null, {}, {}, {}, {}) }
    @Test fun f_signIn() = shoot("family 2 Sign in") { SignInScreen(false, null, {}, {}) {} }
    @Test fun f_create() = shoot("family 2b Create") { CreateFamilyScreen("Priya", false, null, {}) { _, _ -> } }
    @Test fun f_invite() = shoot("family 2c Invitation") { InviteScreen(Role.MEMBER, Shahs.invite, emptyList(), null, InviteActions()) }
    @Test fun f_inviteWho() = shoot("family 2d Somebody joined") { InviteScreen(Role.MEMBER, null, listOf("Grandad Joe"), null, InviteActions()) }
    @Test fun f_joinCode() = shoot("family 2g Join") { JoinScreen("Sam", "", false, null, {}, onLater = {}) { _, _ -> } }
    @Test fun f_account() = shoot("family 8 Account") { AccountScreen(app.safetykeyboard.family.User("1", "sam@example.com"), null, {}, {}, {}) {} }
    @Test fun f_join() = shoot("family 2e Invited") { JoinScreen("Sam", "K7M4XQ2P", false, null, {}) { _, _ -> } }
    @Test @Config(qualifiers = "+night") fun d_signIn() = shoot("dark family 2 Sign in") { SignInScreen(false, null, {}, {}) {} }
    @Test fun f_code() = shoot("family 2f Check your email") { CodeScreen("priya@example.com", false, null, {}, {}) {} }
    @Test fun f_guardianQuiet() = shoot("family 5b A guardian, all quiet") { FamilyScreen(Shahs.seenBy(Shahs.priya), emptyList(), "priya@example.com", Sample.NOW, instant = true, mayNotify = true, null, FamilyActions()) }
    @Test @Config(qualifiers = "+night") fun d_about() = shoot("dark family 1 About") { FamilyIntroScreen(null, {}, {}, {}, {}) }
    @Test @Config(qualifiers = "+night") fun d_create() = shoot("dark family 2b Create") { CreateFamilyScreen("Priya", false, null, {}) { _, _ -> } }
    @Test @Config(qualifiers = "+night") fun d_code() = shoot("dark family 2f Check your email") { CodeScreen("priya@example.com", false, null, {}, {}) {} }
    @Test @Config(qualifiers = "+night") fun d_consent() = shoot("dark family 3 May guardians be told") { FamilyConsentScreen("The Shahs", listOf("Priya", "Dev"), "Sam", Role.MEMBER, joining = true, false, null, {}) {} }
    @Test @Config(qualifiers = "+night") fun d_insightsQuiet() = shoot("dark family 7b Insights, nothing yet") { InsightsScreen(Insights.of(Shahs.seenBy(Shahs.priya), emptyList(), Sample.NOW), null, Writer.Notes, {}) }
    @Test @Config(qualifiers = "w390dp-h1900dp-xhdpi") fun f_consentWhole() = shoot("family 3b May guardians be told, whole") { FamilyConsentScreen("The Shahs", listOf("Priya"), "Sam", Role.MEMBER, joining = true, false, null, {}) {} }
    @Test @Config(qualifiers = "w390dp-h1700dp-xhdpi") fun f_guardianWhole() = shoot("family 5c A guardian, whole") { FamilyScreen(Shahs.seenBy(Shahs.priya), Shahs.alerts, "priya@example.com", Sample.NOW, instant = true, mayNotify = true, null, FamilyActions(), invites = listOf(Shahs.invite)) }
    @Test fun f_consentGuardian() = shoot("family 3c Join as a guardian") { FamilyConsentScreen("The Shahs", listOf("Priya"), "Dev", Role.GUARDIAN, joining = true, false, null, {}) {} }
    @Test fun f_alone() = shoot("family 5d A new family") { FamilyScreen(Shahs.seenBy(Shahs.priya, Shahs.priya), emptyList(), "priya@example.com", Sample.NOW, instant = true, mayNotify = true, null, FamilyActions(), rings = true) }
    @Test fun f_consent() = shoot("family 3 May guardians be told") { FamilyConsentScreen("The Shahs", listOf("Priya", "Dev"), "Sam", Role.MEMBER, joining = true, false, null, {}) {} }
    @Test fun f_member() = shoot("family 4 A member") { FamilyScreen(Shahs.seenBy(Shahs.sam), emptyList(), "sam@example.com", Sample.NOW, instant = false, mayNotify = true, null, FamilyActions()) }
    @Test fun f_guardian() = shoot("family 5 A guardian") { FamilyScreen(Shahs.seenBy(Shahs.priya), Shahs.alerts, "priya@example.com", Sample.NOW, instant = true, mayNotify = true, null, FamilyActions(), invites = listOf(Shahs.invite)) }
    private val month = Insights.of(Shahs.seenBy(Shahs.priya, Shahs.priya, Shahs.sam, Shahs.joe.copy(shares = true), Member("6", "Mia", Role.MEMBER)), Shahs.month, Sample.NOW, ZoneId.of("Europe/London"))
    private val written = "There were 6 alerts this week, up from 2 the week before. 5 of the 6 were about Grandad Joe, and 5 of the 6 were possible scams. Most came in the evening."
    @Test @Config(qualifiers = "w390dp-h2200dp-xhdpi") fun f_insights() = shoot("family 7 Insights") { InsightsScreen(month, written, Writer.Ai, {}) }
    @Test @Config(qualifiers = "w390dp-h2200dp-night-xhdpi") fun d_insights() = shoot("dark family 7 Insights") { InsightsScreen(month, written, Writer.Ai, {}) }
    @Test fun f_insightsQuiet() = shoot("family 7b Insights, nothing yet") { InsightsScreen(Insights.of(Shahs.seenBy(Shahs.priya), emptyList(), Sample.NOW), null, Writer.Notes, {}) }
    @Test @Config(qualifiers = "w320dp-h2600dp-xhdpi") fun h_insights() = shoot("huge family 7 Insights", larger = true, fontScale = 1.3f) { InsightsScreen(month, null, Writer.Busy, {}, onModel = {}) }
    @Test fun f_instant() = shoot("family 6 Instant alerts") { InstantScreen(installed = false, connected = false, DEFAULT_NTFY, {}, {}) {} }
    @Test @Config(qualifiers = "+night") fun d_guardian() = shoot("dark family 5 A guardian") { FamilyScreen(Shahs.seenBy(Shahs.priya), Shahs.alerts, "priya@example.com", Sample.NOW, instant = true, mayNotify = true, null, FamilyActions(), invites = listOf(Shahs.invite)) }
    @Test @Config(qualifiers = SMALL) fun h_consent() = shoot("huge family 3 May guardians be told", fontScale = 2f) { FamilyConsentScreen("The Shahs", listOf("Priya", "Dev"), "Sam", Role.MEMBER, joining = true, false, null, {}) {} }

    @Test fun e_tabHeld() = holdTheDrop("extra Tab bar, held")
    @Test @Config(qualifiers = "+night") fun d_tabHeld() = holdTheDrop("dark extra Tab bar, held")

    /** A finger has slid the drop of glass from Home towards the next tab, and has not let go yet. */
    private fun holdTheDrop(name: String) {
        rule.setContent { Frame(false, 1f, still = false) { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } } }
        rule.phoneInsets()
        rule.waitForIdle()
        val (from, to) = listOf("Home", "People").map { rule.onAllNodesWithText(it).onLast().fetchSemanticsNode().boundsInRoot.center }
        rule.onRoot().performTouchInput {
            down(from)
            for (i in 1..20) moveTo(from + (to - from) * (i / 20f * .8f))
        }
        rule.mainClock.advanceTimeBy(400)
        capture(name)
    }

    @Test fun k_letters() = shoot("keyboard Letters") { Keyboard {} }
    @Test fun k_held() {
        rule.setContent { Frame(false, 1f) { Keyboard {} } }
        rule.onNodeWithContentDescription("e").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(600)
        capture("keyboard Held")
    }
    @Test fun k_slide() = slideOver("safety", "keyboard Sliding")
    @Test @Config(qualifiers = "+night") fun k_slide_dark() = slideOver("thanks", "dark keyboard Sliding")

    /** A finger on its way: it has not lifted yet. */
    private fun slideOver(word: String, name: String) {
        rule.setContent { Frame(false, 1f, still = false) { Keyboard { glides = true; suggestions = listOf("the", "to", "that").map { Suggestion(it) } } } }
        rule.waitForIdle()
        val spots = word.map { rule.onNodeWithContentDescription("$it").fetchSemanticsNode().boundsInRoot.center }
        rule.onRoot().performTouchInput {
            down(spots[0])
            for (i in 0..12 * spots.lastIndex) moveTo(catmull(spots, i / 12f))
        }
        capture(name)
    }

    /** A point on a smooth line through these spots, because a finger does not turn sharp corners. */
    private fun catmull(spots: List<Offset>, at: Float): Offset {
        val i = at.toInt().coerceAtMost(spots.lastIndex - 1)
        val t = at - i
        val (a, b, c, d) = (-1..2).map { spots[(i + it).coerceIn(spots.indices)] }
        return (b * 2f + (c - a) * t + (a * 2f - b * 5f + c * 4f - d) * (t * t) + (b * 3f - a - c * 3f + d) * (t * t * t)) * .5f
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land-xxhdpi") fun k_landscape() = shoot("keyboard Landscape") { Keyboard {} }
    @Test @Config(qualifiers = "+night") fun k_dark() = shoot("dark keyboard Letters") { Keyboard {} }
    private val offer = listOf(Suggestion("tomoro", Suggestion.Kind.Typed), Suggestion("tomorrow", Suggestion.Kind.Fix), Suggestion("tomorrows"))
    @Test fun k_words() = shoot("keyboard Words") { Keyboard { suggestions = listOf("morning", "night", "luck").map { Suggestion(it) } } }
    @Test @Config(qualifiers = "+night") fun k_words_dark() = shoot("dark keyboard Words") { Keyboard { suggestions = offer } }
    @Test @Config(qualifiers = SMALL) fun k_words_small() = shoot("huge keyboard Words", larger = true, fontScale = 2f) { Keyboard { suggestions = offer.map { it.copy(word = it.word + "andtomorrow") } } }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xxhdpi") fun k_words_low() = shoot("keyboard Landscape words") { Keyboard { suggestions = offer } }
    @Test fun k_symbols() = shoot("keyboard Symbols") { Keyboard { toggleSymbols() } }
    @Test fun k_emoji() = shoot("keyboard Emoji") { Keyboard { openEmoji() } }
    @Test fun k_phone() = shoot("keyboard Phone") { Keyboard { start(numbers = true, enter = "next", extra = "+") } }

    @Composable
    private fun Keyboard(setUp: KeyboardState.() -> Unit) = Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        KeyboardSurface(KeyboardState().apply { start(false, "send") }.apply(setUp), NoKeys)
    }

    // The same screens on a phone that is set to its dark theme.
    @Test @Config(qualifiers = "+night") fun d_s01_welcome() = shoot("dark 01 Welcome") { WelcomeScreen(WelcomeActions()) }
    @Test @Config(qualifiers = "+night") fun d_s02a_how() = shoot("dark 02a How it works 1") { HowScreen({}, {}, 0) }
    @Test @Config(qualifiers = "+night") fun d_s02b_how() = shoot("dark 02b How it works 2") { HowScreen({}, {}, 1) }
    @Test @Config(qualifiers = "+night") fun d_s02c_how() = shoot("dark 02c How it works 3") { HowScreen({}, {}, 2) }
    @Test @Config(qualifiers = "+night") fun d_s03_promise() = shoot("dark 03 Privacy promise") { PromiseScreen({}, {}) }
    @Test @Config(qualifiers = "+night") fun d_s04_turnOn() = shoot("dark 04 Turn on") { TurnOnScreen(SetupStatus(true, false, false), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "+night") fun d_s04b_allSet() = shoot("dark 04b All set") { AllSetScreen("Sam", {}, {}, {}) }
    @Test @Config(qualifiers = "+night") fun d_s05_home() = shoot("dark 05 Home") { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } }
    @Test @Config(qualifiers = "+night") fun d_s06_alert() = shoot("dark 06 Alert detail") { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test @Config(qualifiers = "+night") fun d_s07_warning() = shoot("dark 07 Keyboard warning") { PracticeScreen("Mum", {}, startDelay = 0) }
    @Test @Config(qualifiers = "+night") fun d_s08_people() = shoot("dark 08 Trusted people") { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, null, {}) {} } }
    @Test @Config(qualifiers = "+night") fun d_s09_help() = shoot("dark 09 Get help") { MainTabs(Tab.Help, {}) { HelpScreen {} } }
    @Test @Config(qualifiers = "+night") fun d_s10_settings() = shoot("dark 10 Settings") { SettingsScreen(choices(), on, SettingsActions(), {}, account = "sam@example.com") }
    @Test @Config(qualifiers = "+night") fun d_e_model() = shoot("dark extra Smarter checker") { ModelScreen(ModelState.Downloading(520_000_000), 807_690_944, Connection.WIFI, true, ModelActions()) }
    @Test @Config(qualifiers = "+night") fun d_e_alertChat() = shoot("dark extra Unkind message") { AlertDetailScreen(Sample.chat, emptyList(), AlertActions()) }
    @Test @Config(qualifiers = "+night") fun d_e_privacy() = shoot("dark extra About your privacy") { AboutPrivacyScreen(true, true, {}) {} }
    @Test @Config(qualifiers = "+night") fun d_e_check() = shoot("dark extra Check a message") {
        CheckScreen(Sample.BANK, {}, {}) { text, _ -> CheckResult(Sample.bank.verdict, text, marks()) }
    }
    @Test @Config(qualifiers = "+night") fun d_e_people() = shoot("dark empty People") { MainTabs(Tab.People, {}) { PeopleScreen(emptyList(), {}, null, {}) {} } }
    @Test @Config(qualifiers = "+night") fun d_e_noAlerts() = shoot("dark empty Alerts") { AlertListScreen(emptyList(), Sample.NOW, {}) {} }

    private val note = Note.of(Sample.bank, "WhatsApp")
    private fun island(face: Face, place: Place = Place(390.dp, 48.dp, Hole(195.dp, 25.dp, 20.dp, 20.dp)), rests: Boolean = false): @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(Color(0xFFCFD7C7))) { SafetyTheme(androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.5f, dark = true) { IslandBody(face, place, IslandActions(), rests = rests, onScreen = true) }; Lens(place) }
    }
    @Test fun i_page() = shoot("island 1 Its page") { IslandScreen(choices().copy(island = true), allowed = true, listening = true, IslandPageActions()) }
    @Test fun i_ask() = shoot("island 2 Before Android allows it") { IslandScreen(choices().copy(island = true), allowed = false, listening = true, IslandPageActions()) }
    @Test fun i_ofPhone() = shoot("island 11 The phone's own") { IslandScreen(choices().copy(island = true), allowed = true, listening = true, IslandPageActions(), own = PhoneIsland.State.Open) }
    @Test fun i_ofPhoneClosed() = shoot("island 12 The phone's own, not allowed yet") { IslandScreen(choices().copy(island = true), allowed = false, listening = true, IslandPageActions(), own = PhoneIsland.State.Closed) }
    @Test fun i_checking() = shoot("island 3 Checking", content = island(Face.Checking(Kind.Mail)))
    @Test fun i_fine() = shoot("island 4 Fine", content = island(Face.Fine(Kind.Mail)))
    @Test fun i_noticed() = shoot("island 5 Noticed", content = island(Face.Noticed(note)))
    @Test fun i_speaking() = shoot("island 6 Speaking", content = island(Face.Speaking(note)))
    @Test fun i_waiting() = shoot("island 7 Waiting", content = island(Face.Waiting(note)))
    @Test fun i_resting() = shoot("island 8 Resting", content = island(Face.Hidden, rests = true))

    @Test @Config(qualifiers = "w390dp-h1900dp-xhdpi") fun i_lineUp() = shoot("island 10 Line it up") {
        IslandScreen(choices().copy(island = true, islandNudge = Settings.Nudge(y = 1)), allowed = true, listening = true, IslandPageActions())
    }

    /** The island on every kind of camera: at rest, busy, waiting and open. */
    @Test @Config(qualifiers = "w1720dp-h2780dp-mdpi") fun i_cameras() = shoot("island 9 Every camera") {
        Column(Modifier.fillMaxSize().background(Color.White).padding(10.dp), Arrangement.spacedBy(8.dp)) {
            for (place in PHONES.values) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (face in listOf(Face.Hidden, Face.Checking(Kind.Mail), Face.Waiting(note), Face.Speaking(note))) Box(Modifier.size(place.width, 268.dp).clipToBounds()) {
                    island(face, place, rests = true)()
                    val notch = place.hole.takeIf { place.notch }
                    if (notch != null) Box(Modifier.offset(notch.x - notch.width / 2).size(notch.width, notch.height).background(Color.Black, RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)))
                }
            }
        }
    }
    @Test @Config(qualifiers = SMALL) fun h_speaking() = shoot("huge island Speaking", fontScale = 2f, content = island(Face.Speaking(note), Place(320.dp, 24.dp)))
    @Test @Config(qualifiers = "+night") fun d_i_page() = shoot("dark island 1 Its page") { IslandScreen(choices().copy(island = true), allowed = true, listening = true, IslandPageActions()) }

    @Test fun k_xiaomi() = shoot("keep 1 Xiaomi") { KeepScreen(KeepStatus(true, xiaomi = true, autostart = false, saver = false), {}) {} }
    @Test fun k_done() = shoot("keep 2 Done") { KeepScreen(KeepStatus(true), {}) {} }
    @Test @Config(qualifiers = "+night") fun d_k_xiaomi() = shoot("dark keep 1 Xiaomi") { KeepScreen(KeepStatus(true, xiaomi = true, autostart = false, saver = false), {}) {} }
    @Test fun k_home() = shoot("keep 3 Home") { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(mayStop = true), HomeActions()) } }

    /** The quick check over somebody's chat, which is still there behind the shade. */
    private fun quick(given: Given, answer: Verdict?): @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
            PracticeScreen("Mum", {})
            Box(Modifier.fillMaxSize().background(SafetyColor.Scrim))
            Column(Modifier.fillMaxWidth().background(SafetyColor.Page, SafetyShape.Sheet).padding(top = 25.dp)) {
                SheetBody("Quick check") { QuickCheckContent(given, false, { _, _ -> answer?.let { CheckResult(it, Sample.BANK, emptyList()) } }, {}, {}) {} }
            }
        }
    }
    @Test fun q_risky() = shoot("connect 1 Quick check", content = quick(Given.Words(Sample.BANK), Sample.bank.verdict))
    @Test fun q_fine() = shoot("connect 2 Quick check, fine", content = quick(Given.Words("See you at four, bring snacks"), Verdict.SAFE))
    @Test fun q_busy() = shoot("connect 3 Quick check, busy", content = quick(Given.Words(Sample.BANK), null))
    @Test fun q_nothing() = shoot("connect 4 Nothing copied", content = quick(Given.Nothing(), null))
    @Test @Config(qualifiers = "+night") fun d_q_risky() = shoot("dark connect 1 Quick check", content = quick(Given.Words(Sample.BANK), Sample.bank.verdict))
    @Test @Config(qualifiers = SMALL) fun h_q_risky() = shoot("huge connect 1 Quick check", fontScale = 2f, content = quick(Given.Words(Sample.BANK), Sample.bank.verdict))

    /** A sheet about a website, over whatever was there. */
    private fun web(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit): @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
            PracticeScreen("Mum", {})
            Box(Modifier.fillMaxSize().background(SafetyColor.Scrim))
            Column(Modifier.fillMaxWidth().background(SafetyColor.Page, SafetyShape.Sheet).padding(top = 25.dp)) { SheetBody(title, content) }
        }
    }
    private fun warning(danger: Danger, host: String, onPage: Boolean) = web(danger.title) { WarningContent(danger, host, Audience.OLDER, "Priya", onPage, {}, {}) {} }
    @Test fun site_link() = shoot("web 1 Fake website", content = warning(Danger.PRETENDS, "royalmail-redelivery.com", false))
    @Test fun site_page() = shoot("web 2 Fake virus warning", content = warning(Danger.SCARE, "clean-phone.example", true))
    @Test fun site_sure() = shoot("web 3 Open it anyway", content = web("Open it anyway?") { SureContent(false, {}) {} })
    @Test fun site_settings() = shoot("web 4 Websites and pop-ups") { WebScreen(links = true, pages = true, {}, {}) {} }
    @Test fun site_links() = shoot("web 5 Before links", content = web("Before you turn this on") { LinkConsentContent({}) {} })
    @Test fun site_pages() = shoot("web 6 Before pages", content = web("Before you turn this on") { PageConsentContent({}) {} })
    @Test @Config(qualifiers = "+night") fun d_site_page() = shoot("dark web 2 Fake virus warning", content = warning(Danger.SCARE, "clean-phone.example", true))
    @Test @Config(qualifiers = SMALL) fun h_site_link() = shoot("huge web 1 Fake website", fontScale = 2f, content = warning(Danger.PRETENDS, "royalmail-redelivery.com", false))

    @Test @Config(qualifiers = "w390dp-h1100dp-xhdpi") fun c_page() = shoot("connect 5 Around your phone") { ConnectScreen(island = false, {}, {}, {}) {} }
    @Test @Config(qualifiers = "w390dp-h1100dp-night-xhdpi") fun d_c_page() = shoot("dark connect 5 Around your phone") { ConnectScreen(island = false, {}, {}, {}) {} }
    @Test @Config(qualifiers = SMALL) fun h_c_page() = shoot("huge connect 5 Around your phone", fontScale = 2f) { ConnectScreen(island = false, {}, {}, {}) {} }

    /** A widget as a launcher draws it: with Android's own views, and round corners. */
    @Composable
    private fun Card(wide: Int, high: Int, views: (android.content.Context, SizeF) -> android.widget.RemoteViews) = AndroidView(
        { views(it, SizeF(wide.toFloat(), high.toFloat())).apply(it, android.widget.FrameLayout(it)).apply { clipToOutline = true } }, Modifier.size(wide.dp, high.dp),
    )

    private fun board(content: @Composable () -> Unit): @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().background(Color(0xFF7D8F9C)).padding(16.dp), Arrangement.spacedBy(12.dp)) { content() }
    }
    private val wide = board {
        Card(358, 150) { c, s -> HomeWidget.views(c, s, Protection.On, 286) }
        Card(358, 150) { c, s -> ButtonsWidget.views(c, s) }
        Card(358, 150) { c, s -> WeekWidget.views(c, s, Sample.week) }
        Card(358, 150) { c, s -> TipWidget.views(c, s, Tip.Parcel) }
    }
    private val small = board {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(173, 173) { c, s -> HomeWidget.views(c, s, Protection.On, 286) }
            Card(173, 173) { c, s -> ButtonsWidget.views(c, s) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(173, 173) { c, s -> WeekWidget.views(c, s, Sample.week) }
            Card(173, 173) { c, s -> TipWidget.views(c, s, Tip.Code) }
        }
        Card(358, 150) { c, s -> HomeWidget.views(c, s, Protection.Off, 0) }
        Card(358, 150) { c, s -> HomeWidget.views(c, s, Protection.Unfinished, 0) }
    }
    private val tall = board {
        Card(358, 260) { c, s -> HomeWidget.views(c, s, Protection.On, 286) }
        Card(358, 260) { c, s -> WeekWidget.views(c, s, Sample.week) }
        Card(358, 260) { c, s -> TipWidget.views(c, s, Tip.NewNumber) }
    }
    private val rest = board {
        Card(358, 120) { c, s -> WeekWidget.views(c, s, Sample.week.map { it.copy(checked = 0) }) }
        Card(358, 240) { c, s -> ButtonsWidget.views(c, s) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(173, 120) { c, s -> TipWidget.views(c, s, Tip.SafeAccount) }
            Card(173, 120) { c, s -> HomeWidget.views(c, s, Protection.Partly, 9) }
        }
        Card(280, 120) { c, s -> TipWidget.views(c, s, Tip.SafeAccount) }
    }
    @Test fun w_wide() = shoot("connect 6 Widgets", content = wide)
    @Test @Config(qualifiers = "+night") fun d_w_wide() = shoot("dark connect 6 Widgets", content = wide)
    @Test fun w_small() = shoot("connect 7 Widgets, small", content = small)
    @Test @Config(qualifiers = "+night") fun d_w_small() = shoot("dark connect 7 Widgets, small", content = small)
    @Test fun w_tall() = shoot("connect 8 Widgets, tall", content = tall)
    @Test @Config(qualifiers = "+night") fun d_w_tall() = shoot("dark connect 8 Widgets, tall", content = tall)
    @Test fun w_rest() = shoot("connect 9 Widgets, other sizes", content = rest)
    @Test @Config(sdk = [30], fontScale = 1.5f) fun h_w_wide() = shoot("large connect 6 Widgets, Android 11", content = wide)
    @Test @Config(qualifiers = "w390dp-h1500dp-xhdpi") fun w_page() = shoot("connect 10 Widgets page") { WidgetsScreen({}) {} }
    @Test @Config(qualifiers = "w390dp-h1500dp-night-xhdpi") fun d_w_page() = shoot("dark connect 10 Widgets page") { WidgetsScreen({}) {} }

    private fun marks() = app.safetykeyboard.detect.SafetyPipeline.get(rule.activity).highlights(Sample.BANK)

    // Alerts for every age, and what a guardian sees.
    @Test @Config(qualifiers = TALL) fun a_older() = shoot("alert Over 65", larger = true) { AlertDetailScreen(Sample.bank, marks(), AlertActions(read = {}), Audience.OLDER, "Mum") }
    @Test @Config(qualifiers = TALL) fun a_any() = shoot("alert Any age") { AlertDetailScreen(Sample.bank, marks(), AlertActions()) }
    @Test @Config(qualifiers = TALL) fun a_young() = shoot("alert Under 19") {
        AlertDetailScreen(Sample.chat.copy(text = "Send me £50 or everyone sees your photos", verdict = Verdict(Label.HARASSMENT, .95, listOf(Policy.BLACKMAIL), Action.BLOCK_AND_PAUSE, Source.MODEL)), emptyList(), AlertActions(), Audience.YOUNG)
    }
    @Test @Config(qualifiers = TALL) fun a_family() = shoot("alert Family") { FamilyAlertScreen(Notice(RiskKind.SCAM, "Grandad Joe · 14:32"), "10 min ago, at 14:32", Sample.people[1], FamilyAlertActions()) }
    @Test @Config(qualifiers = "w390dp-h1300dp-night-xhdpi") fun d_a_family() = shoot("dark alert Family") { FamilyAlertScreen(Notice(RiskKind.DISTRESS, "Sam · 21:15"), "Yesterday, at 21:15", null, FamilyAlertActions()) }
    @Test @Config(qualifiers = SMALL) fun h_a_family() = shoot("huge alert Family", fontScale = 2f) { FamilyAlertScreen(Notice(RiskKind.SCAM, "Grandad Joe · 14:32"), "10 min ago, at 14:32", Sample.people[1], FamilyAlertActions()) }
    @Test fun e_working() = shoot("extra AI checker, working") { ModelScreen(ModelState.Ready, 986_054_688, Connection.WIFI, false, ModelActions(), trial = Trial.Works(4)) }
    @Test fun e_noRoom() = shoot("error AI checker, no memory") { ModelScreen(ModelState.Ready, 986_054_688, Connection.WIFI, false, ModelActions(), trial = Trial.NoRoom) }
}
