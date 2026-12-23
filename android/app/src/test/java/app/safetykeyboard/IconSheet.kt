package app.safetykeyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType

/** Check all three icon sizes and both expressions at actual phone scale. */
@Composable
fun IconSheet() {
    val icons = SafetyIcons::class.java.methods.filter { it.returnType == ImageVector::class.java }.sortedBy { it.name }.map { it.invoke(SafetyIcons) as ImageVector }
    Column(Modifier.fillMaxSize().background(SafetyColor.Page).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Illustrations", color = SafetyColor.Title, style = SafetyType.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (spot in Spot.entries) SpotIcon(spot)
        }
        Text("Controls", color = SafetyColor.Title, style = SafetyType.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (icon in icons) Box(Modifier.size(40.dp).background(SafetyColor.Card, SafetyShape.Key), Alignment.Center) {
                Icon(icon, null, Modifier.size(24.dp), SafetyColor.Title)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Hero).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Mascot(Modifier.width(96.dp))
            Mascot(Modifier.width(96.dp), Mood.Resting)
        }
    }
}
