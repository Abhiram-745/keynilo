package app.safetykeyboard.ui

import app.safetykeyboard.ui.screens.WhoScreen
import app.safetykeyboard.ui.screens.WelcomeActions
import app.safetykeyboard.ui.screens.SimpleHomeScreen
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyWork
import app.safetykeyboard.advice.Voice
import app.safetykeyboard.data.Who
import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.TrustedContact
import app.safetykeyboard.advice.open
import app.safetykeyboard.connect.CheckTile
import app.safetykeyboard.connect.SafetyWidget
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Audience
import app.safetykeyboard.data.Person
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.FreshSites
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Trial
import app.safetykeyboard.family.Notice
import app.safetykeyboard.graph
import app.safetykeyboard.island.PhoneIsland
import app.safetykeyboard.keep.Keep
import app.safetykeyboard.keep.Phone
import app.safetykeyboard.listen.ChatApps
import app.safetykeyboard.listen.Warnings
import app.safetykeyboard.model.Connection
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.ConfirmationHost
import app.safetykeyboard.ui.components.Confirmations
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.GlassTabBar
import app.safetykeyboard.ui.components.LocalConfirmations
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.SafetyField
import app.safetykeyboard.ui.components.SheetHost
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.components.aboveSystemGestures
import app.safetykeyboard.ui.components.backdropSource
import app.safetykeyboard.ui.components.rememberBackdrop
import app.safetykeyboard.ui.screens.AboutPrivacyScreen
import app.safetykeyboard.ui.screens.AlertActions
import app.safetykeyboard.ui.screens.AlertDetailScreen
import app.safetykeyboard.ui.screens.AlertListScreen
import app.safetykeyboard.ui.screens.AllSetScreen
import app.safetykeyboard.ui.screens.AppsContent
import app.safetykeyboard.ui.screens.AskSheetContent
import app.safetykeyboard.ui.screens.BlockSheetContent
import app.safetykeyboard.ui.screens.CheckResult
import app.safetykeyboard.ui.screens.CheckScreen
import app.safetykeyboard.ui.screens.ComeBack
import app.safetykeyboard.ui.screens.ConnectScreen
import app.safetykeyboard.ui.screens.ConsentContent
import app.safetykeyboard.ui.screens.Disclosure
import app.safetykeyboard.ui.screens.EditPersonContent
import app.safetykeyboard.ui.screens.HelpScreen
import app.safetykeyboard.ui.screens.HomeActions
import app.safetykeyboard.ui.screens.HomeData
import app.safetykeyboard.ui.screens.HomeScreen
import app.safetykeyboard.ui.screens.HowScreen
import app.safetykeyboard.ui.screens.IslandPageActions
import app.safetykeyboard.ui.screens.IslandScreen
import app.safetykeyboard.ui.screens.KeepScreen
import app.safetykeyboard.ui.screens.Keeping
import app.safetykeyboard.ui.screens.LicenceScreen
import app.safetykeyboard.ui.screens.LicencesScreen
import app.safetykeyboard.ui.screens.ModelActions
import app.safetykeyboard.ui.screens.ModelScreen
import app.safetykeyboard.ui.screens.NothingYet
import app.safetykeyboard.ui.screens.PeopleScreen
import app.safetykeyboard.ui.screens.PersonSheetContent
import app.safetykeyboard.ui.screens.PracticeScreen
import app.safetykeyboard.ui.screens.PromiseScreen
import app.safetykeyboard.ui.screens.Protection
import app.safetykeyboard.ui.screens.SettingsActions
import app.safetykeyboard.ui.screens.CheckingScreen
import app.safetykeyboard.ui.screens.KeepSetupScreen
import app.safetykeyboard.ui.screens.KeepStatus
import app.safetykeyboard.ui.screens.AgeScreen
import app.safetykeyboard.ui.screens.LookScreen
import app.safetykeyboard.ui.screens.SettingsScreen
import app.safetykeyboard.ui.screens.TypingScreen
import app.safetykeyboard.ui.screens.SetupIntents
import app.safetykeyboard.ui.screens.SetupStatus
import app.safetykeyboard.ui.screens.TurnOnScreen
import app.safetykeyboard.ui.screens.WelcomeScreen
import app.safetykeyboard.ui.screens.askToDrawOverApps
import app.safetykeyboard.ui.screens.rememberIslandAllowed
import app.safetykeyboard.ui.screens.rememberKeepStatus
import app.safetykeyboard.ui.screens.rememberSetupStatus
import app.safetykeyboard.ui.screens.WidgetsScreen
import app.safetykeyboard.ui.screens.WebScreen
import app.safetykeyboard.ui.screens.LinkConsentContent
import app.safetykeyboard.ui.screens.PageConsentContent
import app.safetykeyboard.ui.screens.openOnTop
import app.safetykeyboard.web.LinkGuard
import app.safetykeyboard.web.PageGuard
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyTransitions
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.delay

/** What another part of the app, or another app, asked us to open. */
sealed interface Request {
    /** With [ask], somebody wants to tell a person they trust about it. */
    data class OpenAlert(val id: String, val ask: Boolean = false) : Request
    data class OpenTab(val tab: Tab) : Request
    data object OpenSettings : Request
    data class CheckText(val text: String) : Request
    data class CheckImage(val uri: android.net.Uri) : Request
    /** About one alert, or the page about the family. */
    data class OpenFamily(val alert: Notice? = null) : Request

    /** The page of a download: the screenshot [reader], or the smarter checker. */
    data class OpenDownload(val reader: Boolean) : Request

    /** From an invitation. */
    data class JoinFamily(val code: String) : Request
    data object OpenCheck : Request
    data object AskSomeone : Request
    data object OpenConnections : Request
}

/** Everything that can come up in the bottom sheet. */
private sealed interface Sheet {
    val title: String

    /** [then] runs once the person has agreed and picked at least one app. */
    class Consent(val notifications: Boolean, val then: () -> Unit) : Sheet {
        override val title = "Before you turn this on"
    }
    object LinkConsent : Sheet {
        override val title = "Before you turn this on"
    }
    object PageConsent : Sheet {
        override val title = "Before you turn this on"
    }
    class Apps(val button: String, val then: () -> Unit) : Sheet {
        override val title = "Which apps?"
    }
    class Restricted(val open: () -> Unit) : Sheet {
        override val title = "Is the switch grey?"
    }
    class OnePerson(val person: Person) : Sheet {
        override val title = person.name
    }
    /** [then] is what the new person was needed for. */
    class EditPerson(val person: Person?, val likely: String? = null, val name: String = "", val then: (Person) -> Unit = {}) : Sheet {
        override val title = if (person == null) "Add a person" else "Change ${person.name}"
    }
    object Ask : Sheet {
        override val title = "Who would you like to ask?"
    }
    class Block(val alert: Alert) : Sheet {
        override val title = "Block them in ${ChatApps.nameOf(alert.app)}"
    }
    object FamilyMode : Sheet {
        override val title = "Finish your family"
    }
    object Name : Sheet {
        override val title = "What should we call you?"
    }
    object ClearWords : Sheet {
        override val title = "Clear learned words?"
    }
    object ClearHistory : Sheet {
        override val title = "Delete alert history?"
    }
}

/** A build without a family server has no family pages either. */
private val familiesOffered = BuildConfig.SUPABASE_URL.isNotBlank()

private object Routes {
    const val WELCOME = "welcome"
    const val WHO = "who"
    const val SETTINGS = "settings"
    const val HOW = "how"
    const val PROMISE = "promise"
    const val TURN_ON = "turn_on"
    const val MODEL = "model"
    const val VISION = "vision"
    const val ALL_SET = "all_set"
    const val MAIN = "main"
    const val ALERTS = "alerts"
    const val ALERT = "alert"
    const val PRIVACY = "privacy"
    const val CHECKING = "checking"
    const val TYPING = "typing"
    const val LOOK = "look"
    const val AGE = "age"
    const val LICENCES = "licences"
    const val PRACTICE = "practice"
    const val CHECK = "check"
    const val ISLAND = "island"
    const val CONNECT = "connect"
    const val WIDGETS = "widgets"
    const val WEB = "web"
    const val KEEP = "keep"
    const val SETUP_KEEP = "setup_keep"
    private val setup = setOf(WELCOME, WHO, HOW, PROMISE, FamilyRoutes.CREATE, FamilyRoutes.JOIN, FamilyRoutes.INVITE, TURN_ON, SETUP_KEEP, ALL_SET)

    fun isSetup(entry: NavBackStackEntry) = entry.destination.route in setup
}

@Composable
fun AppRoot(request: Request?, onHandled: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current as? ComponentActivity
    val graph = context.graph
    val settings = graph.settings
    val choices by settings.snapshot.collectAsStateWithLifecycle()
    val learned by graph.words.items.collectAsStateWithLifecycle()
    val people by graph.people.items.collectAsStateWithLifecycle()
    val alerts by graph.alerts.items.collectAsStateWithLifecycle()
    val week by graph.stats.week.collectAsStateWithLifecycle()
    val families by graph.family.items.collectAsStateWithLifecycle()
    val family = families.firstOrNull()
    val model by graph.model.status.collectAsStateWithLifecycle()
    val vision by graph.vision.status.collectAsStateWithLifecycle()
    val connection by graph.model.connection.collectAsStateWithLifecycle(remember { graph.model.connectionNow() })
    val offline = connection == Connection.OFFLINE
    val setup = rememberSetupStatus()
    val keep = rememberKeepStatus(settings)
    val listening = choices.checkIncoming && setup.notifications
    LaunchedEffect(listening) { Keep.follow(context) }
    LaunchedEffect(listening, choices.checkLinks && setup.links, choices.checkPages && setup.pages) { FreshSites.follow(context) }
    val nav = rememberNavController()
    val confirmations = remember { Confirmations() }
    val still = LocalReducedMotion.current
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var shared by rememberSaveable { mutableStateOf("") }
    var sharedImage by remember { mutableStateOf<android.net.Uri?>(null) }
    var settingUp by rememberSaveable { mutableStateOf(!settings.onboarded) }
    var triedIsland by rememberSaveable { mutableStateOf(false) }
    var triedPages by rememberSaveable { mutableStateOf(false) }
    var triedNotifications by rememberSaveable { mutableStateOf(false) }
    val now = rememberNow()
    val familyWaiting = familiesOffered && choices.familyWanted && family == null
    LaunchedEffect(family != null) { if (family != null) settings.familyWanted = false }

    fun go(route: String) = nav.navigate(route) { launchSingleTop = true }
    fun back() {
        // A double tap must not go back twice and leave an empty screen.
        if (nav.previousBackStackEntry != null) nav.popBackStack() else nav.navigate(if (settings.onboarded) Routes.MAIN else Routes.WELCOME) { popUpTo(0) }
    }
    fun home() {
        settings.onboarded = true
        nav.navigate(Routes.MAIN) { popUpTo(0) }
    }
    /** On to the next step of setting up that is not done yet. The family comes before all of it, right after [Routes.WHO]. */
    fun setUpAfter(done: String) {
        val open = listOf(
            Routes.WHO to true,
            Routes.TURN_ON to true,
            Routes.SETUP_KEEP to (KeepStatus.read(context, settings).next != null),
            Routes.MODEL to (model !is ModelState.Unsupported && model !is ModelState.Ready),
        )
        go(open.dropWhile { it.first != done }.drop(1).firstOrNull { it.second }?.first ?: Routes.ALL_SET)
    }
    fun setUp() {
        settingUp = true
        go(Routes.TURN_ON)
    }
    fun show(target: Tab) {
        tab = target
        if (nav.currentDestination?.route != Routes.MAIN && !nav.popBackStack(Routes.MAIN, false)) home()
    }
    fun open(intent: android.content.Intent) {
        if (!context.open(intent)) confirmations.show("There’s no app for that on this device")
    }
    fun ask(person: Person) {
        sheet = null
        open(TrustedContact.request(person.number))
    }
    fun checkMessage() {
        shared = ""
        sharedImage = null
        go(Routes.CHECK)
    }
    fun askSomeone(people: List<Person> = graph.people.items.value) = when (people.size) {
        0 -> {
            show(Tab.People)
            sheet = Sheet.EditPerson(null)
        }
        1 -> ask(people.first())
        else -> sheet = Sheet.Ask
    }

    /** The same from the page about an alert, which stays open: whoever has to add somebody first would not find the way back. */
    fun askHere() = if (graph.people.items.value.isEmpty()) sheet = Sheet.EditPerson(null, then = ::ask) else askSomeone()

    // Consent comes first, then the choice of apps, and only then Android's own switch.
    fun turnOnKeyboard(then: () -> Unit) {
        if (settings.checkOutgoing && (settings.checkAllMessages || settings.watchedApps.isNotEmpty())) then() else sheet = Sheet.Consent(notifications = false, then)
    }
    fun turnOnNotifications(then: () -> Unit) {
        if (settings.checkIncoming && (settings.checkAllMessages || settings.watchedApps.isNotEmpty())) then() else sheet = Sheet.Consent(notifications = true, then)
    }
    // Android 15 and later grey this switch out as well for apps that did not come from a store.
    fun allowIsland() {
        if (triedIsland && Build.VERSION.SDK_INT >= 35 && !SetupIntents.fromStore(context)) {
            sheet = Sheet.Restricted { context.askToDrawOverApps() }
        } else {
            triedIsland = true
            activity?.let { ComeBack.once(it) { android.provider.Settings.canDrawOverlays(it) } }
            if (!(activity ?: context).askToDrawOverApps()) confirmations.show("This phone has no switch for that")
        }
    }
    fun openOurNotifications() {
        context.open(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    fun keepStep(step: Keeping) {
        val opened = when (step) {
            Keeping.Unlimited -> Phone.askForUnlimited(context)
            Keeping.Autostart -> Phone.openAutostart(context).also { if (it) settings.sawAutostart = true }
            Keeping.Saver -> Phone.openBatterySaver(context).also { if (it) settings.sawBatterySaver = true }
        }
        if (!opened) confirmations.show("This phone has no switch for that")
    }
    fun openNotificationAccess() {
        activity?.let { ComeBack.once(it, step = 2) }
        SetupIntents.notificationAccess(activity ?: context)
    }
    // Android's page for this has several names on it, so our sheet says which one to tap.
    fun allowPages() {
        if (triedPages && Build.VERSION.SDK_INT >= 33 && !SetupIntents.fromStore(context)) {
            sheet = Sheet.Restricted { (activity ?: context).openOnTop(PageGuard.switch) }
        } else {
            triedPages = true
            activity?.let { ComeBack.once(it) { PageGuard.allowed(it) } }
            if (!(activity ?: context).openOnTop(PageGuard.switch)) confirmations.show("This phone has no switch for that")
        }
    }
    val askForLinks = rememberLauncherForActivityResult(StartActivityForResult()) {
        if (LinkGuard.chosen(context)) confirmations.show("Links are checked now") else {
            // Android stops asking after two times "no", and then this is the only way.
            confirmations.show("Not switched on", "Settings") {
                LinkGuard.ask(context)
                settings.checkLinks = true
                open(LinkGuard.defaultApps)
            }
        }
    }
    LifecycleResumeEffect(Unit) {
        LinkGuard.tidy(context)
        onPauseOrDispose {}
    }
    fun checkLinks(on: Boolean) = when {
        !on -> {
            settings.checkLinks = false
            confirmations.show("Links open unchecked", "Change browser") { open(LinkGuard.defaultApps) }
        }
        setup.links -> settings.checkLinks = true
        else -> sheet = Sheet.LinkConsent
    }
    fun checkPages(on: Boolean) = when {
        !on -> settings.checkPages = false
        settings.checkPages -> allowPages()   // they agreed, and Android's switch is all that is left
        else -> sheet = Sheet.PageConsent
    }
    fun step(index: Int) = when (index) {
        0 -> turnOnKeyboard {
            activity?.let { ComeBack.once(it, step = 0) }
            SetupIntents.keyboardList(activity ?: context)
        }
        1 -> SetupIntents.keyboardPicker(context)
        else -> turnOnNotifications {
            // Android greys the switch out for apps that were not installed from a store. Say so if the first try did not work.
            if (triedNotifications && Build.VERSION.SDK_INT >= 33 && !SetupIntents.fromStore(context)) {
                sheet = Sheet.Restricted(::openNotificationAccess)
            } else {
                triedNotifications = true
                openNotificationAccess()
            }
        }
    }

    // Our own heads-up needs a permission from Android 13 on. Ask when there is something to be told about.
    val askToNotify = rememberLauncherForActivityResult(RequestPermission()) {}
    LaunchedEffect(setup.notifications, choices.checkIncoming) {
        if (Build.VERSION.SDK_INT >= 33 && setup.notifications && choices.checkIncoming) askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // The last chance to ask. Android shows nothing if they said no twice, and then we go on as well.
    val askToNotifyAndGoOn = rememberLauncherForActivityResult(RequestPermission()) { setUpAfter(Routes.TURN_ON) }

    val familyFlow = rememberFamilyFlow({ graph.families }, { graph.guardianFeed })
    fun familyStep(route: String) {
        familyFlow.value.trouble = null
        go(familyFlow.value.step(route))
    }

    /** They look out for others, or are looked out for. The second gets the simple home. */
    fun joined(role: Role) {
        settings.who = if (role == Role.GUARDIAN) Who.HELPER else Who.HELPED
        settings.simpleHome = role == Role.MEMBER
    }

    /** From the welcome page, with an account or without one. An invitation that was opened answers the question who it is for. */
    fun begin(found: Family? = null) {
        val flow = familyFlow.value
        flow.families.account.user.value?.name?.let { if (settings.name.isBlank()) settings.name = it.take(20) }
        when {
            found != null -> {
                settings.setupBegun = true
                flow.opened = false
                joined(if (found.guarding) Role.GUARDIAN else Role.MEMBER)
                confirmations.show("Welcome back to ${found.name}")
                setUpAfter(Routes.WHO)
            }
            flow.opened && flow.families.account.user.value != null -> {
                settings.setupBegun = true
                flow.opened = false
                familyStep(FamilyRoutes.JOIN)
            }
            else -> go(Routes.WHO)
        }
    }
    fun pick(who: Who) {
        settings.who = who
        settings.simpleHome = who == Who.HELPED
        settings.familyWanted = who != Who.SOLO && family == null
        settings.setupBegun = true
        when {
            who == Who.SOLO -> go(Routes.HOW)
            family != null -> setUpAfter(Routes.WHO)
            else -> familyStep(if (who == Who.HELPER) FamilyRoutes.CREATE else FamilyRoutes.JOIN)
        }
    }
    LaunchedEffect(request) {
        when (request) {
            null -> return@LaunchedEffect
            is Request.OpenAlert -> {
                // One that is open already is another alert, and so is a question that was asked about that one.
                sheet = null
                nav.popBackStack("${Routes.ALERT}/{id}", inclusive = true)
                go("${Routes.ALERT}/${android.net.Uri.encode(request.id)}")
                if (request.ask) {
                    graph.people.loaded()
                    askHere()
                }
            }
            is Request.OpenDownload -> go(if (request.reader) Routes.VISION else Routes.MODEL)
            is Request.OpenSettings -> if (settings.onboarded) go(Routes.SETTINGS)
            is Request.OpenTab -> if (settings.onboarded) show(request.tab)
            is Request.OpenFamily -> if (familiesOffered) {
                sheet = null
                nav.popBackStack(FamilyRoutes.ALERT, inclusive = true)
                go(request.alert?.let { FamilyRoutes.alert(it) } ?: FamilyRoutes.HOME)
            }
            is Request.JoinFamily -> if (familiesOffered) {
                familyFlow.value.invited(request.code)
                val at = nav.currentDestination?.route.orEmpty()
                when {
                    settings.onboarded -> go(FamilyRoutes.HOME)
                    at.isEmpty() || at == Routes.WELCOME -> {
                        settings.familyWanted = true
                        confirmations.show("Sign in first. Your invitation is waiting")
                    }
                    else -> {
                        settings.familyWanted = true
                        familyFlow.value.opened = false
                        familyStep(FamilyRoutes.JOIN)
                    }
                }
            }
            is Request.OpenCheck -> {
                nav.popBackStack(Routes.CHECK, inclusive = true)
                checkMessage()
            }
            is Request.OpenConnections -> go(Routes.CONNECT)
            is Request.AskSomeone -> if (settings.onboarded) askSomeone(graph.people.loaded())
            is Request.CheckText -> {
                shared = request.text
                sharedImage = null
                nav.popBackStack(Routes.CHECK, inclusive = true)
                go(Routes.CHECK)
            }
            is Request.CheckImage -> {
                shared = ""
                sharedImage = request.uri
                nav.popBackStack(Routes.CHECK, inclusive = true)
                go(Routes.CHECK)
            }
        }
        onHandled()
    }

    fun chooseAge(whose: Audience) {
        val before = settings.largerText
        settings.choose(whose)
        if (settings.largerText && !before) confirmations.show("Larger text is on", "Undo") { settings.largerText = false }
    }
    // A guardian may have changed something, and hears about what is changed here. The rest of it is in the background.
    val guided = family?.mine?.settings != null && !family.guarding
    if (guided) LaunchedEffect(choices.largerText, choices.simpleHome, choices.closer, choices.carefulness) {
        delay(1_500)
        FamilyWork.lookNow(context)
    }
    val changes = SettingsActions(
        carefulness = { settings.carefulness = it },
        keyboardWarnings = { on ->
            if (!on) settings.checkOutgoing = false else turnOnKeyboard { if (!setup.keyboardChosen) go(Routes.TURN_ON) }
        },
        checkNotifications = { on ->
            if (!on) settings.checkIncoming = false else turnOnNotifications { if (!setup.notifications) step(2) }
        },
        apps = { sheet = Sheet.Apps("Save") {} },
        example = { go(Routes.PRACTICE) },
        setup = ::setUp, model = { go(Routes.MODEL) }, vision = { go(Routes.VISION) },
        appearance = { settings.appearance = it }, largerText = { settings.largerText = it }, audience = ::chooseAge, age = { go(Routes.AGE) }, closer = settings::lookCloser, readAloud = { settings.readAloud = it }, family = { go(FamilyRoutes.HOME) },
        privacy = { go(Routes.PRIVACY) }, clearHistory = { sheet = Sheet.ClearHistory },
        simpleHome = {
            settings.simpleHome = it
            tab = Tab.Home
        }, account = { familyStep(FamilyRoutes.ACCOUNT) },
        suggestWords = { settings.suggestWords = it }, fixTypos = { settings.fixTypos = it }, glideTyping = { settings.glideTyping = it }, learnWords = { settings.learnWords = it },
        clearWords = { sheet = Sheet.ClearWords }, island = { go(Routes.ISLAND) }, connect = { go(Routes.CONNECT) }, keep = { go(Routes.KEEP) }, web = { go(Routes.WEB) }, people = { show(Tab.People) }, checking = { go(Routes.CHECKING) }, typing = { go(Routes.TYPING) }, look = { go(Routes.LOOK) },
    )

    val entry by nav.currentBackStackEntryAsState()
    CompositionLocalProvider(LocalConfirmations provides confirmations) {
        Box(Modifier.fillMaxSize().background(SafetyColor.Page)) {
            Column {
                NavHost(
                    nav, startDestination = rememberSaveable { if (settings.onboarded) Routes.MAIN else if (settings.setupBegun) Routes.TURN_ON else Routes.WELCOME },
                    Modifier.weight(1f),
                    enterTransition = { if (still) EnterTransition.None else if (Routes.isSetup(initialState)) SafetyTransitions.setupIn else SafetyTransitions.detailIn },
                    exitTransition = { if (still) ExitTransition.None else if (Routes.isSetup(initialState)) SafetyTransitions.setupOut else SafetyTransitions.behindOut },
                    popEnterTransition = { if (still) EnterTransition.None else if (Routes.isSetup(initialState)) SafetyTransitions.setupIn else SafetyTransitions.behindIn },
                    popExitTransition = { if (still) ExitTransition.None else if (Routes.isSetup(initialState)) SafetyTransitions.setupOut else SafetyTransitions.detailOut },
                ) {
                    composable(Routes.WELCOME) {
                        if (!familiesOffered) WelcomeScreen(WelcomeActions(start = { go(Routes.PROMISE) }), accounts = false) else {
                            val flow = familyFlow.value
                            val user by flow.families.account.user.collectAsStateWithLifecycle()
                            WelcomeScreen(WelcomeActions(
                                google = { flow.start { if (flow.families.account.withGoogle()) begin(flow.found()) } },
                                email = {
                                    flow.next = AFTER_WELCOME
                                    flow.trouble = null
                                    go(FamilyRoutes.SIGN_IN)
                                },
                                start = { begin(family) },
                            ), signedIn = user != null, busy = flow.busy, trouble = flow.trouble)
                        }
                    }
                    composable(Routes.WHO) { WhoScreen(::back, ::pick) }
                    composable(Routes.HOW) { HowScreen(::back, onDone = { go(Routes.TURN_ON) }) }
                    composable(Routes.PROMISE) {
                        PromiseScreen(::back, onNext = {
                            settings.setupBegun = true
                            go(Routes.HOW)
                        })
                    }
                    composable(Routes.TURN_ON) {
                        // Back from Android's settings with the keyboard switched on: the list to pick it from is all that comes next.
                        var wasOn by rememberSaveable { mutableStateOf(setup.keyboardOn) }
                        LaunchedEffect(setup.keyboardOn) {
                            val justOn = setup.keyboardOn && !wasOn
                            wasOn = setup.keyboardOn
                            if (justOn && !setup.keyboardChosen) {
                                delay(400)   // Android only shows the list over a page that has settled
                                SetupIntents.keyboardPicker(context)
                            }
                        }
                        TurnOnScreen(setup, ::back, ::step, onLater = {
                            if (!settingUp) back()
                            else if (settings.who == Who.HELPER) go(Routes.ALL_SET)   // they came for the others, and this waits on Home
                            else setUpAfter(Routes.TURN_ON)
                        }, onDone = {
                            if (!settingUp) back()
                            else if (Build.VERSION.SDK_INT >= 33 && !Warnings.allowed(context)) askToNotifyAndGoOn.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else setUpAfter(Routes.TURN_ON)
                        }, title = if (settingUp && settings.who == Who.HELPER) listOf("Protect this", "phone as well?") else listOf("Turn on in 3 steps"))
                    }
                    composable(Routes.SETUP_KEEP) { KeepSetupScreen(keep, ::back, ::keepStep) { setUpAfter(Routes.SETUP_KEEP) } }
                    composable(Routes.MODEL) {
                        val leave = { if (settingUp) setUpAfter(Routes.MODEL) else back() }
                        var tries by rememberSaveable { mutableIntStateOf(0) }
                        // "Ready" only says that the file is here. Whether this phone can use it is another matter.
                        val trial by produceState<Trial>(Trial.Busy, model is ModelState.Ready, tries) {
                            value = Trial.Busy
                            if (model is ModelState.Ready) value = SafetyPipeline.ready(context).tryOut()
                        }
                        ModelScreen(
                            model, graph.model.spec.bytes, connection, settingUp,
                            ModelActions(::back, { graph.model.start(it) }, graph.model::pause, graph.model::delete, leave) { tries++ }, trial = trial,
                        )
                    }
                    composable(Routes.VISION) {
                        ModelScreen(
                            vision, graph.vision.totalBytes, connection, settingUp = false,
                            ModelActions(::back, { graph.vision.start(it) }, graph.vision::pause, graph.vision::delete, ::back),
                            titleAdd = "Add screenshot reader",
                            readyBody = "The screenshot reader is on this phone. It reads screenshots and checks QR codes offline.",
                            fallbackHint = "QR codes are checked right away. Add this to read text and visual clues in screenshots too.",
                        )
                    }
                    composable(Routes.ALL_SET) {
                        val guardian = family?.takeIf { !it.guarding }?.guardians?.firstOrNull()?.name
                        val helper = settings.who == Who.HELPER
                        val on = protection(choices, setup).let { it == Protection.On || it == Protection.Partly }
                        AllSetScreen(choices.name, { settings.name = it.trim() }, onAddPerson = { sheet = Sheet.EditPerson(null, name = guardian.orEmpty()) }, onHome = {
                            tab = Tab.Home
                            home()
                        }, trusted = people.firstOrNull()?.name?.substringBefore(' '), audience = choices.audience, onAudience = if (helper) null else ::chooseAge,
                            add = if (helper) null else if (guardian != null) "Add $guardian’s number" else "Add someone I trust",
                            ready = on || helper, text = if (helper) "Your family is waiting on Home." else if (!on) "Nothing is checked yet. Finish on Home." else if (guardian != null && people.isEmpty()) "With $guardian’s number, calling them is one tap." else null)
                    }
                    composable(Routes.MAIN) {
                        val arriving = remember { settingUp }
                        LaunchedEffect(Unit) { settingUp = false }
                        BackHandler(tab != Tab.Home) { tab = Tab.Home }
                        val simple = choices.simpleHome
                        val told by produceState(emptyList<FamilyAlert>(), family?.guarding) { if (family?.guarding == true) graph.families.alerts.collect { value = it } }
                        val hushed = listening && !setup.heard
                        val home = HomeData(
                            choices.name, protection(choices, setup), week, alerts, alerts.any { it.time > choices.alertsSeen }, now, model, offline, familyWaiting,
                            hushed = hushed, mayStop = listening && keep.next != null, offerIsland = !choices.island && !settings.sawIsland, offerWeb = !choices.checkLinks && !choices.checkPages && !settings.sawWeb, people = people, family = family.takeIf { familiesOffered }, familyAlerts = told,
                        )
                        val doing = HomeActions(
                            name = { sheet = Sheet.Name }, settings = { go(Routes.SETTINGS) }, alerts = { go(Routes.ALERTS) },
                            protection = { if (!setup.done) setUp() else if (hushed) openOurNotifications() else go(Routes.SETTINGS) }, warnings = ::openOurNotifications,
                            ask = ::askSomeone, addPerson = { sheet = Sheet.EditPerson(null, name = family?.takeIf { !it.guarding && simple }?.guardians?.firstOrNull()?.name.orEmpty()) },
                            call = { open(Advice.dial(it.number)) }, askOne = ::ask,
                            finishFamily = { sheet = Sheet.FamilyMode }, family = { go(FamilyRoutes.HOME) }, invite = { go(FamilyRoutes.INVITE) }, check = ::checkMessage, member = { go(FamilyRoutes.person(it.id)) },
                            model = { go(Routes.MODEL) }, alert = { go("${Routes.ALERT}/${it.id}") }, keep = { go(Routes.KEEP) }, island = { go(Routes.ISLAND) }, web = { go(Routes.WEB) },
                        )
                        MainTabs(tab, { tab = it }, arriving) { current ->
                            when (current) {
                                Tab.Home -> if (simple) SimpleHomeScreen(home, doing) else HomeScreen(home, doing)
                                Tab.People -> PeopleScreen(people, { sheet = Sheet.EditPerson(null, it) }, family, if (familiesOffered) ({ go(FamilyRoutes.HOME) }) else null) { sheet = Sheet.OnePerson(it) }
                                Tab.Help -> HelpScreen(::checkMessage, whose = choices.audience, onOpen = ::open)
                            }
                        }
                    }
                    composable(Routes.SETTINGS) {
                        val account = if (!familiesOffered) null else {
                            val user by graph.families.account.user.collectAsStateWithLifecycle()
                            user?.let { it.email ?: "Signed in" } ?: if (graph.families.account.known) "Signed in" else "Sign in with Google or your email"
                        }
                        SettingsScreen(choices, setup, changes, ::back, mayStop = keep.next != null, account = account, family = family?.takeIf { familiesOffered && it.guarding }?.name)
                    }
                    if (familiesOffered) familyPages(nav, familyFlow, choices.name, now, model is ModelState.Ready || model is ModelState.Unsupported, if (model is ModelState.Ready) graph.summariser else null, confirmations, ::back, ::open, { go(Routes.MODEL) }, graph.people.items, { name -> sheet = Sheet.EditPerson(null, name = name) },
                        onAskToNotify = { if (Build.VERSION.SDK_INT >= 33) askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        setUp = if (settingUp) FamilySetUp(signedIn = ::begin, joined = ::joined, goOn = { setUpAfter(Routes.WHO) }) else null)
                    composable(Routes.ALERTS) {
                        LaunchedEffect(alerts) { settings.alertsSeen = System.currentTimeMillis() }
                        AlertListScreen(alerts, now, ::back, if (choices.simpleHome) emptyList() else week) { go("${Routes.ALERT}/${it.id}") }
                    }
                    composable("${Routes.ALERT}/{id}") { page ->
                        val id = page.arguments?.getString("id")
                        val loaded by produceState(false) {
                            graph.alerts.loaded()
                            value = true
                        }
                        val alert = alerts.firstOrNull { it.id == id }
                        if (alert != null) {
                            LaunchedEffect(alert.id) {
                                Warnings.dismiss(context, alert)
                                // The dot on the bell is about the newest alert, and this may be the one.
                                if (alerts.none { it.time > alert.time } && alert.time > settings.alertsSeen) settings.alertsSeen = alert.time
                            }
                            val marks by produceState(emptyList(), alert.text, alert.from) {
                                value = SafetyPipeline.ready(context).highlights(alert.text, app.safetykeyboard.detect.Direction.INCOMING, alert.from)
                            }
                            fun mark(state: AlertState, words: String) {
                                graph.alerts.mark(alert.id, state)
                                RiskStore.settle(alert.id)   // the keyboard need not bring it up again
                                confirmations.show(words, "Undo") { graph.alerts.mark(alert.id, AlertState.OPEN) }
                            }
                            val voice = remember { Voice(context) { confirmations.show("This phone has no voice for that yet") } }
                            DisposableEffect(voice) { onDispose { voice.stop() } }
                            AlertDetailScreen(alert, marks, AlertActions(
                                read = if (choices.readAloud) voice::read else null,
                                back = ::back, block = { sheet = Sheet.Block(alert) }, ask = ::askHere,
                                callSomeone = { people.firstOrNull()?.let { open(Advice.dial(it.number)) } },
                                fine = {
                                    mark(AlertState.FINE, "OK, marked as fine")
                                    back()
                                },
                                undo = { graph.alerts.mark(alert.id, AlertState.OPEN) }, call = { open(it.intent()) },
                            ), choices.audience, people.singleOrNull()?.name ?: people.firstOrNull()?.name.takeIf { choices.audience == Audience.OLDER })
                        } else if (loaded) {
                            DetailPage("That alert is gone", ::back) { NothingYet("Nothing left to see", "Alerts stay for 30 days, unless you delete them first.") }
                        }
                    }
                    composable(Routes.CHECKING) {
                        val watched = remember(choices.watchedApps) { ChatApps.installed(context).count { it.id in choices.watchedApps } }
                        CheckingScreen(choices, setup, watched, model, changes, ::back, offline, vision)
                    }
                    composable(Routes.TYPING) { TypingScreen(choices, learned.size, changes, ::back) }
                    composable(Routes.LOOK) { LookScreen(choices, changes, ::back) }
                    composable(Routes.AGE) { AgeScreen(choices, changes, ::back) }
                    composable(Routes.PRIVACY) {
                        AboutPrivacyScreen(model !is ModelState.Unsupported, familiesOffered, ::back, PolicyPage.intent?.let { { open(it) } }, { open(PolicyPage.letter) }) { go(Routes.LICENCES) }
                    }
                    composable(Routes.LICENCES) { LicencesScreen(::back) { go("${Routes.LICENCES}/$it") } }
                    composable("${Routes.LICENCES}/{index}") { LicenceScreen(it.arguments?.getString("index")?.toIntOrNull() ?: 0, ::back) }
                    composable(Routes.CONNECT) {
                        ConnectScreen(
                            choices.island,
                            ::back,
                            onIsland = { go(Routes.ISLAND) },
                            onWidgets = { go(Routes.WIDGETS) },
                            onTile = { CheckTile.offer(context) { confirmations.show(it) } },
                        )
                    }
                    composable(Routes.WIDGETS) {
                        WidgetsScreen(::back) { if (!SafetyWidget.offer(context, it)) confirmations.show("Hold your home screen, then pick Widgets") }
                    }
                    composable(Routes.WEB) {
                        LaunchedEffect(Unit) { settings.sawWeb = true }
                        WebScreen(choices.checkLinks && setup.links, choices.checkPages && setup.pages, ::back, ::checkLinks, ::checkPages)
                    }
                    composable(Routes.KEEP) {
                        KeepScreen(keep, ::back, ::keepStep)
                    }
                    composable(Routes.ISLAND) {
                        val (allowed, own) = rememberIslandAllowed()
                        LaunchedEffect(Unit) { settings.sawIsland = true }
                        IslandScreen(choices, allowed, choices.checkIncoming && setup.notifications, IslandPageActions(
                            back = ::back,
                            island = { on ->
                                settings.island = on
                                if (!on) graph.island.hide() else if (!allowed && (own == PhoneIsland.State.None || !settings.islandOfPhone)) allowIsland()
                            },
                            rests = { settings.islandRests = it }, nudge = { settings.islandNudge = it }, everyCheck = { settings.islandChecks = it }, everyApp = { settings.checkEverything = it }, allow = ::allowIsland,
                            ofPhone = { settings.islandOfPhone = it; graph.island.hide() },
                            letIn = ::openOurNotifications,
                            notifications = { turnOnNotifications { if (!setup.notifications) step(2) } }, example = { graph.island.example() },
                        ), remember(LocalConfiguration.current, choices.islandNudge) { graph.island.place }, own)
                    }
                    composable(Routes.PRACTICE) { PracticeScreen(people.firstOrNull()?.name?.substringBefore(' ')?.take(10) ?: "Mum", ::back) }
                    composable(Routes.CHECK) {
                        CheckScreen(
                            shared,
                            ::back,
                            ::askSomeone,
                            rulesOnly = model !is ModelState.Unsupported && model !is ModelState.Ready,
                            sharedImage = sharedImage,
                            visionOffered = vision !is ModelState.Unsupported,
                            visionReady = vision is ModelState.Ready,
                            onVisionModel = { go(Routes.VISION) },
                            checkImage = { uri ->
                                val res = graph.vision.analyze(uri, context.contentResolver)
                                CheckResult(
                                    res.verdict,
                                    res.extractedText,
                                    res.marks,
                                    qrPayload = res.qrPayload,
                                    visualCue = res.visualCue,
                                    fromScreenshot = true,
                                    visionUsed = res.visionUsed,
                                )
                            },
                        ) { text, direction ->
                            val pipeline = SafetyPipeline.ready(context)
                            val verdict = pipeline.check(text, direction)
                            val raw: (suspend () -> String)? = if (BuildConfig.DEBUG && model is ModelState.Ready) ({
                                pipeline.askModel(text, direction)?.let { "${it.label.id}, ${it.confidence}, ${it.reasons.joinToString()}" } ?: "no answer"
                            }) else null
                            CheckResult(verdict, text, pipeline.highlights(text, direction), raw, model is ModelState.Ready && pipeline.shortOfMemory)
                        }
                    }
                }
            }
            val overTabs = entry?.destination?.route == Routes.MAIN
            ConfirmationHost(confirmations, Modifier.align(Alignment.BottomCenter).aboveSystemGestures().padding(bottom = if (overTabs) SafetySpace.tabBar + 12.dp else 16.dp))
        }
    }

    SheetHost(sheet, { if (it is Sheet.Block) "Block them in ${ChatApps.displayName(it.alert.app, context)}" else it.title }, onClose = { sheet = null }) { current ->
        when (current) {
            is Sheet.Consent -> ConsentContent(
                if (current.notifications) Disclosure.notifications else Disclosure.keyboard,
                onAgree = {
                    if (current.notifications) settings.checkIncoming = true else settings.agreeToKeyboard()
                    if (settings.watchedApps.isEmpty()) sheet = Sheet.Apps("Carry on", current.then) else {
                        sheet = null
                        current.then()
                    }
                },
                onDecline = { sheet = null },
            )
            is Sheet.LinkConsent -> LinkConsentContent({
                sheet = null
                val question = LinkGuard.ask(context)
                settings.checkLinks = true
                askForLinks.launch(question)
            }) { sheet = null }
            is Sheet.PageConsent -> PageConsentContent({
                sheet = null
                settings.checkPages = true
                if (!setup.pages) allowPages()
            }) { sheet = null }
            is Sheet.Apps -> {
                val installed = remember { ChatApps.installed(context) }
                var watchAll by remember(current) { mutableStateOf(settings.checkAllMessages) }
                var skipped by remember(current) { mutableStateOf(settings.skippedApps) }
                AppsContent(
                    installed,
                    if (settings.appsChosen) settings.watchedApps else installed.filterNot { it in ChatApps.mail }.map { it.id }.toSet(),
                    current.button,
                    allMessages = watchAll,
                    skipped = skipped,
                    onAllMessages = { watchAll = it },
                    onSkipped = { skipped = it },
                ) { chosen ->
                    settings.checkAllMessages = watchAll
                    settings.skippedApps = skipped
                    settings.watchedApps = chosen
                    sheet = null
                    current.then()
                }
            }
            is Sheet.Restricted -> RestrictedContent({ SetupIntents.appInfo(context) }) {
                sheet = null   // or the question would still be there after the switch went on
                current.open()
            }
            is Sheet.OnePerson -> PersonSheetContent(current.person, { ask(current.person) }, {
                sheet = null
                open(Advice.dial(current.person.number))
            }) { sheet = Sheet.EditPerson(current.person) }
            is Sheet.EditPerson -> EditPersonContent(current.person, onSave = {
                graph.people.save(it)
                sheet = null
                confirmations.show(if (current.person == null) "${it.name} added" else "Saved")
                current.then(it)
            }, likely = current.likely, name = current.name, onRemove = {
                val gone = current.person ?: return@EditPersonContent
                graph.people.remove(gone.id)
                sheet = null
                confirmations.show("${gone.name} removed", "Undo") { graph.people.save(gone) }
            })
            is Sheet.Ask -> AskSheetContent(people, ::ask)
            is Sheet.Block -> BlockSheetContent(current.alert, onOpenApp = {
                context.packageManager.getLaunchIntentForPackage(current.alert.app)?.let(::open)
                    ?: confirmations.show("We couldn’t open that app")
            }, onDone = {
                sheet = null
                graph.alerts.mark(current.alert.id, AlertState.BLOCKED)
                RiskStore.settle(current.alert.id)
                confirmations.show("Marked as blocked", "Undo") { graph.alerts.mark(current.alert.id, AlertState.OPEN) }
            })
            is Sheet.FamilyMode -> {
                Text("Connect with a guardian you trust, or keep everything on this phone. You can change your mind any time.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
                Spacer(Modifier.height(24.dp))
                SafetyButton("Connect my family", Modifier.fillMaxWidth()) {
                    sheet = null
                    go(FamilyRoutes.HOME)
                }
                Spacer(Modifier.height(12.dp))
                SafetyButton("Keep it just for me", Modifier.fillMaxWidth(), ButtonKind.Secondary) {
                    settings.familyWanted = false
                    sheet = null
                }
            }
            is Sheet.Name -> NameContent(choices.name) {
                settings.name = it
                sheet = null
            }
            is Sheet.ClearWords -> {
                Text("The keyboard forgets every new word that it has learnt from you, such as names. The words that came with it stay.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
                Spacer(Modifier.height(24.dp))
                SafetyButton("Clear them", Modifier.fillMaxWidth(), ButtonKind.Strong) {
                    graph.words.clear()
                    sheet = null
                    confirmations.show("Learned words cleared")
                }
                Spacer(Modifier.height(12.dp))
                SafetyButton("Keep them", Modifier.fillMaxWidth(), ButtonKind.Secondary) { sheet = null }
            }
            is Sheet.ClearHistory -> {
                Text("Every saved alert and daily count goes from this phone. You can’t undo it.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
                Spacer(Modifier.height(24.dp))
                SafetyButton("Delete it", Modifier.fillMaxWidth(), ButtonKind.Strong) {
                    graph.alerts.clear()
                    graph.stats.clear()
                    RiskStore.clearAll()
                    sheet = null
                    confirmations.show("Alert history deleted")
                }
                Spacer(Modifier.height(12.dp))
                SafetyButton("Keep it", Modifier.fillMaxWidth(), ButtonKind.Secondary) { sheet = null }
            }
        }
    }
}

@Composable
private fun ColumnScope.RestrictedContent(onAppInfo: () -> Unit, onTry: () -> Unit) {
    Text("Android locks this switch for apps that didn’t come from an app store. To unlock it:", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
    Spacer(Modifier.height(12.dp))
    listOf(
        "Tap Open App info below.", "Tap the three dots at the top.", "Tap “Allow restricted settings”.", "Come back here and try again.",
    ).forEachIndexed { i, text -> Text("${i + 1}. $text", Modifier.padding(bottom = 8.dp), style = SafetyType.bodyLarge, color = SafetyColor.Grey) }
    Spacer(Modifier.height(16.dp))
    SafetyButton("Open App info", Modifier.fillMaxWidth(), onClick = onAppInfo)
    Spacer(Modifier.height(12.dp))
    SafetyButton("Try the switch again", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onTry)
}

@Composable
private fun NameContent(name: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(name) }
    Text("It’s only used to say hello, and stays on this phone.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(20.dp))
    SafetyField(
        "Your first name", text, { text = it.take(20) }, options = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        actions = KeyboardActions { onSave(text) },
    )
    Spacer(Modifier.height(24.dp))
    SafetyButton("Save", Modifier.fillMaxWidth()) { onSave(text) }
}

/** What is really working right now, which needs our own switch and Android's switch to both be on. */
internal fun protection(choices: Settings.Snapshot, setup: SetupStatus): Protection {
    val keyboard = choices.checkOutgoing && setup.keyboardChosen
    val messages = choices.checkIncoming && setup.notifications
    val covered = choices.checkAllMessages || choices.watchedApps.isNotEmpty()
    return when {
        covered && keyboard && messages && setup.heard -> Protection.On
        covered && (keyboard || messages) -> Protection.Partly
        setup.done -> Protection.Off
        else -> Protection.Unfinished
    }
}

/** Ticks once a minute, so that "10 min" and "Today" stay true while the screen is open. */
@Composable
private fun rememberNow(): Long {
    val stats = LocalContext.current.graph.stats
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        stats.refresh()
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
            stats.refresh()
        }
    }
    return now
}

/** The tabs, with the glass bar floating over them. */
@Composable
fun MainTabs(tab: Tab, onTab: (Tab) -> Unit, arriving: Boolean = false, content: @Composable (Tab) -> Unit) {
    val still = LocalReducedMotion.current
    val backdrop = rememberBackdrop()
    val saved = rememberSaveableStateHolder()
    val rise = with(LocalDensity.current) { 10.dp.roundToPx() }
    var up by remember { mutableStateOf(!arriving || still) }
    LaunchedEffect(Unit) {
        delay(120)
        up = true
    }
    val risen by androidx.compose.animation.core.animateFloatAsState(if (up) 1f else 0f, SafetyMotion.pop(), label = "bar")
    Box(Modifier.fillMaxSize()) {
        // The bar floats over the page. A screen reader reads the whole page first, and then the tabs.
        Box(Modifier.fillMaxSize().semantics { isTraversalGroup = true }.backdropSource(backdrop, SafetyColor.Page)) {
            AnimatedContent(
                tab, label = "tab",
                transitionSpec = { if (still) EnterTransition.None togetherWith ExitTransition.None else SafetyTransitions.tabIn(rise) togetherWith SafetyTransitions.tabOut },
            ) { current -> saved.SaveableStateProvider(current.name) { content(current) } }
            // Rows melt away under the bar, so there is no half a line left between the glass and the edge of the phone.
            val page = SafetyColor.Page
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Spacer(Modifier.fillMaxWidth().height(SafetySpace.tabBar + 8.dp).background(Brush.verticalGradient(0f to page.copy(alpha = 0f), .5f to page.copy(alpha = .7f), .85f to page)))
                Spacer(Modifier.fillMaxWidth().background(page).aboveSystemGestures())
            }
        }
        GlassTabBar(
            backdrop, tab, onTab,
            Modifier.align(Alignment.BottomCenter).semantics { isTraversalGroup = true; traversalIndex = 1f }.graphicsLayer { translationY = (1f - risen) * 120.dp.toPx() },
        )
    }
}
