package app.safetykeyboard.ui.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.listen.ChatApp
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.ScreenTitle
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.SectionTitle
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.components.SwitchGlyph
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.components.focusRing
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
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
)

/** 10 */
@Composable
fun SettingsScreen(choices: Settings.Snapshot, setup: SetupStatus, appCount: Int, model: ModelState, actions: SettingsActions, offline: Boolean = false, learned: Int = 0) =
    ScrollPage(top = 12.dp, bottom = SafetySpace.tabBarClearance) {
        ScreenTitle("Settings")
        Spacer(Modifier.height(16.dp))
        SectionTitle("How careful should we be?")
        Spacer(Modifier.height(12.dp))
        SegmentedControl(Carefulness.entries.map { it to it.label }, choices.carefulness, onSelect = actions.carefulness)
        Spacer(Modifier.height(12.dp))
        Text(choices.carefulness.help, style = SafetyType.bodySmall, color = SafetyColor.Grey)

        Section("Protection", gap = 19.dp)
        RowCard(rows = buildList {
            // A switch must not say "on" while Android's own switch for it is still off.
            add { SwitchRow("Keyboard warnings", "Show a nudge while you type", choices.checkOutgoing && setup.keyboardChosen, onChange = actions.keyboardWarnings) }
            add { SwitchRow("Check notifications", "Look at new messages as they arrive", choices.checkIncoming && setup.notifications, onChange = actions.checkNotifications) }
            add { LinkRow("See an example warning", "Try it before you need it", onClick = actions.example) }
        })

        Section("Display")
        SegmentedControl(Appearance.entries.map { it to it.label }, choices.appearance, onSelect = actions.appearance)
        Spacer(Modifier.height(12.dp))
        RowCard(rows = listOf(
            { SwitchRow("Larger text", "Easier to read warnings", choices.largerText, onChange = actions.largerText) },
            { LinkRow("Language", "English (UK)", onClick = actions.language) },
        ))

        Section("Checking")
        RowCard(rows = buildList {
            add { LinkRow("Apps to check", if (appCount == 1) "1 app" else "$appCount apps", onClick = actions.apps) }
            add { LinkRow("Check a message", "Paste one you’re not sure about", onClick = actions.checkMessage) }
            if (!setup.done) add { LinkRow("Finish setting up", "${listOf(setup.keyboardOn, setup.keyboardChosen, setup.notifications).count { it }} of 3 steps done", onClick = actions.setup) }
            if (model !is ModelState.Unsupported) add { LinkRow("Smarter checker", describe(model, offline), onClick = actions.model) }
        })

        Section("Typing")
        RowCard(rows = listOf(
            { SwitchRow("Word suggestions", "Three words above the keys", choices.suggestWords, onChange = actions.suggestWords) },
            { SwitchRow("Fix typing slips", "Delete puts back what you typed", choices.fixTypos, onChange = actions.fixTypos) },
            { SwitchRow("Swipe typing", "Slide from letter to letter to write a word", choices.glideTyping, onChange = actions.glideTyping) },
            { SwitchRow("Learn new words", "Such as names. They stay on this phone", choices.learnWords, onChange = actions.learnWords) },
            { LinkRow("Clear learned words", if (learned == 0) "None yet" else if (learned == 1) "1 word" else "$learned words", onClick = actions.clearWords) },
        ))

        Section("Privacy")
        RowCard(rows = listOf(
            { LinkRow("About your privacy", "What we check, and what we never do", onClick = actions.privacy) },
            { LinkRow("Delete alert history", "Remove every saved alert and count", onClick = actions.clearHistory) },
            { LinkRow("Licences", "The open work inside this app", onClick = actions.licences) },
        ))
    }

@Composable
private fun Section(title: String, gap: Dp = 23.dp) {
    Spacer(Modifier.height(gap))
    SectionTitle(title)
    Spacer(Modifier.height(12.dp))
}

private fun describe(model: ModelState, offline: Boolean) = when (model) {
    is ModelState.Ready -> "Ready, on this phone"
    is ModelState.Downloading -> "Downloading, ${model.percent()}% done"
    is ModelState.Verifying -> "Nearly done"
    is ModelState.Waiting -> if (offline) "Waiting, because you’re offline" else if (model.wifiOnly) "Waiting for Wi‑Fi" else "Waiting for a connection"
    is ModelState.Paused -> "Paused, ${model.percent()}% done"
    is ModelState.Failed -> "The download stopped. Tap to try again"
    else -> "Not downloaded. Built-in rules are checking"
}

/** Which chat apps to check. Nothing outside this list is ever read. */
@Composable
fun AppsContent(apps: List<ChatApp>, chosen: Set<String>, button: String, onSave: (Set<String>) -> Unit) {
    var picked by rememberSaveable { mutableStateOf(chosen.toList()) }
    if (apps.isEmpty()) {
        Text("We couldn’t find a chat app that we know. Install one, then come back here.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    } else {
        Text("Only these apps are checked. Everything else is left alone.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
        Spacer(Modifier.height(8.dp))
        apps.forEachIndexed { i, app ->
            val source = remember { MutableInteractionSource() }
            val on = app.id in picked
            Row(
                Modifier
                    .focusRing(source, SafetyShape.Field)
                    .toggleable(on, source, null, role = Role.Switch) { picked = if (it) picked + app.id else picked - app.id }
                    .fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(app.name, Modifier.weight(1f), style = SafetyType.titleMedium, color = SafetyColor.Ink)
                SwitchGlyph(on, source)
            }
            if (i < apps.lastIndex) Divider()
        }
    }
    Spacer(Modifier.height(20.dp))
    SafetyButton(button, Modifier.fillMaxWidth()) { onSave(picked.toSet()) }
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
        "Safety Keyboard reads what you type in the chat apps you pick, to warn you before you send something risky.",
        "Your messages are checked on this phone and then forgotten. They are never saved, sent or shared. Password boxes are never read.",
        "To suggest words, the keyboard remembers new words that you use more than once in any app, such as names. Only the words, encrypted, on this phone. You can switch that off or clear them in Settings.",
        "Android shows a warning about every new keyboard, saying that it may collect what you type. This one sends nothing to anyone.",
    )
    val notifications = listOf(
        "Safety Keyboard reads new message notifications from the chat apps you pick, to look for signs of scams, pressure and bullying. It does this even when the app is closed.",
        "Messages are checked on this phone. Safe ones are forgotten straight away. Flagged ones are kept here for 30 days, encrypted, so that you can look at them again.",
        "Nothing is sent to us or to anyone else. You can switch this off at any time in Settings.",
    )
}
