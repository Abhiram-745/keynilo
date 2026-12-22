package app.safetykeyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape

/** Every icon in the app, large and in its chip, to check weight and centring by eye. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconSheet() {
    val icons = SafetyIcons::class.java.methods.filter { it.returnType == ImageVector::class.java }.sortedBy { it.name }.map { it.invoke(SafetyIcons) as ImageVector }
    Column(Modifier.background(SafetyColor.White).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (icon in icons) Box(Modifier.size(66.dp).background(SafetyColor.Mint), Alignment.Center) { Icon(icon, null, Modifier.size(60.dp), SafetyColor.Forest) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { for (icon in icons.take(12)) IconChip(icon, size = 44.dp) }
        Row(Modifier.background(SafetyColor.Forest, SafetyShape.Hero).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Mascot(Modifier.width(120.dp))
            Mascot(Modifier.width(120.dp), Mood.Resting)
        }
    }
}
