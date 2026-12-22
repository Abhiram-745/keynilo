package app.safetykeyboard.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.ui.art.HelpScene
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.CircleButton
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.ScreenTitle
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.SectionTitle
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

private class Line(val name: String, val about: String, val icon: ImageVector, val intent: () -> Intent)

/** Free UK numbers. Check them before every release: see docs/RELEASE.md. */
private val moreLines = listOf(
    Line("Childline", "Under 19 · 0800 1111", SafetyIcons.Phone) { Advice.dial("08001111") },
    Line("Shout", "Text SHOUT to 85258", SafetyIcons.Chat) { Advice.text("85258", "SHOUT") },
    Line("The Silver Line", "For older people · 0800 4 70 80 90", SafetyIcons.Phone) { Advice.dial("08004708090") },
    Line("Your bank", "Call 159 if you shared money details", SafetyIcons.Key) { Advice.dial("159") },
)

/** 09 */
@Composable
fun HelpScreen(onOpen: (Intent) -> Unit) = ScrollPage(top = 12.dp, bottom = SafetySpace.tabBarClearance) {
    ScreenTitle("You’re not alone")
    Spacer(Modifier.height(8.dp))
    Text("Unkind or upsetting messages are not your fault.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(17.dp))
    // The sofa stands on the card, with no gap.
    HelpScene(Modifier.fillMaxWidth().height(154.dp))
    Column(Modifier.fillMaxWidth().background(SafetyColor.Forest, SafetyShape.Hero).padding(20.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text("Samaritans · free, day or night", style = SafetyType.bodyLarge, color = SafetyColor.White)
            Spacer(Modifier.height(1.dp))
            DisplayText("116 123", style = SafetyType.displayMedium, color = SafetyColor.Green)
        }
        Spacer(Modifier.height(12.dp))
        SafetyButton("Call Samaritans", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone) { onOpen(Advice.dial("116123")) }
    }
    Spacer(Modifier.height(24.dp))
    SectionTitle("If something feels wrong")
    Spacer(Modifier.height(4.dp))
    TipRow(SafetyIcons.ChatMinus, "You don’t have to reply")
    Divider()
    TipRow(SafetyIcons.Bookmark, "Save it, then block the sender")
    Divider()
    TipRow(SafetyIcons.People, "Tell someone you trust")
    Spacer(Modifier.height(16.dp))
    Row(
        Modifier.fillMaxWidth().background(SafetyColor.YellowSoft, SafetyShape.Card).padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TwoLines("In danger right now?", "Call 999.", Modifier.weight(1f), helpColour = SafetyColor.Ink)
        CircleButton(SafetyIcons.Phone, "Call 999", fill = SafetyColor.Green, size = 52.dp) { onOpen(Advice.dial("999")) }
    }
    Spacer(Modifier.height(28.dp))
    SectionTitle("More people who listen")
    Spacer(Modifier.height(4.dp))
    moreLines.forEachIndexed { i, line ->
        LinkRow(line.name, line.about.keepNumbersWhole(), leading = { IconChip(line.icon, size = 44.dp) }) { onOpen(line.intent()) }
        if (i < moreLines.lastIndex) Divider()
    }
}

@Composable
private fun TipRow(icon: ImageVector, text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(icon, size = 44.dp)
        Text(text, Modifier.weight(1f), style = SafetyType.titleMedium, color = SafetyColor.Ink)
    }
}
