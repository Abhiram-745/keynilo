package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Focus
import app.safetykeyboard.family.SharedSettings
import app.safetykeyboard.ui.components.FoldRow
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.R
import app.safetykeyboard.data.Person
import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.FamilyNotes
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.family.User
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.ui.art.AdviceIcon
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.Avatar
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.StepRow
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.rememberEntrance

/** The top of a guardian's phone with an alert on it, as Android shows one. The shortest honest answer to "what do they find out?". */
@Composable
internal fun GuardianPhone(name: String) {
    val drop = rememberEntrance(260)
    val case = if (SafetyColor.Page.luminance() < .5f) SafetyColor.Edge else SafetyColor.OnBright
    Box(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "What a guardian sees: ${FamilyNotes.about(RiskKind.SCAM, name)}. At 14:32" }
            // The phone goes on below, out of the picture.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - 44.dp.toPx(), size.height), blendMode = BlendMode.DstIn)
            },
        Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 340.dp).fillMaxWidth().background(case, RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp)).padding(start = 7.dp, top = 7.dp, end = 7.dp)
                .background(SafetyColor.Green, RoundedCornerShape(topStart = 37.dp, topEnd = 37.dp)).padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.padding(top = 12.dp).size(12.dp).background(SafetyColor.OnBright, CircleShape))
            Text("Friday 14 March", Modifier.padding(top = 18.dp), style = SafetyType.titleSmall, color = SafetyColor.Forest)
            DisplayText("14:32", style = SafetyType.displayLarge, color = SafetyColor.Forest)
            Row(
                Modifier.padding(top = 18.dp, bottom = 56.dp).graphicsLayer {
                    alpha = (drop.value * 2).coerceIn(0f, 1f)
                    translationY = (drop.value - 1f) * 28.dp.toPx()
                }.fillMaxWidth().background(SafetyColor.White, RoundedCornerShape(24.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(28.dp).background(SafetyColor.Forest, CircleShape), Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_shield_check), null, Modifier.size(16.dp), SafetyColor.Green)
                }
                Column(Modifier.weight(1f)) {
                    Text("Kaution · now", style = SafetyType.bodySmall, color = SafetyColor.Forest)
                    Text(FamilyNotes.about(RiskKind.SCAM, name), style = SafetyType.titleSmall, color = SafetyColor.OnBright)
                    Text("At 14:32. Tap to see what you can do.", style = SafetyType.bodySmall, color = SafetyColor.OnBright)
                }
            }
        }
    }
}

/** Something went wrong, in words, right above the button that tries again. */
@Composable
internal fun Problem(trouble: Trouble?) {
    if (trouble != null) Text(
        trouble.words, Modifier.fillMaxWidth().padding(bottom = 12.dp).background(SafetyColor.Warn, SafetyShape.Field).padding(horizontal = 16.dp, vertical = 12.dp),
        style = SafetyType.bodySmall, color = SafetyColor.Title,
    )
}

/** For somebody who is in no family. Nothing has been started yet, and no account is needed to read this. */
@Composable
fun FamilyIntroScreen(user: User?, onBack: () -> Unit, onCreate: () -> Unit, onJoin: () -> Unit, onSignIn: () -> Unit, onAccount: () -> Unit = {}) =
    DetailPage("Family alerts", onBack, "Know when a risky message reaches your family.") {
        Picture(Actor.Alerts, 196.dp)
        Spacer(Modifier.height(20.dp))
        SafetyButton("Set up my family", Modifier.fillMaxWidth(), icon = SafetyIcons.Plus, onClick = onCreate)
        Spacer(Modifier.height(12.dp))
        SafetyButton("I have an invitation", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Key, onClick = onJoin)
        if (user == null) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("I’m in a family already", onClick = onSignIn) }
            Spacer(Modifier.height(16.dp))
        }
        Section("What a guardian sees", card = true)
        GuardianPhone("Sam")
        Section("How it works")
        InfoRow(SafetyIcons.Key, "Everybody joins by choice", "Everyone decides for themselves whether to share alerts.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Lock, "Messages stay private", "Guardians never see the message or who sent it.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Swap, "Change your mind any time", "Switch alerts off, or leave.")
        if (user != null) {
            Section("Your account", card = true)
            RowCard(rows = listOf { LinkRow("Account", user.email, onClick = onAccount) })
        }
    }

/** Whoever signed in, with or without a family. [user] is null while we look. */
@Composable
fun AccountScreen(user: User?, trouble: Trouble?, onBack: () -> Unit, onSignOut: () -> Unit, onDelete: () -> Unit, onRetry: () -> Unit) = DetailPage("Account", onBack, user?.email) {
    if (user == null) {
        if (trouble == null) Text("Looking up your account…", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
        else {
            Problem(trouble)
            SafetyButton("Try again", Modifier.fillMaxWidth(), icon = SafetyIcons.Refresh, onClick = onRetry)
        }
        return@DetailPage
    }
    RowCard(rows = listOf(
        { LinkRow("Sign out", "Your account stays", onClick = onSignOut) },
        { LinkRow("Delete my account", "It can’t be undone", onClick = onDelete) },
    ))
    Spacer(Modifier.height(12.dp))
    Text("Clerk keeps your email address, and your name and picture if you came with Google. Your messages and the people you trust are only on this phone.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

/** The question that matters: may guardians be told? Asked before anything is, and again when somebody turns it on later. */
@Composable
fun FamilyConsentScreen(
    family: String,
    guardians: List<String>,
    name: String,
    role: Role,
    joining: Boolean,
    busy: Boolean,
    trouble: Trouble?,
    onBack: () -> Unit,
    onAnswer: (share: Boolean) -> Unit,
) = if (role == Role.GUARDIAN) {
    DetailPage("Join $family?", onBack, "${guardians.together()} invited you to be a guardian.") {
        GuardianPhone("Sam")
        Section("What guardians do")
        InfoRow(SafetyIcons.Bell, "Get a short note", "It says what kind of risk, who and when. Only for people who agreed.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Heart, "Ask how they are", "A calm call helps the most. Ask without a note too: we can miss things.")
        Divider(picture = true)
        InfoRow(SafetyIcons.People, "Look after the family", "Invite people, and remove them. The others see your name.")
        Spacer(Modifier.height(24.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Join as a guardian", Modifier.fillMaxWidth(), enabled = !busy) { onAnswer(false) }
    }
} else {
    DetailPage(
        if (joining) "Join $family?" else "Turn on alerts?", onBack,
        "${guardians.together()} would like to know when a high-risk message reaches this phone. It’s up to you.",
    ) {
        Section(if (guardians.size == 1) "What ${guardians.first()} sees" else "What they see", card = true)
        GuardianPhone(name)
        Text(
            "The kind of risk, your name and the time. There are four kinds: a scam, a “keep this secret”, a threat or bullying, and a cry for help. They hear about each kind at most once in ten minutes. Their app also counts the last four weeks: how many, which kinds and at what time of day.",
            style = SafetyType.bodySmall, color = SafetyColor.Grey,
        )
        Section("What they never see")
        InfoRow(SafetyIcons.Lock, "What the message said", "Or who sent it, or which app it was in.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Keyboard, "Anything you type", "Only messages that reach you count.")
        Section("You stay in charge")
        InfoRow(SafetyIcons.Swap, "Stop at any time", "Switch alerts off or leave, without asking. Guardians can see whether alerts are on.")
        Spacer(Modifier.height(20.dp))
        Text(
            "Alerts go through our server. Supabase keeps your name, and each alert for 30 days. ${BuildConfig.NTFY_URL.substringAfter("//")} can carry the note too, and forgets it after 12 hours. Google may wake your guardians’ phones, but isn’t told why.",
            style = SafetyType.bodySmall, color = SafetyColor.Grey,
        )
        Spacer(Modifier.height(24.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else if (joining) "Join and share alerts" else "Share alerts", Modifier.fillMaxWidth(), enabled = !busy) { onAnswer(true) }
        Spacer(Modifier.height(12.dp))
        SafetyButton(if (joining) "Join without alerts" else "Not now", Modifier.fillMaxWidth(), ButtonKind.Secondary, enabled = !busy) { onAnswer(false) }
    }
}

/** "Priya", "Priya and Dev", "Priya, Dev and Mum". */
internal fun List<String>.together(): String = when (size) {
    0 -> "Your guardian"
    1 -> first()
    else -> dropLast(1).joinToString() + " and " + last()
}

class FamilyActions(
    val back: () -> Unit = {},
    val share: (Boolean) -> Unit = {},
    val model: () -> Unit = {},
    val test: () -> Unit = {},
    val invite: () -> Unit = {},
    val code: (Invite) -> Unit = {},
    val person: (Member) -> Unit = {},
    val instant: () -> Unit = {},
    val insights: () -> Unit = {},
    val notifications: () -> Unit = {},
    val signIn: () -> Unit = {},
    val leave: () -> Unit = {},
    val account: () -> Unit = {},
    val alert: (FamilyAlert) -> Unit = {},
    val settings: (Boolean) -> Unit = {},
)

/**
 * The family. Guardians see what came in and look after the list. Members have the one switch that matters.
 * [smart] is false on a phone where only the rules are checking.
 */
@Composable
fun FamilyScreen(
    family: Family, alerts: List<FamilyAlert>, email: String?, now: Long, instant: Boolean, mayNotify: Boolean, trouble: Trouble?, actions: FamilyActions, smart: Boolean = true, invites: List<Invite> = emptyList(), rings: Boolean = false, signedOut: Boolean = false,
) =
    DetailPage(family.name, actions.back, if (family.guarding) "You’re a guardian here." else "${family.guardians.map { it.name }.together()} ${if (family.guardians.size == 1) "is your guardian" else "are your guardians"}.") {
        if (signedOut) {
            RowCard(rows = listOf { LinkRow("Sign in again", "Alerts still work", onClick = actions.signIn) })
            Spacer(Modifier.height(12.dp))
        }
        Problem(trouble.takeUnless { signedOut && it == Trouble.SIGNED_OUT })
        if (family.guarding) {
            if (!mayNotify) {
                RowCard(rows = listOf { LinkRow("Notifications are off", "Tap to allow alerts", onClick = actions.notifications) })
                Spacer(Modifier.height(12.dp))
            }
            People(family, alerts, now, invites, actions)
            var all by rememberSaveable { mutableStateOf(false) }
            Section("Recent alerts", card = alerts.isEmpty(), link = if (alerts.size > FEW && !all) "See all" else null, onLink = { all = true })
            if (alerts.isEmpty()) NothingYet("All quiet", "When a high-risk message reaches somebody who shares alerts, you’ll see it here.", Actor.Garden)
            else Rows(if (all) alerts else alerts.take(FEW), { it }) { FamilyAlertRow(it, now) { actions.alert(it) } }
            Spacer(Modifier.height(12.dp))
            Text("We can miss things, and we can be wrong. No alert doesn’t mean that all is well.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
            Spacer(Modifier.height(20.dp))
            RowCard(rows = listOf(
                { LinkRow("Family insights", "What the alerts have in common", onClick = actions.insights) },
                {
                    if (rings) InfoRow(SafetyIcons.Bell, "Instant alerts are on", "Google wakes this phone, and never learns what for.")
                    else LinkRow("Instant alerts", if (instant) "On, through the ntfy app" else "Off. We look every 15 minutes", onClick = actions.instant)
                },
            ))
        } else {
            RowCard(rows = buildList {
                add { SwitchRow("Share alerts", if (family.sharing) "Guardians hear about risky messages" else "Nobody is told anything", family.sharing, onChange = actions.share) }
                if (family.sharing && !smart) add { LinkRow("Get the AI checker", "Without it, guardians hear about threats and cries for help, but not about scams", onClick = actions.model) }
                if (family.sharing) add { LinkRow("Send a test alert", "See if it reaches them", onClick = actions.test) }
            })
            Spacer(Modifier.height(12.dp))
            RowCard(rows = listOf {
                val mine = family.mine
                SwitchRow(
                    "Let guardians help with settings",
                    if (mine?.settings == null) "Text size and how careful we are" else if (mine.changedBy != null) "Last changed by ${mine.changedBy}" else "You’re told about every change",
                    mine?.settings != null, onChange = actions.settings,
                )
            })
            Spacer(Modifier.height(12.dp))
            Text("They get the kind of risk, your name and the time, and see how the last four weeks went. Never the message, and never who sent it.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
            Section("People")
            Rows(family.members, Member::id) { FaceRow(it, it.called(family), describe(it)) }
        }

        Section("Your account", card = true)
        RowCard(rows = listOf({
            LinkRow("Leave this family", if (family.guarding && family.guardians.size == 1) "It ends, because you’re the only guardian" else "At once, and nobody has to agree", onClick = actions.leave)
        }, { LinkRow("Account", email ?: "Sign out or delete it", onClick = actions.account) }))
    }

/** So that the people of a family stay within reach after a busy month. */
private const val FEW = 5

private fun Member.called(family: Family) = if (id == family.me) "$name (you)" else name

private fun describe(member: Member) = if (member.role == Role.GUARDIAN) "Guardian" else if (member.shares) "Shares alerts" else "Doesn’t share alerts"

/** The last alert about somebody, if this phone knows of one. */
internal fun howIs(member: Member, family: Family, alerts: List<FamilyAlert>, now: Long): String {
    val last = alerts.filter { it.isAbout(member, family) && it.kind != RiskKind.TEST }.maxByOrNull { it.at } ?: return describe(member)
    return "Last alert: " + ago(last.at, now).let { if (it.endsWith("min") || it.endsWith("hr")) "$it ago" else it }
}

/** The guardians' page is about people, so it begins with them, and with how it went for each one. */
@Composable
private fun People(family: Family, alerts: List<FamilyAlert>, now: Long, invites: List<Invite>, actions: FamilyActions) {
    Rows(family.members.sortedBy { it.role == Role.GUARDIAN }, Member::id) { member ->
        val how = if (member.role == Role.MEMBER && member.shares && alerts.none { it.isAbout(member, family) && it.kind != RiskKind.TEST }) "No alerts in 30 days" else howIs(member, family, alerts, now)
        if (member.id == family.me) FaceRow(member, member.called(family), how)
        else LinkRow(member.name, how, leading = { Avatar(member.name, member.id) }) { actions.person(member) }
    }
    if (family.members.size == 1) {
        // Nothing can happen here before somebody else is in it.
        Spacer(Modifier.height(16.dp))
        SafetyButton("Invite somebody", Modifier.fillMaxWidth(), icon = SafetyIcons.Plus, onClick = actions.invite)
    } else {
        Divider(picture = true)
        LinkRow("Invite somebody", null, leading = {
            Box(Modifier.size(48.dp).background(SafetyColor.Card, SafetyShape.Avatar), Alignment.Center) { Icon(SafetyIcons.Plus, null, Modifier.size(22.dp), SafetyColor.Title) }
        }, onClick = actions.invite)
    }
    if (invites.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        RowCard(rows = invites.map { invite -> { LinkRow(invite.spoken, "Open invitation for one ${invite.role.id}, until ${day(invite.until)}") { actions.code(invite) } } })
    }
}

/** Older alerts don't say whose they are. A name is only good enough when nobody else has it. */
internal fun FamilyAlert.isAbout(who: Member, family: Family) = if (member != null) member == who.id else name == who.name && family.members.count { it.name == name } == 1

class MemberActions(
    val back: () -> Unit = {},
    val call: (Person) -> Unit = {},
    val text: (Person) -> Unit = {},
    val add: () -> Unit = {},
    val alert: (FamilyAlert) -> Unit = {},
    val remove: () -> Unit = {},
    /** Changes one setting on their phone. */
    val set: ((SharedSettings) -> SharedSettings) -> Unit = {},
)

/** For a guardian: one person, how to reach them, and what came in lately. [who] is them on this phone's own list of people. */
@Composable
fun MemberScreen(member: Member, alerts: List<FamilyAlert>, who: Person?, now: Long, actions: MemberActions, trouble: Trouble? = null) = DetailPage(member.name, actions.back, describe(member)) {
    Problem(trouble)
    if (who != null) {
        SafetyButton("Call ${member.name}", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone) { actions.call(who) }
        Spacer(Modifier.height(12.dp))
        SafetyButton("Text ${member.name}", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Chat) { actions.text(who) }
    } else SafetyButton("Add ${member.name}’s number", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone, onClick = actions.add)
    if (member.role == Role.MEMBER) {
        Section("Recent alerts", card = alerts.isEmpty())
        when {
            alerts.isNotEmpty() -> Rows(alerts.take(FEW), { it }) { FamilyAlertRow(it, now) { actions.alert(it) } }
            member.shares -> NothingYet("All quiet", "No alerts in 30 days.", Actor.Garden)
            else -> RowCard(rows = listOf { InfoRow(SafetyIcons.Bell, "Alerts are off", "Only ${member.name} can switch them on, on their own phone.") })
        }
        Section("Settings on their phone", card = true)
        val now = member.settings
        if (now == null) RowCard(rows = listOf {
            FoldRow("Ask ${member.name} first", "They decide", leading = { SpotIcon(Spot.Device, size = 44.dp) }) {
                Text("On their phone: open Kaution, tap the family, then switch on “Let guardians help with settings”.", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
            }
        }) else {
            RowCard(rows = listOf(
                { SwitchRow("Larger text", "Easier to read", now.largerText) { on -> actions.set { it.copy(largerText = on) } } },
                { SwitchRow("Simple home", "Fewer, bigger buttons", now.simpleHome) { on -> actions.set { it.copy(simpleHome = on) } } },
                { SwitchRow("Watch for ${Focus.MONEY.title.lowercase()}", Focus.MONEY.about, now.money) { on -> actions.set { it.copy(money = on) } } },
                { SwitchRow("Watch for ${Focus.STRANGERS.title.lowercase()}", Focus.STRANGERS.about, now.strangers) { on -> actions.set { it.copy(strangers = on) } } },
            ))
            Section("How careful?", card = true)
            SegmentedControl(Carefulness.entries.map { it to it.label }, now.careful) { level -> actions.set { it.copy(careful = level) } }
            Spacer(Modifier.height(12.dp))
            Text("It can take an hour, or until they open Kaution. They’re told what changed.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
        }
    }
    Spacer(Modifier.height(24.dp))
    Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Remove from the family", onClick = actions.remove) }
}

/** A row about somebody that leads nowhere. */
@Composable
private fun FaceRow(member: Member, name: String, text: String) = Row(
    Modifier.fillMaxWidth().padding(vertical = SafetySpace.row).semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Avatar(member.name, member.id)
    TwoLines(name, text, Modifier.weight(1f))
}

@Composable
private fun FamilyAlertRow(alert: FamilyAlert, now: Long, onOpen: () -> Unit) = LinkRow(about(alert), ago(alert.at, now), leading = { AdviceIcon(icon(alert.kind)) }, onClick = onOpen)

internal fun about(alert: FamilyAlert) = FamilyNotes.about(alert.kind, alert.name)

internal fun icon(kind: RiskKind): ImageVector = when (kind) {
    RiskKind.SCAM -> SafetyIcons.Key
    RiskKind.SECRECY -> SafetyIcons.Lock
    RiskKind.THREAT -> SafetyIcons.ChatMinus
    RiskKind.DISTRESS -> SafetyIcons.Heart
    RiskKind.TEST -> SafetyIcons.Check
}

/** How alerts get from "within a quarter of an hour" to "now". */
@Composable
fun InstantScreen(installed: Boolean, connected: Boolean, server: String, onBack: () -> Unit, onGet: () -> Unit, onConnect: () -> Unit) =
    DetailPage("Instant alerts", onBack, "Alerts can take 15 minutes. With the free ntfy app, they come straight away.") {
        if (connected) {
            RowCard(rows = listOf { InfoRow(SafetyIcons.Check, "Connected", "Alerts arrive the moment they are sent.") })
            Section("If they stop coming")
            StepRow(1, "Open the ntfy app", "It has to stay installed, and Android has to let it run in the background.")
            StepRow(2, "Connect again", "That does no harm if everything is fine.")
            Spacer(Modifier.height(16.dp))
            SafetyButton("Connect again", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Refresh, onClick = onConnect)
        } else {
            StepRow(1, "Get the ntfy app", if (installed) "It’s on this phone already." else "It’s free, open source, and needs no account.")
            if (!installed) SafetyButton("Get ntfy", Modifier.fillMaxWidth().padding(vertical = 8.dp), icon = SafetyIcons.Download, onClick = onGet)
            StepRow(2, "Open it once", "If it asks to run in the background, say yes. That is what makes alerts instant.")
            if (server != DEFAULT_NTFY) StepRow(3, "Set its server", "In ntfy, go to Settings, then Default server, and type $server.")
            StepRow(if (server != DEFAULT_NTFY) 4 else 3, "Come back here and connect", "You don’t need to add anything in ntfy yourself.")
            Spacer(Modifier.height(16.dp))
            SafetyButton("Connect", Modifier.fillMaxWidth(), if (installed) ButtonKind.Primary else ButtonKind.Secondary, enabled = installed, onClick = onConnect)
        }
        Spacer(Modifier.height(20.dp))
        Text("ntfy carries the same three things as every alert: the kind of risk, the name and the time.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
    }

internal const val DEFAULT_NTFY = "https://ntfy.sh"

/** The page is there before the family is. */
@Composable
fun FamilyWaitScreen(trouble: Trouble?, onBack: () -> Unit, onRetry: () -> Unit) = DetailPage("Family alerts", onBack) {
    if (trouble == null) Text("Looking for your family…", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    else {
        Problem(trouble)
        SafetyButton("Try again", Modifier.fillMaxWidth(), icon = SafetyIcons.Refresh, onClick = onRetry)
    }
}
