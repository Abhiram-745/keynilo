package app.safetykeyboard

import app.safetykeyboard.ui.screens.AccountScreen
import app.safetykeyboard.ui.screens.SimpleHomeScreen
import app.safetykeyboard.ui.screens.InviteScreen
import app.safetykeyboard.ui.screens.InviteActions
import app.safetykeyboard.ui.screens.WhoScreen
import app.safetykeyboard.ui.screens.WelcomeActions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.safetykeyboard.connect.Given
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Audience
import app.safetykeyboard.detect.Focus
import app.safetykeyboard.family.SharedSettings
import app.safetykeyboard.ui.screens.AgeScreen
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Danger
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.family.User
import app.safetykeyboard.insights.Insights
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.KeyboardSurface
import app.safetykeyboard.keyboard.Suggestion
import app.safetykeyboard.island.PhoneIsland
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
    private val home = HomeData("Bartholomew", Protection.Unfinished, Sample.week, Sample.alerts, true, Sample.NOW, ModelState.Failed(Failure.NETWORK, 5), familyWaiting = true, mayStop = true)
    val choices = Settings.Snapshot(true, "Sam", true, true, Carefulness.CAREFUL, true, setOf("a"), 0, false, true, true, true, true)
    val setup = SetupStatus(true, false, false)

    val all: Map<String, @Composable () -> Unit> = mapOf(
        "welcome" to { WelcomeScreen(WelcomeActions(), trouble = Trouble.OFFLINE) },
        "welcome, signed in" to { WelcomeScreen(WelcomeActions(), signedIn = true) },
        "welcome, no accounts" to { WelcomeScreen(WelcomeActions(), accounts = false) },
        "how" to { HowScreen({}, {}, 1) },
        "promise" to { PromiseScreen({}, {}) },
        "who" to { WhoScreen({}) {} },
        "simple home" to { MainTabs(Tab.Home, {}) { SimpleHomeScreen(home.copy(people = Sample.people, family = Shahs.seenBy(Shahs.sam), familyWaiting = false), HomeActions()) } },
        "simple home, nobody yet" to { MainTabs(Tab.Home, {}) { SimpleHomeScreen(home.copy(people = emptyList(), family = Shahs.seenBy(Shahs.sam)), HomeActions()) } },
        "home, guardian" to { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(family = Shahs.seenBy(Shahs.priya), familyAlerts = Shahs.alerts), HomeActions()) } },
        "account" to { AccountScreen(User("1", "bartholomew.fotheringay@example.com"), null, {}, {}, {}) {} },
        "account, out of reach" to { AccountScreen(null, Trouble.OFFLINE, {}, {}, {}) {} },
        "all set, with somebody" to { AllSetScreen("Sam", {}, {}, {}, trusted = "Grandmother") },
        "turn on" to { TurnOnScreen(setup, {}, {}, {}, {}) },
        "all set, no name" to { AllSetScreen("", {}, {}, {}) },
        "home, with people" to { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(people = Sample.people, protection = Protection.On), HomeActions()) } },
        "all set" to { AllSetScreen("Sam", {}, {}, {}) },
        "home" to { MainTabs(Tab.Home, {}) { HomeScreen(home, HomeActions()) } },
        "people" to { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, null, {}) {} } },
        "help" to { MainTabs(Tab.Help, {}) { HelpScreen {} } },
        "settings" to { SettingsScreen(choices, setup, SettingsActions(), {}, account = "Sign in with Google or your email") },
        "settings, simple" to { SettingsScreen(choices.copy(simpleHome = true), setup, SettingsActions(), {}, account = "Sign in with Google or your email") },
        "family, one person whose settings may change" to { MemberScreen(Shahs.joe.copy(settings = SharedSettings(simpleHome = true, money = true)), emptyList(), null, Sample.NOW, MemberActions(), Trouble.NOT_ALLOWED) },
        "age" to { AgeScreen(choices.copy(audience = Audience.OLDER, closer = setOf(Focus.MONEY)), SettingsActions(), {}) },
        "help, older" to { MainTabs(Tab.Help, {}) { HelpScreen(whose = Audience.OLDER) {} } },
        "alert, read out" to { AlertDetailScreen(Sample.bank, emptyList(), AlertActions(read = {}), Audience.OLDER, "Mum") },
        "family, one person" to { MemberScreen(Shahs.joe, Shahs.alerts.takeLast(1), Sample.people[1], Sample.NOW, MemberActions()) },
        "family, one person who shares nothing" to { MemberScreen(Shahs.joe, emptyList(), null, Sample.NOW, MemberActions()) },
        "alert" to { AlertDetailScreen(Sample.bank, emptyList(), AlertActions()) },
        "alert, done" to { AlertDetailScreen(Sample.chat.copy(state = AlertState.BLOCKED), emptyList(), AlertActions()) },
        "alerts" to { AlertListScreen(Sample.alerts, Sample.NOW, {}, Sample.week) {} },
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
        "sheet, new person" to { Sheet { EditPersonContent(null, {}) {} } },
        "sheet, ask" to { Sheet { AskSheetContent(Sample.people) {} } },
        "sheet, block" to { Sheet { BlockSheetContent(Sample.bank, {}, {}) } },
        "sheet, consent" to { Sheet { ConsentContent(Disclosure.notifications, {}, {}) } },
        "sheet, apps" to { Sheet { AppsContent(ChatApps.known, setOf("com.whatsapp"), "Save") {} } },
        // Short on purpose: the sheet shows three lines of a message, which the person has just seen in full.
        "sheet, quick check" to { Sheet { QuickCheckContent(Given.Words("Send the code"), true, { _, _ -> CheckResult(Sample.bank.verdict, Sample.BANK, emptyList()) }, {}, {}) {} } },
        "sheet, quick check, busy" to { Sheet { QuickCheckContent(Given.Words("Send the code"), true, { _, _ -> null }, {}, {}) {} } },
        "sheet, quick check, picture" to { Sheet { QuickCheckContent(Given.Picture(android.net.Uri.EMPTY), true, { _, _ -> CheckResult(app.safetykeyboard.detect.Verdict.SAFE, "", emptyList(), qrPayload = "https://example.org/menu", fromScreenshot = true) }, {}, {}) {} } },
        "sheet, quick check, nothing" to { Sheet { QuickCheckContent(Given.Nothing(secret = true), true, { _, _ -> null }, {}, {}) {} } },
        "keyboard" to { Board {} },
        "keyboard, signs" to { Board { toggleSymbols() } },
        "keyboard, numbers" to { Board { start(numbers = true, enter = "search", extra = "+") } },
        "around your phone" to { ConnectScreen(island = false, {}, {}, {}) {} },
        "island" to { IslandScreen(choices.copy(island = true), allowed = true, listening = true, IslandPageActions()) },
        "island, of the phone" to { IslandScreen(choices.copy(island = true), allowed = true, listening = true, IslandPageActions(), own = PhoneIsland.State.Open) },
        "island, of the phone, not allowed yet" to { IslandScreen(choices.copy(island = true), allowed = false, listening = true, IslandPageActions(), own = PhoneIsland.State.Closed) },
        "websites" to { WebScreen(links = true, pages = false, {}, {}) {} },
        "home, websites" to { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(model = ModelState.Ready, familyWaiting = false, mayStop = false, offerWeb = true), HomeActions()) } },
        "sheet, bad link" to { Sheet { WarningContent(Danger.PRETENDS, "royalmail.redelivery-desk.com", Audience.YOUNG, "Bartholomew", false, {}, {}) {} } },
        "sheet, bad page" to { Sheet { WarningContent(Danger.SCARE, "clean-phone.example", Audience.OLDER, null, true, {}, {}) {} } },
        "sheet, open anyway" to { Sheet { SureContent(false, {}) {} } },
        "sheet, links" to { Sheet { LinkConsentContent({}) {} } },
        "sheet, pages" to { Sheet { PageConsentContent({}) {} } },
        "island, not allowed yet" to { IslandScreen(choices.copy(island = true), allowed = false, listening = true, IslandPageActions()) },
        "keep it running" to { KeepScreen(KeepStatus(true, xiaomi = true, autostart = false, saver = false), {}) {} },
        "setup, keep it running" to { KeepSetupScreen(KeepStatus(false, xiaomi = true, autostart = false, saver = false), {}, {}) {} },
        "setup, keep it running, done" to { KeepSetupScreen(KeepStatus(true), {}, {}) {} },
        "keep it running, done" to { KeepScreen(KeepStatus(true), {}) {} },
        "privacy" to { AboutPrivacyScreen(true, true, {}, onPolicy = {}) {} },
        "home, offline" to { MainTabs(Tab.Home, {}) { HomeScreen(home.copy(model = ModelState.Waiting(5_000_000, wifiOnly = true), offline = true), HomeActions()) } },
        "keyboard, words" to { Board { suggestions = listOf(Suggestion("tomoro", Suggestion.Kind.Typed), Suggestion("tomorrow", Suggestion.Kind.Fix), Suggestion("hi")) } },
        "check, short of memory" to { CheckScreen("See you at four", {}, {}) { text, _ -> CheckResult(app.safetykeyboard.detect.Verdict.SAFE, text, emptyList(), shortOfMemory = true) } },
        "settings, may stop" to { SettingsScreen(choices, setup, SettingsActions(), {}, mayStop = true, account = "Sign in with Google or your email") },
        "checking" to { CheckingScreen(choices, setup, 3, ModelState.Ready, SettingsActions(), {}, vision = ModelState.NotDownloaded) },
        "checking, offline" to { CheckingScreen(choices, setup, 3, ModelState.NotDownloaded, SettingsActions(), {}, offline = true) },
        "typing" to { TypingScreen(choices, 12, SettingsActions(), {}) },
        "look" to { LookScreen(choices, SettingsActions(), {}) },
        "turn on, done" to { TurnOnScreen(SetupStatus(true, true, true), {}, {}, {}, {}) },
        "check, rules only" to { CheckScreen(Sample.BANK, {}, {}, rulesOnly = true) { t, _ -> CheckResult(Sample.bank.verdict, t, emptyList()) } },
        "check" to { CheckScreen("", {}, {}) { t, _ -> CheckResult(Sample.bank.verdict, t, emptyList()) } },
        "people, in a family" to { MainTabs(Tab.People, {}) { PeopleScreen(Sample.people, {}, Shahs.seenBy(Shahs.priya), {}) {} } },
        "family" to { Intro(null) },
        "family, signed in" to { Intro(User("1", "bartholomew.fotheringay@example.com")) },
        "family, sign in" to { SignInScreen(false, Trouble.EMAIL, {}, {}) {} },
        "family, code" to { CodeScreen("bartholomew.fotheringay@example.com", false, Trouble.CODE, {}, {}) {} },
        "family, create" to { CreateFamilyScreen("Sam", false, Trouble.OFFLINE, {}) { _, _ -> } },
        "family, join" to { JoinScreen("", "K7M4XQ2P", false, Trouble.INVITE, {}) { _, _ -> } },
        "family, may guardians be told" to { Consent(Role.MEMBER, joining = true) },
        "family, turn on" to { Consent(Role.MEMBER, joining = false) },
        "family, a new guardian" to { Consent(Role.GUARDIAN, joining = true) },
        "family, guardian" to { Family(Shahs.priya) },
        "family, first guardian" to { FamilyScreen(Shahs.seenBy(Shahs.priya, Shahs.priya), emptyList(), null, Sample.NOW, instant = true, mayNotify = true, null, FamilyActions()) },
        "family, member" to { Family(Shahs.sam) },
        "family, insights" to { InsightsScreen(Insights.of(Shahs.seenBy(Shahs.priya), Shahs.month, Sample.NOW), null, Writer.Notes, {}, onModel = {}) },
        "family, insights of nothing" to { InsightsScreen(Insights.of(Shahs.seenBy(Shahs.priya), emptyList(), Sample.NOW), null, Writer.Busy, {}) },
        "family, instant" to { InstantScreen(installed = false, connected = false, "https://ntfy.example.org", {}, {}) {} },
        "family, connected" to { InstantScreen(installed = true, connected = true, DEFAULT_NTFY, {}, {}) {} },
        "family, out of reach" to { FamilyWaitScreen(Trouble.OFFLINE, {}) {} },
        "family, invite" to { InviteScreen(Role.MEMBER, null, emptyList(), Trouble.MANY_CODES, InviteActions()) },
        "family, invitation" to { InviteScreen(Role.GUARDIAN, Shahs.invite, emptyList(), null, InviteActions()) },
        "family, joined" to { InviteScreen(Role.MEMBER, null, listOf("Grandad Joe"), null, InviteActions()) },
        "family, join by code" to { JoinScreen("", "", false, null, {}, onLater = {}) { _, _ -> } },
        "sheet, remove" to { Sheet { SureContent(removal(Shahs.joe), "Remove them", "Keep them", false, Trouble.OTHER, {}, {}) } },
    )

    @Composable private fun Intro(user: User?) = FamilyIntroScreen(user, {}, {}, {}, {})
    @Composable private fun Consent(role: Role, joining: Boolean) = FamilyConsentScreen("The Shahs", listOf("Priya", "Dev"), "Sam", role, joining, false, null, {}) {}
    @Composable private fun Family(me: Member) = FamilyScreen(Shahs.seenBy(me), Shahs.alerts, "sam@example.com", Sample.NOW, instant = false, mayNotify = false, Trouble.OFFLINE, FamilyActions(), invites = listOf(Shahs.invite))

    @Composable private fun Model(state: ModelState, connection: Connection) = ModelScreen(state, 807_690_944, connection, false, ModelActions())
    @Composable private fun Sheet(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.background(SafetyColor.Page).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), content = content)
    @Composable private fun Board(setUp: KeyboardState.() -> Unit) = KeyboardSurface(KeyboardState().apply { start(false, "search") }.apply(setUp), NoKeys)
}
