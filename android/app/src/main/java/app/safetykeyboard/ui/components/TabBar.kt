package app.safetykeyboard.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", SafetyIcons.Home),
    People("People", SafetyIcons.People),
    Help("Help", SafetyIcons.Heart),
    Settings("Settings", SafetyIcons.Sliders),
}

/** The floating glass pill. The inner pill's two edges run on different springs, so it stretches as it slides. */
@Composable
fun GlassTabBar(backdrop: Backdrop, selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val still = LocalReducedMotion.current
    val target = selected.ordinal.toFloat()
    val start = remember { Animatable(target) }      // left edge of the inner pill, in slots
    val end = remember { Animatable(target + 1f) }   // right edge, in slots
    LaunchedEffect(target) {
        if (still) {
            start.snapTo(target)
            end.snapTo(target + 1f)
        } else {
            val right = target > start.value         // the leading edge is stiffer
            launch { start.animateTo(target, if (right) SafetyMotion.pillTrail() else SafetyMotion.pillLead()) }
            launch { end.animateTo(target + 1f, if (right) SafetyMotion.pillLead() else SafetyMotion.pillTrail()) }
        }
    }

    BoxWithConstraints(
        modifier
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 0.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .height(68.dp)
            // The whole bar leans a little towards the tab the pill is heading for.
            .graphicsLayer { translationX = ((target - start.value) * .8f).coerceIn(-2f, 2f) * density }
            .dropShadow(CircleShape, Shadow(34.dp, SafetyColor.Forest, spread = (-6).dp, offset = DpOffset(0.dp, 14.dp), alpha = .42f))
            .dropShadow(CircleShape, Shadow(8.dp, SafetyColor.Forest, offset = DpOffset(0.dp, 3.dp), alpha = .20f))
            .liquidGlass(backdrop)
            .padding(4.dp),
    ) {
        val slot = maxWidth / Tab.entries.size
        val rimLight = remember { Brush.verticalGradient(listOf(Color.White.copy(alpha = .70f), Color.White.copy(alpha = .16f))) }
        Box(
            Modifier
                .offset { IntOffset((slot * start.value).roundToPx(), 0) }
                .width(slot * (end.value - start.value).coerceAtLeast(.7f))
                .fillMaxHeight()
                .drawBehind {
                    drawRoundRect(Color.White.copy(alpha = .17f), cornerRadius = CornerRadius(size.height / 2))
                    drawRim(rimLight, 1.dp.toPx())
                },
        )
        // Labels in a fixed-height bar can only grow so far. Icons, order and TalkBack names carry the rest.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
            Row(Modifier.fillMaxSize().selectableGroup()) {
                for (tab in Tab.entries) {
                    val on = tab == selected
                    val source = remember { MutableInteractionSource() }
                    val tint by animateColorAsState(if (on) SafetyColor.Green else Color(0xFFE8F0DF), label = "tab icon")
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .focusRing(source, CircleShape, colour = SafetyColor.Green)
                            .selectable(selected = on, interactionSource = source, indication = null, role = Role.Tab) { onSelect(tab) },
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(tab.icon, null, Modifier.size(24.dp), tint)
                        Text(
                            tab.label, style = SafetyType.labelMedium, color = Color.White, maxLines = 1,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, overflow = TextOverflow.Visible, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
