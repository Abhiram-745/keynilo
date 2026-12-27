package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.rememberEntrance

/** The ways to reach a check from the rest of the phone. Two can be added here, and the others are there already. */
@Composable
fun ConnectScreen(island: Boolean, onBack: () -> Unit, onIsland: () -> Unit, onWidgets: () -> Unit, onTile: () -> Unit) =
    DetailPage("Around your phone", onBack, "Check a message from wherever you are. The answer slides up, and you stay where you were.") {
        Picture(Actor.Bus, 208.dp)
        Spacer(Modifier.height(24.dp))
        SelectedText()
        Section("Add to your phone", card = true)
        RowCard(rows = listOf(
            { LinkRow("Island", if (island) "On, at the top of your screen" else "See checks at the top of your screen", leading = { SpotIcon(Spot.Bell, size = 40.dp, delayMs = 70) }, onClick = onIsland) },
            { LinkRow("Home screen widgets", "Your garden, quick buttons and more", leading = { SpotIcon(Spot.Counts, size = 40.dp, delayMs = 70) }, onClick = onWidgets) },
            { LinkRow("Quick Settings button", "Swipe down to check copied text", leading = { SpotIcon(Spot.Saved, size = 40.dp, delayMs = 70) }, onClick = onTile) },
        ))
        Section("Ready to use")
        InfoRow(SafetyIcons.Chat, "Select some text", "Then tap “Check this message” in the menu. It may be behind the three dots.")
        InfoRow(SafetyIcons.Swap, "Share it", "A message, a screenshot or a photo. Choose Keynilo in the list.")
        InfoRow(SafetyIcons.DeviceCheck, "Hold our app icon", "For copied text, someone you trust, or help.")
        InfoRow(SafetyIcons.Lock, "All of it stays here", "We only look at what you copied when you ask us to, and it isn’t saved.")
    }

/** A message in somebody's chat, with the menu that Android puts over selected text. */
@Composable
private fun SelectedText() {
    val dark = LocalPalette.current.dark
    val pop = rememberEntrance(260)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 164.dp).background(SafetyColor.Card, SafetyShape.Hero)
            .clearAndSetSemantics { contentDescription = "Some words in a chat are selected. The menu over them says: Check this message" },
    ) {
        // A picture of a phone: its words do not grow with the text size of the real one.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
            Column(Modifier.align(Alignment.Center).padding(20.dp)) {
                Row(
                    Modifier.graphicsLayer {
                        alpha = (pop.value * 2f).coerceIn(0f, 1f)
                        scaleX = .8f + .2f * pop.value
                        scaleY = scaleX
                    }.background(SafetyColor.Hero, SafetyShape.Pill).padding(6.dp),
                    Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
                ) {
                    Text("Copy", Modifier.padding(horizontal = 12.dp), style = SafetyType.titleSmall, color = SafetyColor.White)
                    Text(
                        "Check this message", Modifier.background(SafetyColor.Green, SafetyShape.Pill).padding(horizontal = 14.dp, vertical = 8.dp),
                        style = SafetyType.titleSmall, color = SafetyColor.Forest,
                    )
                }
                Spacer(Modifier.height(10.dp))
                val chosen = SpanStyle(background = SafetyColor.Green.copy(alpha = if (dark) .35f else .55f))
                Text(
                    buildAnnotatedString { withStyle(chosen) { append("Your parcel is held. Pay £1.99 today to get it.") } },
                    Modifier.background(SafetyColor.Page, SafetyShape.Message).padding(horizontal = 16.dp, vertical = 12.dp), style = SafetyType.bodyLarge, color = SafetyColor.Ink,
                )
            }
        }
    }
}
