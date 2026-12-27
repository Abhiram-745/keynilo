package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import app.safetykeyboard.data.Audience
import app.safetykeyboard.detect.Danger
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.roomForTwo
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType

/** It says "may", because we can be wrong. */
val Danger.title get() = when (this) {
    Danger.REPORTED -> "This website may be a scam"
    Danger.PRETENDS -> "This may be a fake website"
    Danger.HIDDEN -> "This link hides where it goes"
    Danger.APP -> "This link downloads an app"
    Danger.SCARE -> "This warning may be fake"
    Danger.PRIZE -> "This prize may be a trick"
}

private fun Danger.why(whose: Audience) = when (this) {
    Danger.REPORTED -> "It was reported for tricking people."
    Danger.PRETENDS -> "It uses a well-known name, but the address isn’t theirs."
    Danger.HIDDEN -> "Real companies don’t write their address like this."
    Danger.APP -> "Apps from a link can take over your phone. Use the Play Store instead."
    Danger.SCARE -> "A website can’t see viruses on your phone. Don’t call, pay or install anything."
    Danger.PRIZE -> "You can’t win what you didn’t enter. Don’t give your details or pay a fee."
} + if (whose == Audience.YOUNG && (this == Danger.REPORTED || this == Danger.PRETENDS)) " Don’t log in there." else ""

/** The sheet about a website that looks dangerous, before it opens or, [onPage], when it is open. One tap leads back to safety. */
@Composable
fun ColumnScope.WarningContent(danger: Danger, host: String, whose: Audience, person: String?, onPage: Boolean, onLeave: () -> Unit, onAsk: () -> Unit, onAnyway: () -> Unit) {
    Text(danger.why(whose), style = SafetyType.bodyLarge, color = SafetyColor.Ink)
    if (host.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Address(host)
    }
    Spacer(Modifier.height(20.dp))
    SafetyButton(if (onPage) "Leave this page" else "Don’t open it", Modifier.fillMaxWidth(), onClick = onLeave)
    Spacer(Modifier.height(12.dp))
    SafetyButton(if (person == null) "Ask someone I trust" else "Ask ${person.trim().substringBefore(' ')}", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onAsk)
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink(if (onPage) "Stay anyway" else "Open it anyway", onClick = onAnyway) }
}

@Composable
private fun Address(host: String) = Row(
    Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    if (roomForTwo()) SpotIcon(Spot.Pause, delayMs = 70)   // not the shield: its tick would say that this one is fine
    // The end of an address says whose it is, so a very long one loses its beginning. It goes on to the next line after a dot or a dash.
    val shown = if (host.length > 60) "…" + host.takeLast(60) else host
    Text(shown.replace(Regex("[.-]"), "$0\u200B"), Modifier.weight(1f).semantics { text = AnnotatedString(shown) }, style = SafetyType.titleMedium.copy(lineBreak = LineBreak.Simple), color = SafetyColor.Title)
}

/** Asked once more, because it is easily tapped by accident. */
@Composable
fun ColumnScope.SureContent(onPage: Boolean, onLeave: () -> Unit, onAnyway: () -> Unit) {
    Text("Don’t type a password, a code or card details there.", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
    Spacer(Modifier.height(24.dp))
    SafetyButton(if (onPage) "Leave this page" else "Don’t open it", Modifier.fillMaxWidth(), onClick = onLeave)
    Spacer(Modifier.height(12.dp))
    SafetyButton(if (onPage) "Stay" else "Open it", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onAnyway)
}

/** 10d. Under Settings. Both switches are only on when Android agrees. */
@Composable
fun WebScreen(links: Boolean, pages: Boolean, onBack: () -> Unit, onLinks: (Boolean) -> Unit, onPages: (Boolean) -> Unit) =
    DetailPage("Websites and pop-ups", onBack, "Stops you before a scam does.") {
        RowCard(rows = listOf(
            { SwitchRow("Check links", "Before they open", links, onChange = onLinks) },
            { SwitchRow("Check web pages", "Fake virus warnings and prizes", pages, onChange = onPages) },
        ))
        Section("Good to know")
        InfoRow(SafetyIcons.Lock, "It stays on this phone", "Nobody hears which websites you open.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Swap, "Good links open as usual", "In the browser that you use now.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Clock, "It can miss some", "It doesn’t see adverts inside games and other apps. If one says you must hurry, close it.")
        Divider(picture = true)
        InfoRow(SafetyIcons.Key, "If your bank’s app complains", "Some don’t like “Check web pages”. Switch it off while you bank.")
    }

/** Before Android's own question, which only says "default browser" and would puzzle anybody. */
@Composable
fun ColumnScope.LinkConsentContent(onAgree: () -> Unit, onDecline: () -> Unit) {
    Text("Android will ask if Keynilo may be your browser app. Say yes, and we check each link you tap.", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
    Spacer(Modifier.height(12.dp))
    Text("Good links open in your usual browser. We look only at the address, on this phone, and don’t keep it.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(24.dp))
    SafetyButton("Carry on", Modifier.fillMaxWidth(), onClick = onAgree)
    Spacer(Modifier.height(12.dp))
    SafetyButton("Not now", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDecline)
}

/** The same for reading web pages. What it does and does not see comes first, because Android's own warning is about the worst that an app could do. */
@Composable
fun ColumnScope.PageConsentContent(onAgree: () -> Unit, onDecline: () -> Unit) {
    Text("Keynilo reads the page that is open in your browser, and the alerts that websites send, to spot fake warnings, prizes and scams.", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
    Spacer(Modifier.height(12.dp))
    Text("It can’t see your other apps, and skips what you type. Pages are checked on this phone, then forgotten.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(12.dp))
    Text("Next, tap “Keynilo website checks” and switch it on. Android will warn that it can see your screen.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(24.dp))
    SafetyButton("I agree", Modifier.fillMaxWidth(), onClick = onAgree)
    Spacer(Modifier.height(12.dp))
    SafetyButton("Not now", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDecline)
}
