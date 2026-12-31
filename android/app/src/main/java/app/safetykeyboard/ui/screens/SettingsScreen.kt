package app.safetykeyboard.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.ui.platform.LocalContext
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.data.Audience
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Focus
import app.safetykeyboard.listen.ChatApp
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.model.PhoneModel
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyType

class SettingsActions(
    val carefulness: (Carefulness) -> Unit = {},
    val keyboardWarnings: (Boolean) -> Unit = {},
    val checkNotifications: (Boolean) -> Unit = {},
    val apps: () -> Unit = {},
    val example: () -> Unit = {},
    val setup: () -> Unit = {},
    val model: () -> Unit = {},
    val vision: () -> Unit = {},
    val appearance: (Appearance) -> Unit = {},
    val largerText: (Boolean) -> Unit = {},
    val audience: (Audience) -> Unit = {},
    val privacy: () -> Unit = {},
    val clearHistory: () -> Unit = {},
    val checking: () -> Unit = {},
    val typing: () -> Unit = {},
    val look: () -> Unit = {},
    val suggestWords: (Boolean) -> Unit = {},
    val fixTypos: (Boolean) -> Unit = {},
    val glideTyping: (Boolean) -> Unit = {},
    val learnWords: (Boolean) -> Unit = {},
    val clearWords: () -> Unit = {},
    val island: () -> Unit = {},
    val connect: () -> Unit = {},
    val keep: () -> Unit = {},
    val account: () -> Unit = {},
    val simpleHome: (Boolean) -> Unit = {},
    val web: () -> Unit = {},
    val people: () -> Unit = {},
    val age: () -> Unit = {},
    val closer: (Focus, Boolean) -> Unit = { _, _ -> },
    val readAloud: (Boolean) -> Unit = {},
    val family: () -> Unit = {},
)

/**
 * 10. The two switches that matter, and everything else one tap away under a plain name. Whoever has the simple home sees only what
 * they may want themselves, until they ask for the rest. [account] says who is signed in, or is null in a build
 * without accounts, and [family] is there for a guardian, who can change settings for the others.
 */
@Composable
fun SettingsScreen(choices: Settings.Snapshot, setup: SetupStatus, actions: SettingsActions, onBack: () -> Unit, mayStop: Boolean = false, account: String? = null, family: String? = null) =
    DetailPage("Settings", onBack) {
        val stops = mayStop && choices.checkIncoming && setup.notifications
        if (!setup.done || stops) {
            RowCard(rows = buildList {
                if (!setup.done) add { Place("Finish setting up", "${listOf(setup.keyboardOn, setup.keyboardChosen, setup.notifications).count { it }} of 3 steps done", Spot.Device, actions.setup) }
                if (stops) add { Place("Keep it running", "Your phone may stop Kaution", Spot.Clock, actions.keep) }
            })
            Spacer(Modifier.height(16.dp))
        }
        var all by rememberSaveable { mutableStateOf(false) }
        val short = choices.simpleHome && !all
        val working = choices.checkOutgoing && setup.keyboardChosen && choices.checkIncoming && setup.notifications
        // Nobody should switch the checks off by accident. Once one is off, its switch has to be easy to find.
        if (!short || !working) RowCard(rows = listOf(
            // A switch must not say "on" while Android's own switch for it is still off.
            { SwitchRow("Keyboard warnings", "While you type", choices.checkOutgoing && setup.keyboardChosen, onChange = actions.keyboardWarnings) },
            { SwitchRow("Check notifications", "Chats and emails you get", choices.checkIncoming && setup.notifications, onChange = actions.checkNotifications) },
        ))
        if (!short || !working) Spacer(Modifier.height(16.dp))
        if (short) {
            RowCard(rows = buildList {
                add { SwitchRow("Larger text", "Easier to read", choices.largerText, onChange = actions.largerText) }
                add { Place("Who uses this phone", choices.audience.label, Spot.People, actions.age) }
                if (account != null) add { Place("Account", account, Spot.Key, actions.account) }
            })
            Spacer(Modifier.height(16.dp))
            SafetyButton("All settings", Modifier.fillMaxWidth(), ButtonKind.Secondary) { all = true }
            return@DetailPage
        }
        RowCard(rows = buildList {
            if (family != null) add { Place(family, "Settings for each person", Spot.People, actions.family) }
            if (account != null) add { Place("Account", account, Spot.Key, actions.account) }
            add { Place("Who uses this phone", choices.audience.label, Spot.Support, actions.age) }
            add { Place("Message checks", "Apps and how careful", Spot.Shield, actions.checking) }
            add {
                val on = listOf(choices.checkLinks && setup.links, choices.checkPages && setup.pages).count { it }
                Place("Websites and pop-ups", when (on) { 2 -> "On"; 1 -> "Partly on"; else -> "Stops scam websites" }, Spot.Pause, actions.web)
            }
            add { Place("Keyboard", "Suggestions and swiping", Spot.Words, actions.typing) }
            add { Place("Text and colours", "Larger text, simple home", Spot.Saved, actions.look) }
            add { Place("Island and widgets", "Outside the app", Spot.Device, actions.connect) }
            add { Place("Your privacy", "What stays on this phone", Spot.Lock, actions.privacy) }
        })
    }

@Composable
private fun Place(title: String, about: String, spot: Spot, onClick: () -> Unit) =
    LinkRow(title, about, leading = { SpotIcon(spot, size = 40.dp, delayMs = 70) }, onClick = onClick)

/** 10a */
@Composable
fun CheckingScreen(
    choices: Settings.Snapshot,
    setup: SetupStatus,
    appCount: Int,
    model: ModelState,
    actions: SettingsActions,
    onBack: () -> Unit,
    offline: Boolean = false,
    vision: ModelState = ModelState.Unsupported,
) = DetailPage("Message checks", onBack) {
    RowCard(rows = buildList {
        val scope = when {
            choices.checkAllMessages && choices.skippedApps.isEmpty() -> "All messages & emails"
            choices.checkAllMessages -> "All except ${choices.skippedApps.size} skipped"
            appCount == 1 -> "1 app"
            else -> "$appCount apps"
        }
        add { Place("Apps to check", scope, Spot.Mail, actions.apps) }
        if (model !is ModelState.Unsupported) add { Place("Smarter AI checker", describe(model, offline, PhoneModel.of(LocalContext.current).bytes), Spot.Download, actions.model) }
        if (vision !is ModelState.Unsupported) add { Place("Screenshot reader", describe(vision, offline, visionBytes), Spot.Device, actions.vision) }
        if (choices.checkIncoming && setup.notifications) add { Place("Keep it running", "When the app is closed", Spot.Clock, actions.keep) }
    })
    Section("How careful should we be?", card = true)
    SegmentedControl(Carefulness.entries.map { it to it.label }, choices.carefulness, onSelect = actions.carefulness)
    Spacer(Modifier.height(12.dp))
    Crossfade(choices.carefulness, animationSpec = tween(200), label = "careful") { Text(it.help, style = SafetyType.bodySmall, color = SafetyColor.Grey) }

    Spacer(Modifier.height(24.dp))
    RowCard(rows = listOf(
        { Place("See an example warning", "Try it out", Spot.Shield, actions.example) },
        { Place("Delete alert history", "All saved alerts", Spot.Delete, actions.clearHistory) },
    ))
    Spacer(Modifier.height(12.dp))
    Text("Warnings work best on messages in English.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

/** 10b */
@Composable
fun TypingScreen(choices: Settings.Snapshot, learned: Int, actions: SettingsActions, onBack: () -> Unit) = DetailPage("Keyboard", onBack) {
    RowCard(rows = listOf(
        { SwitchRow("Word suggestions", "Three words above the keys", choices.suggestWords, onChange = actions.suggestWords) },
        { SwitchRow("Fix typing slips", "Delete takes one back", choices.fixTypos, onChange = actions.fixTypos) },
        { SwitchRow("Swipe typing", "Slide across the letters", choices.glideTyping, onChange = actions.glideTyping) },
        { SwitchRow("Learn new words", "They stay on this phone", choices.learnWords, onChange = actions.learnWords) },
        { Place("Clear learned words", if (learned == 0) "None yet" else if (learned == 1) "1 word" else "$learned words", Spot.Delete, actions.clearWords) },
    ))
}

/** 10c */
@Composable
fun LookScreen(choices: Settings.Snapshot, actions: SettingsActions, onBack: () -> Unit) = DetailPage("Text and colours", onBack) {
    SegmentedControl(Appearance.entries.map { it to it.label }, choices.appearance, onSelect = actions.appearance)
    Spacer(Modifier.height(16.dp))
    RowCard(rows = listOf(
        { SwitchRow("Larger text", "Easier to read", choices.largerText, onChange = actions.largerText) },
        { SwitchRow("Simple home", "Fewer, bigger buttons", choices.simpleHome, onChange = actions.simpleHome) },
    ))
}

/** 10f. What depends on somebody's age, in one place. The switches follow the age until one is flipped. */
@Composable
fun AgeScreen(choices: Settings.Snapshot, actions: SettingsActions, onBack: () -> Unit) = DetailPage("Who uses this phone?", onBack) {
    SegmentedControl(Audience.entries.map { it to it.label }, choices.audience, onSelect = actions.audience)
    Spacer(Modifier.height(12.dp))
    Crossfade(choices.audience, animationSpec = tween(200), label = "age") { Text(it.help, style = SafetyType.bodyLarge, color = SafetyColor.Grey) }
    Section("Look more closely at", card = true)
    RowCard(rows = Focus.entries.sortedByDescending { it in choices.audience.closer }.map { focus ->
        { SwitchRow(focus.title, focus.about, focus in choices.closer) { actions.closer(focus, it) } }
    })
    Section("Made easier", card = true)
    RowCard(rows = listOf(
        { SwitchRow("Read alerts to me", "A button on each alert", choices.readAloud, onChange = actions.readAloud) },
        { SwitchRow("Larger text", "Easier to read", choices.largerText, onChange = actions.largerText) },
    ))
    Spacer(Modifier.height(12.dp))
    Text("Their age stays on this phone.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

internal val Focus.title get() = when (this) {
    Focus.MONEY -> "Money scams"
    Focus.STRANGERS -> "Strangers"
}

internal val Focus.about get() = when (this) {
    Focus.MONEY -> "Fake banks, pensions, callers"
    Focus.STRANGERS -> "Private photos, secrets, meeting up"
}

/** Somebody of fifteen and of eighty are tricked in other ways, and have other people to turn to. The answer stays on this phone. */
@Composable
internal fun AudienceChoice(chosen: Audience, onChoose: (Audience) -> Unit) {
    Text("Who uses this phone?", style = SafetyType.titleSmall, color = SafetyColor.Title)
    Spacer(Modifier.height(8.dp))
    SegmentedControl(Audience.entries.map { it to it.label }, chosen, onSelect = onChoose)
    Spacer(Modifier.height(8.dp))
    Text(chosen.help, style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

private const val visionBytes = app.safetykeyboard.BuildConfig.VISION_MODEL_BYTES + app.safetykeyboard.BuildConfig.VISION_MMPROJ_BYTES

private fun describe(model: ModelState, offline: Boolean, total: Long) = when (model) {
    is ModelState.Ready -> "Ready, on this phone"
    is ModelState.Downloading -> "Downloading, ${model.percent(total)}% done"
    is ModelState.Verifying -> "Nearly done"
    is ModelState.Waiting -> if (offline) "Waiting, because you’re offline" else if (model.wifiOnly) "Waiting for Wi‑Fi" else "Waiting for a connection"
    is ModelState.Paused -> "Paused, ${model.percent(total)}% done"
    is ModelState.Failed -> "The download stopped. Tap to try again"
    else -> "Not downloaded yet"
}

/** Which apps to check: all message/email/social apps automatically (with optional skips), or only chosen apps. */
@Composable
fun AppsContent(
    apps: List<ChatApp>,
    chosen: Set<String>,
    button: String,
    allMessages: Boolean = false,
    skipped: Set<String> = emptySet(),
    onAllMessages: (Boolean) -> Unit = {},
    onSkipped: (Set<String>) -> Unit = {},
    onSave: (Set<String>) -> Unit,
) {
    var watchAll by rememberSaveable { mutableStateOf(allMessages) }
    var picked by rememberSaveable { mutableStateOf(chosen.toList()) }
    var skip by rememberSaveable { mutableStateOf(skipped.toList()) }
    SwitchRow("All messages & emails", "Every chat and email app", watchAll) {
        watchAll = it
        onAllMessages(it)
    }
    Spacer(Modifier.height(12.dp))
    if (watchAll) {
        Text(
            "Turn an app off to skip it.",
            style = SafetyType.bodyLarge, color = SafetyColor.Grey,
        )
        if (apps.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            apps.forEachIndexed { i, app ->
                SwitchRow(app.name, null, app.id !in skip) { on ->
                    val next = if (on) skip - app.id else skip + app.id
                    skip = next
                    onSkipped(next.toSet())
                }
                if (i < apps.lastIndex) Divider()
            }
        }
    } else if (apps.isEmpty()) {
        Text("We couldn’t find a chat or email app that we know. Install one, then turn on All messages & emails above.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    } else {
        Text("Choose the apps to check. For email, we only see the preview in the notification.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
        Spacer(Modifier.height(8.dp))
        apps.forEachIndexed { i, app ->
            SwitchRow(app.name, null, app.id in picked) { picked = if (it) picked + app.id else picked - app.id }
            if (i < apps.lastIndex) Divider()
        }
    }
    Spacer(Modifier.height(20.dp))
    SafetyButton(button, Modifier.fillMaxWidth()) {
        onAllMessages(watchAll)
        onSkipped(skip.toSet())
        onSave(picked.toSet())
    }
}

/** Asked before anything is read. Google Play calls this a prominent disclosure. The words are in docs/PLAY_DECLARATIONS.md too. */
@Composable
fun ConsentContent(paragraphs: List<String>, onAgree: () -> Unit, onDecline: () -> Unit) {
    paragraphs.forEachIndexed { i, text ->
        if (i > 0) Spacer(Modifier.height(12.dp))
        Text(text, style = SafetyType.bodyLarge, color = if (i == 0) SafetyColor.Ink else SafetyColor.Grey)
    }
    Spacer(Modifier.height(24.dp))
    SafetyButton("I agree", Modifier.fillMaxWidth(), onClick = onAgree)
    Spacer(Modifier.height(12.dp))
    SafetyButton("Not now", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDecline)
}

object Disclosure {
    val keyboard = listOf(
        "Kaution reads what you type in message, email and other text apps (unless you skip an app in Settings), to warn you before you send something risky.",
        "Your messages are checked on this phone and then forgotten. They are never saved, sent or shared. Password, PIN, search and web-address boxes are never checked.",
        "To suggest words, the keyboard remembers new words that you use more than once in any app, such as names. Only the words, encrypted, on this phone. You can switch that off or clear them in Settings.",
        "Android shows a warning about every new keyboard, saying that it may collect what you type. This one sends nothing to anyone.",
    )
    val notifications = listOf(
        "Kaution reads new message, email and DM notifications (unless you skip an app or choose specific apps in Settings), to look for signs of scams, pressure and bullying. It does this even when the app is closed.",
        "Messages are checked on this phone. Safe ones are forgotten straight away. Flagged ones are kept here for 30 days, encrypted, so that you can look at them again.",
        "Your messages are never sent to us or to anyone else. You can switch this off at any time in Settings.",
    )
}
