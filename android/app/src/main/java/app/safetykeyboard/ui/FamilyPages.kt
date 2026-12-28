package app.safetykeyboard.ui

import app.safetykeyboard.ui.screens.AccountScreen
import app.safetykeyboard.graph
import android.provider.MediaStore
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.open
import app.safetykeyboard.data.Person
import app.safetykeyboard.family.Families
import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.FamilyException
import app.safetykeyboard.family.GuardianFeed
import app.safetykeyboard.family.Invitation
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Notice
import app.safetykeyboard.family.Push
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.SharedSettings
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.insights.Insights
import app.safetykeyboard.insights.Summariser
import app.safetykeyboard.listen.Warnings
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.Confirmations
import app.safetykeyboard.ui.components.SheetHost
import app.safetykeyboard.ui.screens.CodeScreen
import app.safetykeyboard.ui.screens.CreateFamilyScreen
import app.safetykeyboard.ui.screens.FamilyActions
import app.safetykeyboard.ui.screens.FamilyAlertActions
import app.safetykeyboard.ui.screens.FamilyAlertScreen
import app.safetykeyboard.ui.screens.FamilyConsentScreen
import app.safetykeyboard.ui.screens.FamilyIntroScreen
import app.safetykeyboard.ui.screens.FamilyScreen
import app.safetykeyboard.ui.screens.FamilyWaitScreen
import app.safetykeyboard.ui.screens.GuardianAdvice
import app.safetykeyboard.ui.screens.InsightsScreen
import app.safetykeyboard.ui.screens.InstantScreen
import app.safetykeyboard.ui.screens.InviteActions
import app.safetykeyboard.ui.screens.InviteScreen
import app.safetykeyboard.ui.screens.JoinScreen
import app.safetykeyboard.ui.screens.LONGEST_NAME
import app.safetykeyboard.ui.screens.SignInScreen
import app.safetykeyboard.ui.screens.SureContent
import app.safetykeyboard.ui.screens.Writer
import app.safetykeyboard.ui.screens.ago
import app.safetykeyboard.ui.screens.invitation
import app.safetykeyboard.ui.screens.MemberActions
import app.safetykeyboard.ui.screens.MemberScreen
import app.safetykeyboard.ui.screens.isAbout
import app.safetykeyboard.ui.screens.named
import app.safetykeyboard.ui.screens.removal
import app.safetykeyboard.ui.screens.together
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object FamilyRoutes {
    const val HOME = "family"
    const val SIGN_IN = "family_sign_in"
    const val CODE = "family_code"
    const val CREATE = "family_create"
    const val JOIN = "family_join"
    const val CONSENT = "family_consent"
    const val INVITE = "family_invite"
    const val ACCOUNT = "account"
    const val INSTANT = "family_instant"
    const val INSIGHTS = "family_insights"
    const val PERSON = "family_person/{id}"

    fun person(id: String) = "family_person/${Uri.encode(id)}"

    const val ALERT = "family_alert/{kind}/{line}/{at}"

    /** [at] is when it was, or 0 for whoever only has the notification. */
    fun alert(notice: Notice, at: Long = 0) = "family_alert/${notice.kind.id}/${Uri.encode(notice.line)}/$at"
}

private sealed interface Sure {
    val title: String

    class Remove(val member: Member) : Sure {
        override val title = "Remove ${member.name}?"
    }
    class Cancel(val invite: app.safetykeyboard.family.Invite) : Sure {
        override val title = "Cancel ${invite.spoken}?"
    }
    class Leave(val family: Family) : Sure {
        override val title = "Leave ${family.name}?"
    }
    /** May guardians change the settings of this phone? */
    class Settings(val guardians: List<String>) : Sure {
        override val title = "Let guardians help?"
    }
    object SignOut : Sure {
        override val title = "Sign out?"
    }
    object Delete : Sure {
        override val title = "Delete your account?"
    }
}

/**
 * What the family pages remember while somebody goes from one to the next. The words outlive the app: people leave it to read
 * their email, and Android may close it in the meantime.
 */
@Stable
class FamilyFlow(val families: Families, val feed: GuardianFeed, private val scope: CoroutineScope, saved: List<String> = emptyList()) {
    var busy by mutableStateOf(false)
        private set
    var trouble by mutableStateOf<Trouble?>(null)

    /** Where signing in leads to, if there is no family yet. */
    var next = saved.getOrElse(0) { FamilyRoutes.HOME }
    var email = saved.getOrElse(1) { "" }
    var name = saved.getOrElse(3) { "" }
    var code = saved.getOrElse(2) { "" }

    /** An invitation was opened, and the page about families has not dealt with it yet. */
    var opened by mutableStateOf(code.isNotEmpty())

    /** We know whether there is a family. */
    var looked by mutableStateOf(false)
        private set

    /** An invitation that was opened needs no typing, so its page goes on by itself. Once: whoever comes back wants to change something. */
    var goOn by mutableStateOf(false)

    fun invited(code: String) {
        this.code = code
        opened = true
        goOn = true
    }

    /** The family of whoever just signed in. If only the family server is out of reach, they are signed in all the same. */
    suspend fun found(): Family? = try {
        families.refresh()
    } catch (_: FamilyException) {
        null
    }

    /** The page to go to for [route], which may be the one to sign in first. */
    fun step(route: String): String {
        next = route
        val signedIn = families.account.user.value != null || route == FamilyRoutes.ACCOUNT && families.account.known
        return if (signedIn) route else FamilyRoutes.SIGN_IN
    }

    var invitation: Invitation? = null

    /** One thing at a time. What goes wrong is shown on the page that asked for it. */
    fun start(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        trouble = null
        scope.launch(Dispatchers.Main.immediate) {   // the work ends with going to another page, and only this thread may do that
            try {
                work()
            } catch (e: FamilyException) {
                trouble = e.trouble
            } finally {
                busy = false
            }
        }
    }

    /** What the page does by itself when it opens. It can take a while, so it never stands in the way of a tap. */
    fun look() {
        if (busy) return
        trouble = null
        scope.launch(Dispatchers.Main.immediate) {
            try {
                // Somebody who never signed in causes no traffic by reading about families.
                if (families.account.known || families.current() != null) families.refresh()
                looked = true
            } catch (e: FamilyException) {
                if (!busy) trouble = e.trouble
            }
        }
    }
}

/** Lazy, because for somebody without a family there is nothing to remember. */
@Composable
fun rememberFamilyFlow(families: () -> Families, feed: () -> GuardianFeed): Lazy<FamilyFlow> {
    val scope = rememberCoroutineScope()
    fun flow(saved: List<String> = emptyList()) = lazy { FamilyFlow(families(), feed(), scope, saved) }
    return rememberSaveable(saver = listSaver({ if (it.isInitialized()) listOf(it.value.next, it.value.email, if (it.value.opened || it.value.invitation != null) it.value.code else "", if (it.value.invitation != null) it.value.name else "") else emptyList() }, { flow(it) })) { flow() }
}

/** While somebody sets up the app, its next step comes after a page about families, and not the family. */
class FamilySetUp(
    /** Signed in from the welcome page, or found to have a family already. */
    val signedIn: (Family?) -> Unit,
    val joined: (Role) -> Unit,
    val goOn: () -> Unit,
)

/** Every page about families. [myName] is what this person called themselves, if they did. */
fun NavGraphBuilder.familyPages(
    nav: NavHostController,
    lazyFlow: Lazy<FamilyFlow>,
    myName: String,
    now: Long,
    smart: Boolean,
    /** Null on a phone without the AI model. */
    summariser: Summariser?,
    confirmations: Confirmations,
    onBack: () -> Unit,
    onOpen: (Intent) -> Unit,
    onModel: () -> Unit,
    people: StateFlow<List<Person>>,
    onAddPerson: (String) -> Unit,
    onAskToNotify: () -> Unit,
    setUp: FamilySetUp? = null,
) {
    fun go(route: String) {
        lazyFlow.value.trouble = null
        nav.navigate(route) { launchSingleTop = true }
    }
    fun home() {
        lazyFlow.value.trouble = null
        if (!nav.popBackStack(FamilyRoutes.HOME, inclusive = false)) nav.navigate(FamilyRoutes.HOME)
    }

    /** Signed in. Whoever has a family already sees that, and everybody else goes on with what they came for. */
    suspend fun FamilyFlow.arrive() {
        if (setUp != null) {
            val found = found()
            if (found != null || next == AFTER_WELCOME) setUp.signedIn(found) else {
                nav.popBackStack(FamilyRoutes.SIGN_IN, inclusive = true)
                go(next)
            }
            return
        }
        if (next == FamilyRoutes.ACCOUNT) {
            nav.popBackStack(FamilyRoutes.SIGN_IN, inclusive = true)
            go(next)
            return
        }
        val found = families.refresh()
        home()
        if (found != null) confirmations.show("Welcome back to ${found.name}")
        else if (next != FamilyRoutes.HOME) go(next)
        else confirmations.show("You’re signed in, but in no family yet")
    }
    fun FamilyFlow.myName() = myName.ifBlank { families.account.user.value?.name.orEmpty() }.take(LONGEST_NAME)
    fun FamilyFlow.after(route: String) = go(step(route))

    composable(FamilyRoutes.HOME) {
        val flow = lazyFlow.value
        val families = flow.families
        val saved by families.saved.collectAsStateWithLifecycle()
        val alerts by families.alerts.collectAsStateWithLifecycle()
        val invites by families.invites.collectAsStateWithLifecycle()
        val user by families.account.user.collectAsStateWithLifecycle()
        val signedOut by families.signedOut.collectAsStateWithLifecycle()
        val address by flow.feed.address.collectAsStateWithLifecycle()
        val rings by flow.feed.rings.collectAsStateWithLifecycle()
        val context = LocalContext.current
        var sheet by remember { mutableStateOf<Sure?>(null) }
        var mayNotify by remember { mutableStateOf(Warnings.allowed(context)) }
        LifecycleResumeEffect(Unit) {
            mayNotify = Warnings.allowed(context)
            flow.look()
            onPauseOrDispose {}
        }
        val family = saved.firstOrNull()
        LaunchedEffect(flow.opened, family == null, flow.looked, flow.trouble) {
            if (flow.opened && family != null) {
                flow.opened = false
                flow.code = ""
                confirmations.show("You’re in ${family.name} already. Leave it before you join another")
            } else if (flow.opened && (flow.looked || flow.trouble == Trouble.SIGNED_OUT)) {   // otherwise we are still finding out
                flow.opened = false
                flow.after(FamilyRoutes.JOIN)
            }
        }
        val onPage = flow.trouble.takeIf { sheet == null }
        when {
            family != null -> {
                LaunchedEffect(family.guarding) { if (family.guarding && !mayNotify) onAskToNotify() }
                FamilyScreen(
                    family, alerts, user?.email, now, address != null, mayNotify, onPage,
                    FamilyActions(
                        back = onBack,
                        share = { on ->
                            if (on) {
                                flow.invitation = null
                                go(FamilyRoutes.CONSENT)
                            } else flow.start {
                                families.share(false)
                                confirmations.show("Alerts are off. Nobody is told")
                            }
                        },
                        test = {
                            flow.start {
                                families.test()
                                confirmations.show("Sent. It can take 15 minutes")
                            }
                        },
                        code = { sheet = Sure.Cancel(it) },
                        invite = { go(FamilyRoutes.INVITE) },
                        person = { go(FamilyRoutes.person(it.id)) }, instant = { go(FamilyRoutes.INSTANT) }, insights = { go(FamilyRoutes.INSIGHTS) },
                        notifications = {
                            onOpen(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
                        },
                        signIn = {
                            flow.next = FamilyRoutes.HOME
                            go(FamilyRoutes.SIGN_IN)
                        },
                        leave = { sheet = Sure.Leave(family) }, account = { go(flow.step(FamilyRoutes.ACCOUNT)) }, model = onModel,
                        alert = { go(FamilyRoutes.alert(Notice.of(it), it.at)) },
                        settings = { on ->
                            if (on) sheet = Sure.Settings(family.guardians.map { it.name }) else flow.start {
                                families.openSettings(false)
                                confirmations.show("Only you change settings now")
                            }
                        },
                    ), smart, invites, rings, signedOut,
                )
            }
            user != null || !families.account.known -> FamilyIntroScreen(
                user, onBack, onCreate = { flow.after(FamilyRoutes.CREATE) }, onJoin = { flow.after(FamilyRoutes.JOIN) }, onSignIn = { flow.after(FamilyRoutes.HOME) },
                onAccount = { go(FamilyRoutes.ACCOUNT) },
            )
            else -> FamilyWaitScreen(onPage, onBack) { flow.start { families.refresh() } }
        }
        FamilySheets(sheet, family, flow, confirmations) {
            sheet = null
            flow.trouble = null
        }
    }
    composable(FamilyRoutes.PERSON) { page ->
        val flow = lazyFlow.value
        val saved by flow.families.saved.collectAsStateWithLifecycle()
        val alerts by flow.families.alerts.collectAsStateWithLifecycle()
        val known by people.collectAsStateWithLifecycle()
        var sheet by remember { mutableStateOf<Sure?>(null) }
        LifecycleResumeEffect(Unit) {
            flow.look()
            onPauseOrDispose {}
        }
        val loaded by produceState(false) {
            flow.families.current()
            value = true
        }
        val family = saved.firstOrNull()
        val member = family?.takeIf { it.guarding }?.members?.firstOrNull { it.id == page.arguments?.getString("id") && it.id != family.me }
        // Shown at once, while it is on its way to the server.
        var asked by remember(member?.settings, flow.busy) { mutableStateOf<SharedSettings?>(null) }
        if (family != null && member != null) MemberScreen(
            member.copy(settings = asked ?: member.settings), alerts.filter { it.isAbout(member, family) && it.kind != RiskKind.TEST }.sortedByDescending { it.at }, known.named(member.name), now,
            MemberActions(
                back = onBack, call = { onOpen(Advice.dial(it.number)) }, text = { onOpen(Advice.text(it.number, "Hi, how are you? Give me a ring when you have a moment.")) },
                add = { onAddPerson(member.name) }, alert = { go(FamilyRoutes.alert(Notice.of(it), it.at)) }, remove = { sheet = Sure.Remove(member) },
                set = { change ->
                    if (!flow.busy) {
                        flow.start { flow.families.set(member, change) }
                        asked = member.settings?.let(change)
                    }
                },
            ), flow.trouble.takeIf { sheet == null },
        )
        // They left, or were just removed.
        if (loaded && member == null) LaunchedEffect(Unit) { nav.popBackStack(FamilyRoutes.PERSON, inclusive = true) }
        FamilySheets(sheet, family, flow, confirmations) {
            sheet = null
            flow.trouble = null
        }
    }
    composable(FamilyRoutes.ALERT) { page ->
        val flow = lazyFlow.value
        val saved by flow.families.saved.collectAsStateWithLifecycle()
        val alerts by flow.families.alerts.collectAsStateWithLifecycle()
        val known by people.collectAsStateWithLifecycle()
        LifecycleResumeEffect(Unit) {
            flow.look()   // Android may have closed the app, and the alerts are only in memory
            onPauseOrDispose {}
        }
        val loaded by produceState(false) {
            flow.families.current()
            value = true
        }
        val line = page.arguments?.getString("line").orEmpty()
        val at = page.arguments?.getString("at")?.toLongOrNull() ?: 0
        val notice = RiskKind.of(page.arguments?.getString("kind"))?.let { Notice.of(it.title, line) }
        val alert = alerts.filter { Notice.of(it) == notice && (at == 0L || it.at == at) }.maxByOrNull { it.at }
        // Any app can send somebody here, so it has to be an alert that we know.
        val ours = notice != null && (alert != null || flow.feed.hasShown(notice))
        if (loaded && (saved.firstOrNull()?.guarding != true || !ours && (flow.looked || flow.trouble != null))) {
            LaunchedEffect(Unit) { home() }
            return@composable
        }
        if (notice == null || !ours) return@composable   // for a moment, while the family is read
        FamilyAlertScreen(
            notice, if (alert != null) sent(alert, now) else "At ${notice.time}", known.named(notice.name),
            FamilyAlertActions(
                back = onBack, call = { onOpen(Advice.dial(it.number)) }, text = { onOpen(Advice.text(it.number, GuardianAdvice.of(notice.kind, notice.name).text)) },
                add = { onAddPerson(notice.name) }, help = { onOpen(it.intent()) }, family = ::home,
            ),
        )
    }
    composable(FamilyRoutes.SIGN_IN) {
        val flow = lazyFlow.value
        // The welcome page has the button for Google already. Whoever comes from there chose their email.
        val google = { flow.start { if (flow.families.account.withGoogle()) flow.arrive() } }
        SignInScreen(flow.busy, flow.trouble, onBack, google.takeIf { flow.next != AFTER_WELCOME }) { email ->
            flow.start {
                flow.families.account.sendCode(email)
                flow.email = email
                go(FamilyRoutes.CODE)
            }
        }
    }
    composable(FamilyRoutes.CODE) {
        val flow = lazyFlow.value
        CodeScreen(flow.email, flow.busy, flow.trouble, onBack, onAgain = {
            flow.start {
                flow.families.account.sendCode(flow.email)
                confirmations.show("A new code is on its way")
            }
        }) { code ->
            flow.start {
                flow.families.account.enterCode(code)
                flow.arrive()
            }
        }
    }
    composable(FamilyRoutes.CREATE) {
        val flow = lazyFlow.value
        CreateFamilyScreen(flow.myName(), flow.busy, flow.trouble, onBack, setUp?.goOn) { family, me ->
            flow.start {
                flow.families.create(family, me)
                setUp?.joined(Role.GUARDIAN)
                nav.popBackStack(FamilyRoutes.CREATE, inclusive = true)
                if (setUp == null) home()
                go(FamilyRoutes.INVITE)
                confirmations.show("$family is ready")
            }
        }
    }
    composable(FamilyRoutes.JOIN) {
        val flow = lazyFlow.value
        fun look(code: String, me: String) = flow.start {
            flow.invitation = flow.families.look(code)
            flow.code = code
            flow.name = me
            go(FamilyRoutes.CONSENT)
        }
        val me = flow.name.ifBlank { flow.myName() }
        if (flow.goOn && !flow.busy) LaunchedEffect(Unit) {
            flow.goOn = false
            flow.opened = false
            if (flow.code.isNotEmpty() && me.isNotEmpty()) look(flow.code, me)
        }
        // The camera of the phone reads the code, and the link in it opens this page again.
        JoinScreen(me, flow.code, flow.busy, flow.trouble, onBack, onCamera = { onOpen(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }, onLater = setUp?.goOn, onLook = ::look)
    }
    composable(FamilyRoutes.CONSENT) {
        val flow = lazyFlow.value
        val mine by flow.families.saved.collectAsStateWithLifecycle()
        val invitation = remember { flow.invitation }
        val family = remember { mine.firstOrNull() }
        if (invitation == null && family == null) {   // Android closed the app in the meantime
            LaunchedEffect(Unit) {
                flow.goOn = flow.code.isNotEmpty()   // the page before this one looks the invitation up again, and comes back here
                if (!flow.goOn || !nav.popBackStack(FamilyRoutes.JOIN, inclusive = false)) home()
            }
            return@composable
        }
        FamilyConsentScreen(
            invitation?.family ?: family?.name.orEmpty(), invitation?.guardians ?: family?.guardians.orEmpty().map { it.name },
            if (invitation != null) flow.name else family?.mine?.name.orEmpty(), invitation?.role ?: Role.MEMBER, joining = invitation != null, flow.busy, flow.trouble, onBack,
        ) { yes ->
            if (invitation != null) flow.start {
                flow.families.join(flow.code, flow.name, yes)
                flow.code = ""
                flow.name = ""
                flow.invitation = null
                if (setUp == null) home() else {
                    setUp.joined(invitation.role)
                    nav.popBackStack(FamilyRoutes.JOIN, inclusive = true)   // the code is used up
                    setUp.goOn()
                }
                confirmations.show("You’re in ${invitation.family}")
            } else if (yes) flow.start {
                flow.families.share(true)
                home()
                confirmations.show("Alerts are on")
            } else onBack()
        }
    }
    composable(FamilyRoutes.INVITE) {
        val flow = lazyFlow.value
        val families = flow.families
        val context = LocalContext.current
        val settings = context.graph.settings
        val saved by families.saved.collectAsStateWithLifecycle()
        val open by families.invites.collectAsStateWithLifecycle()
        val family = saved.firstOrNull()
        var role by rememberSaveable { mutableStateOf(Role.MEMBER) }
        var code by rememberSaveable { mutableStateOf<String?>(null) }
        var joined by rememberSaveable { mutableStateOf(emptyList<String>()) }
        val invite = open.firstOrNull { it.code == code && it.role == role }
        fun make() = flow.start {
            // One that was never sent is as good as new. Every new one counts towards the ten that may be open.
            val asked = role
            val spare = families.invites.value.firstOrNull { it.role == asked && it.until > now && it.mark !in settings.sentInvites }
            val made = spare ?: families.invite(asked)
            if (role == asked) code = made.code   // or they changed their mind, and the next one is on its way
        }
        LaunchedEffect(role, code, flow.busy) { if (code == null && joined.isEmpty() && !flow.busy && flow.trouble == null) make() }
        // Two people with their phones next to each other: as soon as one has joined, the other one sees it.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(code) {
            val mine = code ?: return@LaunchedEffect
            val before = families.current()?.members.orEmpty().map { it.id }.toSet()
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (joined.isEmpty()) {
                    delay(LOOK_AGAIN_MS)
                    val fresh = try {
                        families.refresh()
                    } catch (_: FamilyException) {
                        continue   // the next look may get through
                    }
                    val new = fresh?.members.orEmpty().filter { it.id !in before }
                    if (new.isNotEmpty() && families.invites.value.none { it.code == mine }) joined = new.map { it.name }
                }
            }
        }
        InviteScreen(role, invite, joined, flow.trouble, InviteActions(
            back = onBack,
            role = {
                flow.trouble = null
                role = it
                code = null
            },
            share = {
                settings.sentInvites = settings.sentInvites.intersect(open.map { o -> o.mark }.toSet()) + it.mark
                onOpen(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, invitation(family?.name.orEmpty(), it)), null))
            },
            again = {
                joined = emptyList()
                code = null
                make()
            },
            done = {
                if (!Warnings.allowed(context)) onAskToNotify()
                if (setUp != null) setUp.goOn() else onBack()
            },
        ), if (setUp == null) "Done" else "Carry on")
    }
    composable(FamilyRoutes.ACCOUNT) {
        val flow = lazyFlow.value
        val user by flow.families.account.user.collectAsStateWithLifecycle()
        val saved by flow.families.saved.collectAsStateWithLifecycle()
        var sheet by remember { mutableStateOf<Sure?>(null) }
        LifecycleResumeEffect(Unit) {
            flow.look()
            onPauseOrDispose {}
        }
        AccountScreen(user, flow.trouble.takeIf { sheet == null }, onBack, onSignOut = { sheet = Sure.SignOut }, onDelete = { sheet = Sure.Delete }, onRetry = flow::look)
        FamilySheets(sheet, saved.firstOrNull(), flow, confirmations) {
            sheet = null
            flow.trouble = null
            if (user == null && !flow.families.account.known) onBack()   // signed out, or deleted
        }
    }
    composable(FamilyRoutes.INSIGHTS) {
        val families = lazyFlow.value.families
        val saved by families.saved.collectAsStateWithLifecycle()
        val alerts by families.alerts.collectAsStateWithLifecycle()
        val family = saved.firstOrNull()?.takeIf { it.guarding }
        LifecycleResumeEffect(Unit) {
            lazyFlow.value.look()   // Android may have closed the app, and the alerts are only in memory
            onPauseOrDispose {}
        }
        if (family == null) {   // somebody removed this guardian just now
            LaunchedEffect(Unit) { home() }
            return@composable
        }
        val insights = remember(family, alerts, now) { Insights.of(family, alerts, now) }
        val notes = insights.notes
        val summary by produceState(Written(summariser?.known(notes)), notes, summariser) {
            value = Written(summariser?.known(notes))
            if (value.text != null || summariser == null || insights.thisWeek == 0) return@produceState
            value = Written(null, busy = true)
            value = Written(summariser.about(notes))
        }
        InsightsScreen(
            insights, summary.text, if (summary.text != null) Writer.Ai else if (summary.busy) Writer.Busy else Writer.Notes, onBack, onModel.takeUnless { smart },
        )
    }
    composable(FamilyRoutes.INSTANT) {
        val flow = lazyFlow.value
        val context = LocalContext.current
        val address by flow.feed.address.collectAsStateWithLifecycle()
        var installed by remember { mutableStateOf(Push.installed(context)) }
        val scope = rememberCoroutineScope()
        LifecycleResumeEffect(Unit) {
            installed = Push.installed(context)
            onPauseOrDispose {}
        }
        InstantScreen(installed, address != null && installed, BuildConfig.NTFY_URL, onBack, onGet = { if (Push.pages.none(context::open)) onOpen(Push.pages.last()) }) {
            Push.connect(context)
            scope.launch {
                val answer = withTimeoutOrNull(ANSWER_MS) { flow.feed.address.filterNotNull().first() }
                confirmations.show(if (answer != null) "Connected" else "ntfy didn’t answer. Open it once, then try again")
            }
        }
    }
}

/** "Yesterday at 14:32". */
private fun sent(alert: FamilyAlert, now: Long): String = ago(alert.at, now).let { if (it.endsWith("min") || it.endsWith("hr")) "$it ago" else it } + ", at ${Notice.of(alert).time}"

private data class Written(val text: String?, val busy: Boolean = false)

/** Tells two invitations apart, and is of no use to anybody who finds it. */
private val Invite.mark get() = code.hashCode().toString()

/** Signing in from the welcome page leads to the next step of setting up. */
internal const val AFTER_WELCOME = "after_welcome"

private const val ANSWER_MS = 10_000L
private const val LOOK_AGAIN_MS = 4_000L

@Composable
private fun FamilySheets(sheet: Sure?, family: Family?, flow: FamilyFlow, confirmations: Confirmations, onClose: () -> Unit) {
    val families = flow.families
    SheetHost(sheet, { it.title }, onClose, held = flow.busy) { current ->
        fun sure(done: String, work: suspend () -> Unit) = flow.start {
            work()
            onClose()
            confirmations.show(done)
        }
        when (current) {
            is Sure.Remove -> SureContent(removal(current.member), "Remove them", "Keep them", flow.busy, flow.trouble, { sure("${current.member.name} removed") { families.remove(current.member) } }, onClose)
            is Sure.Cancel -> SureContent(
                "Nobody can join with this code any more. You can make a new one at any time.", "Cancel the code", "Keep it", flow.busy, flow.trouble,
                { sure("The code is cancelled") { families.cancel(current.invite) } }, onClose,
            )
            is Sure.Leave -> SureContent(
                if (current.family.guarding && current.family.guardians.size == 1) "You’re the only guardian, so the family ends for everybody. Its alerts are deleted."
                else "It happens at once, and nobody has to agree. Your alerts are deleted from the server.",
                "Leave", "Stay", flow.busy, flow.trouble, { sure("You’ve left ${current.family.name}") { families.leave() } }, onClose,
            )
            is Sure.Settings -> SureContent(
                "${current.guardians.together()} can change text size, the simple home, how careful we are, and what we look at more closely. They can’t turn the checks off or see your messages. We tell you about every change.",
                "Let them help", "Not now", flow.busy, flow.trouble, { sure("Guardians can help now") { families.openSettings(true) } }, onClose, kind = ButtonKind.Primary,
            )
            is Sure.SignOut -> SureContent(
                if (family != null) "You stay in ${family.name}, but this phone sends no alerts and gets none until you sign in again."
                else "Your account stays, for when you want to come back.",
                "Sign out", "Stay signed in", flow.busy, flow.trouble, { sure("You’re signed out") { families.signOut() } }, onClose,
            )
            is Sure.Delete -> SureContent(
                "You leave your family, and your name, your alerts and your email address are deleted from our servers. You can’t undo it. The keyboard and the checks carry on as before.",
                "Delete it", "Keep it", flow.busy, flow.trouble, { sure("Your account is gone") { families.deleteAccount() } }, onClose,
            )
        }
    }
}
