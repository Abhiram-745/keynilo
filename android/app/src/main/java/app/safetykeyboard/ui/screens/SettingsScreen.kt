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
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.listen.ChatApp
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.model.PhoneModel
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.PageTop
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

class SettingsActions(
    val carefulness: (Carefulness) -> Unit = {},
    val keyboardWarnings: (Boolean) -> Unit = {},
    val checkNotifications: (Boolean) -> Unit = {},
    val apps: () -> Unit = {},
    val example: () -> Unit = {},
    val checkMessage: () -> Unit = {},
    val setup: () -> Unit = {},
    val model: () -> Unit = {},
    val vision: () -> Unit = {},
    val appearance: (Appearance) -> Unit = {},
    val largerText: (Boolean) -> Unit = {},
    val language: () -> Unit = {},
    val privacy: () -> Unit = {},
    val clearHistory: () -> Unit = {},
    val licences: () -> Unit = {},
    val suggestWords: (Boolean) -> Unit = {},
    val fixTypos: (Boolean) -> Unit = {},
    val glideTyping: (Boolean) -> Unit = {},
    val learnWords: (Boolean) -> Unit = {},
    val clearWords: () -> Unit = {},
    val island: () -> Unit = {},
    val connect: () -> Unit = {},
    val keep: () -> Unit = {},
)

/** 10 */
@Composable
fun SettingsScreen(
    choices: Settings.Snapshot,
    setup: SetupStatus,
    appCount: Int,
    model: ModelState,
    actions: SettingsActions,
    offline: Boolean = false,
    learned: Int = 0,
    vision: ModelState = ModelState.Unsupported,
    mayStop: Boolean = false,
) =
    ScrollPage(top = 12.dp, bottom = SafetySpace.tabBarClearance) {
        PageTop("Settings")
        Section("Protection", card = true)
        RowCard(rows = buildList {
            // A switch must not say "on" while Android's own switch for it is still off.
            add { SwitchRow("Keyboard warnings", "Show a nudge while you type", choices.checkOutgoing && setup.keyboardChosen, onChange = actions.keyboardWarnings) }
            add { SwitchRow("Check notifications", "Check chat and email previews", choices.checkIncoming && setup.notifications, onChange = actions.checkNotifications) }
            add { LinkRow("Island", if (choices.island) "On, at the top of your screen" else "See checks at the top of your screen", leading = { SpotIcon(Spot.Bell, size = 40.dp, delayMs = 70) }, onClick = actions.island) }
            if (choices.checkIncoming && setup.notifications) add { LinkRow("Keep it running", if (mayStop) "Your phone may stop Keynilo" else "Carries on when the app is closed", leading = { SpotIcon(Spot.Clock, size = 40.dp, delayMs = 70) }, onClick = actions.keep) }
            add { LinkRow("Around your phone", "Check messages from any app", leading = { SpotIcon(Spot.Device, size = 40.dp, delayMs = 70) }, onClick = actions.connect) }
            add { LinkRow("See an example warning", "Try it before you need it", leading = { SpotIcon(Spot.Shield, size = 40.dp, delayMs = 70) }, onClick = actions.example) }
        })

        Section("Checking", card = true)
        RowCard(rows = buildList {
            val scopeText = when {
                choices.checkAllMessages && choices.skippedApps.isEmpty() -> "All messages & emails"
                choices.checkAllMessages -> "All except ${choices.skippedApps.size} skipped"
                appCount == 1 -> "1 app"
                else -> "$appCount apps"
            }
            add { LinkRow("Apps to check", scopeText, leading = { SpotIcon(Spot.Mail, size = 40.dp, delayMs = 70) }, onClick = actions.apps) }
            add { LinkRow("Check a message", "Paste one you’re not sure about", leading = { SpotIcon(Spot.Saved, size = 40.dp, delayMs = 70) }, onClick = actions.checkMessage) }
            if (!setup.done) add { LinkRow("Finish setting up", "${listOf(setup.keyboardOn, setup.keyboardChosen, setup.notifications).count { it }} of 3 steps done", leading = { SpotIcon(Spot.Device, size = 40.dp, delayMs = 70) }, onClick = actions.setup) }
            if (model !is ModelState.Unsupported) add { LinkRow("Smarter checker", describe(model, offline, PhoneModel.of(LocalContext.current).bytes), leading = { SpotIcon(Spot.Download, size = 40.dp, delayMs = 70) }, onClick = actions.model) }
            if (vision !is ModelState.Unsupported) add { LinkRow("Screenshot reader", describe(vision, offline, visionBytes), leading = { SpotIcon(Spot.Device, size = 40.dp, delayMs = 70) }, onClick = actions.vision) }
        })

        Section("Typing", card = true)
        RowCard(rows = listOf(
            { SwitchRow("Word suggestions", "Three words above the keys", choices.suggestWords, onChange = actions.suggestWords) },
            { SwitchRow("Fix typing slips", "Press Delete to take one back", choices.fixTypos, onChange = actions.fixTypos) },
            { SwitchRow("Swipe typing", "Slide across letters, then lift to insert the word", choices.glideTyping, onChange = actions.glideTyping) },
            { SwitchRow("Learn new words", "They stay on this phone", choices.learnWords, onChange = actions.learnWords) },
            { LinkRow("Clear learned words", if (learned == 0) "None yet" else if (learned == 1) "1 word" else "$learned words", leading = { SpotIcon(Spot.Delete, size = 40.dp, delayMs = 70) }, onClick = actions.clearWords) },
        ))

        Section("How careful should we be?", card = true)
        SegmentedControl(Carefulness.entries.map { it to it.label }, choices.carefulness, onSelect = actions.carefulness)
        Spacer(Modifier.height(12.dp))
        Crossfade(choices.carefulness, animationSpec = tween(200), label = "careful") { Text(it.help, style = SafetyType.bodySmall, color = SafetyColor.Grey) }

        Section("Display", card = true)
        SegmentedControl(Appearance.entries.map { it to it.label }, choices.appearance, onSelect = actions.appearance)
        Spacer(Modifier.height(12.dp))
        RowCard(rows = listOf(
            { SwitchRow("Larger text", "Easier to read warnings", choices.largerText, onChange = actions.largerText) },
            { LinkRow("Language", "English (UK)", leading = { SpotIcon(Spot.Words, size = 40.dp, delayMs = 70) }, onClick = actions.language) },
        ))

        Section("Privacy", card = true)
        RowCard(rows = listOf(
            { LinkRow("About your privacy", "What we check and never do", leading = { SpotIcon(Spot.Lock, size = 40.dp, delayMs = 70) }, onClick = actions.privacy) },
            { LinkRow("Delete alert history", "Every saved alert and count", leading = { SpotIcon(Spot.Delete, size = 40.dp, delayMs = 70) }, onClick = actions.clearHistory) },
            { LinkRow("Licences", "The open work inside this app", leading = { SpotIcon(Spot.Key, size = 40.dp, delayMs = 70) }, onClick = actions.licences) },
        ))
    }

private const val visionBytes = app.safetykeyboard.BuildConfig.VISION_MODEL_BYTES + app.safetykeyboard.BuildConfig.VISION_MMPROJ_BYTES

private fun describe(model: ModelState, offline: Boolean, total: Long) = when (model) {
    is ModelState.Ready -> "Ready, on this phone"
    is ModelState.Downloading -> "Downloading, ${model.percent(total)}% done"
    is ModelState.Verifying -> "Nearly done"
    is ModelState.Waiting -> if (offline) "Waiting, because you’re offline" else if (model.wifiOnly) "Waiting for Wi‑Fi" else "Waiting for a connection"
    is ModelState.Paused -> "Paused, ${model.percent(total)}% done"
    is ModelState.Failed -> "The download stopped. Tap to try again"
    else -> "Not downloaded. Built-in rules are checking"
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
    SwitchRow("All messages & emails", "Any chat, email or DM app, automatically", watchAll) {
        watchAll = it
        onAllMessages(it)
    }
    Spacer(Modifier.height(12.dp))
    if (watchAll) {
        Text(
            "Checks new message, email and DM previews plus drafts you type on this phone. Turn an app off below to skip it.",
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
        Text("Choose chats and email apps. Email checks use notification previews. Opening an email doesn’t trigger a check. Select text and tap Check this message to check it yourself.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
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
        "Keynilo reads what you type in message, email and other text apps (unless you skip an app in Settings), to warn you before you send something risky.",
        "Your messages are checked on this phone and then forgotten. They are never saved, sent or shared. Password, PIN, search and web-address boxes are never checked.",
        "To suggest words, the keyboard remembers new words that you use more than once in any app, such as names. Only the words, encrypted, on this phone. You can switch that off or clear them in Settings.",
        "Android shows a warning about every new keyboard, saying that it may collect what you type. This one sends nothing to anyone.",
    )
    val notifications = listOf(
        "Keynilo reads new message, email and DM notifications (unless you skip an app or choose specific apps in Settings), to look for signs of scams, pressure and bullying. It does this even when the app is closed.",
        "Messages are checked on this phone. Safe ones are forgotten straight away. Flagged ones are kept here for 30 days, encrypted, so that you can look at them again.",
        "Your messages are never sent to us or to anyone else. You can switch this off at any time in Settings.",
    )
}
