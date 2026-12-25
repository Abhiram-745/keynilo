package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.R
import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.family.User
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.Avatar
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.IconChip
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

/** What a guardian sees, as Android shows it. The shortest honest answer to "what do they find out?". */
@Composable
fun AlertExample(name: String) = Box(
    Modifier.fillMaxWidth().background(SafetyColor.Hero, SafetyShape.Hero).padding(20.dp)
        .semantics(mergeDescendants = true) { contentDescription = "What a guardian sees:" },
) {
    Row(
        Modifier.fillMaxWidth().background(SafetyColor.Page, SafetyShape.Avatar).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Mascot(Modifier.height(44.dp), Mood.Careful, alive = false, whole = false)
        TwoLines(RiskKind.SCAM.title, "$name · 14:32", Modifier.weight(1f))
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
fun FamilyIntroScreen(user: User?, onBack: () -> Unit, onCreate: () -> Unit, onJoin: () -> Unit, onSignIn: () -> Unit, onSignOut: () -> Unit, onDelete: () -> Unit) =
    DetailPage("Family alerts", onBack, "A guardian gets a short note when a high-risk message reaches somebody in the family.") {
        Picture(R.drawable.art_alerts, 196.dp)
        Spacer(Modifier.height(20.dp))
        SafetyButton("Create a family", Modifier.fillMaxWidth(), icon = SafetyIcons.Plus, onClick = onCreate)
        Spacer(Modifier.height(12.dp))
        SafetyButton("I have an invitation", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Key, onClick = onJoin)
        if (user == null) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("I’m in a family already", onClick = onSignIn) }
            Spacer(Modifier.height(16.dp))
            Text("You sign in with Google or your email. This is the only part that needs an account. The keyboard and all the checks work without one.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
        }
        Spacer(Modifier.height(24.dp))
        AlertExample("Sam")
        Section("How it works")
        InfoRow(SafetyIcons.Key, "Everybody joins by choice", "A guardian sends an invitation. Whoever opens it decides for themselves whether to share alerts.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Lock, "Messages stay private", "Guardians never see what a message said, who sent it or which app it was in.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Swap, "Change your mind any time", "Switch alerts off or leave the family. You don’t have to ask anyone.")
        if (user != null) {
            Section("Your account", card = true)
            RowCard(rows = account(user.email, onSignOut, onDelete))
        }
    }

private fun account(email: String?, onSignOut: () -> Unit, onDelete: () -> Unit): List<@Composable () -> Unit> = listOf(
    { LinkRow("Sign out", email, onClick = onSignOut) },
    { LinkRow("Delete my account", "And everything the server knows about you", onClick = onDelete) },
)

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
        AlertExample("Sam")
        Section("What guardians do")
        InfoRow(SafetyIcons.Bell, "Get a short note", "When a high-risk message reaches somebody who agreed to that. It says what kind of risk, who and when.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Heart, "Ask how they are", "A calm call helps the most. The note doesn’t say what the message was, so let them tell you. And ask without a note too: we can miss things.")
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
        Picture(R.drawable.art_join, 176.dp)
        Spacer(Modifier.height(20.dp))
        AlertExample(name)
        Section("What they get")
        InfoRow(SafetyIcons.Bell, "The kind of risk, your name and the time", "Four kinds: a scam, a “keep this secret”, a threat or bullying, or a cry for help. At most one of each in ten minutes.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Clock, "How it adds up", "Their app counts the alerts of the last four weeks: how many, which kinds and at what time of day.")
        Section("What they never get")
        InfoRow(SafetyIcons.Lock, "The message", "Not a word of it, not who sent it, and not which app it was in. That stays on this phone.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Keyboard, "Anything you type", "Only messages that reach you count. What you write is never passed on.")
        Section("How it gets there")
        InfoRow(SafetyIcons.Send, "Through our server", "Supabase keeps your name, and each alert for 30 days. ${BuildConfig.NTFY_URL.substringAfter("//")} can carry the note too, and forgets it after 12 hours. Google may wake your guardians’ phones, but isn’t told why.")
        Section("You stay in charge")
        InfoRow(SafetyIcons.Swap, "Stop at any time", "Switch alerts off or leave, without asking. Guardians can see whether alerts are on.")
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
    val signOut: () -> Unit = {},
    val delete: () -> Unit = {},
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
            RowCard(rows = listOf { LinkRow("Sign in again", "Alerts still work. To change something, we need to know that it’s you.", onClick = actions.signIn) })
            Spacer(Modifier.height(12.dp))
        }
        Problem(trouble.takeUnless { signedOut && it == Trouble.SIGNED_OUT })
        if (family.guarding) {
            if (!mayNotify) {
                RowCard(rows = listOf { LinkRow("Notifications are off", "Android keeps alerts from you. Tap to allow them.", onClick = actions.notifications) })
                Spacer(Modifier.height(12.dp))
            }
            RowCard(rows = listOf { LinkRow("Family insights", "Patterns in the alerts, and what could help", onClick = actions.insights) })
            Spacer(Modifier.height(12.dp))
            if (rings) InfoRow(SafetyIcons.Bell, "Instant alerts are on", "Google wakes this phone, and never learns what for.")
            else RowCard(rows = listOf {
                LinkRow("Instant alerts", if (instant) "On, through the ntfy app" else "Off. We look every 15 minutes", onClick = actions.instant)
            })
            var all by rememberSaveable { mutableStateOf(false) }
            Section("Recent alerts", card = alerts.isEmpty(), link = if (alerts.size > FEW && !all) "See all" else null, onLink = { all = true })
            if (alerts.isEmpty()) NothingYet("All quiet", "When a high-risk message reaches somebody who shares alerts, you’ll see it here.", R.drawable.art_garden)
            else Rows(if (all) alerts else alerts.take(FEW), { it }) { FamilyAlertRow(it, now) }
            Spacer(Modifier.height(12.dp))
            Text("We can miss things, and we can be wrong. No alert doesn’t mean that all is well.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
        } else {
            RowCard(rows = buildList {
                add { SwitchRow("Share alerts", if (family.sharing) "Guardians hear about high-risk messages" else "Nobody is told anything", family.sharing, onChange = actions.share) }
                if (family.sharing && !smart) add { LinkRow("Get the smarter checker", "Without it, guardians hear about threats and cries for help, but not about scams", onClick = actions.model) }
                if (family.sharing) add { LinkRow("Send a test alert", "See whether it reaches your guardians", onClick = actions.test) }
            })
            Spacer(Modifier.height(12.dp))
            Text("They get the kind of risk, your name and the time, and see how the last four weeks went. Never the message, and never who sent it.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
        }

        Section("People")
        Rows(family.members, Member::id) { member ->
            val name = if (member.id == family.me) "${member.name} (you)" else member.name
            if (family.guarding && member.id != family.me) LinkRow(name, describe(member), leading = { Avatar(member.name, member.id) }) { actions.person(member) }
            else FaceRow(member, name)
        }
        if (family.guarding) {
            Spacer(Modifier.height(16.dp))
            SafetyButton("Invite somebody", Modifier.fillMaxWidth(), icon = SafetyIcons.Plus, onClick = actions.invite)
            if (invites.isNotEmpty()) {
                Section("Open codes", card = true)
                RowCard(rows = invites.map { invite -> { LinkRow(invite.spoken, "For one ${invite.role.id}, until ${day(invite.until)}") { actions.code(invite) } } })
            }
        }

        Section("Your account", card = true)
        RowCard(rows = listOf<@Composable () -> Unit> {
            LinkRow("Leave this family", if (family.guarding && family.guardians.size == 1) "It ends, because you’re the only guardian" else "At once, and nobody has to agree", onClick = actions.leave)
        } + account(email, actions.signOut, actions.delete))
    }

/** So that the people of a family stay within reach after a busy month. */
private const val FEW = 5

private fun describe(member: Member) = if (member.role == Role.GUARDIAN) "Guardian" else if (member.shares) "Shares alerts" else "Doesn’t share alerts"

/** A row about somebody that leads nowhere. */
@Composable
private fun FaceRow(member: Member, name: String) = Row(
    Modifier.fillMaxWidth().padding(vertical = SafetySpace.row).semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Avatar(member.name, member.id)
    TwoLines(name, describe(member), Modifier.weight(1f))
}

@Composable
private fun FamilyAlertRow(alert: FamilyAlert, now: Long) = InfoRow(icon(alert.kind), alert.kind.title, "${alert.name} · ${ago(alert.at, now)}")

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
    DetailPage("Instant alerts", onBack, "By itself, this app looks for alerts about every 15 minutes. With the free ntfy app, they arrive straight away.") {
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
