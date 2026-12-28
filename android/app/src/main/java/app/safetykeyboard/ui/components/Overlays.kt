package app.safetykeyboard.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.delay

/**
 * The app's one bottom sheet. It shows [target], slides away by itself when that becomes null, and swaps its words in
 * place when one sheet leads to the next. [onGone] runs once it has left the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> SheetHost(target: T?, title: (T) -> String, onClose: () -> Unit, onGone: () -> Unit = {}, held: Boolean = false, content: @Composable ColumnScope.(T) -> Unit) {
    val holds by rememberUpdatedState(held)
    var shown by remember { mutableStateOf(target) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { it != SheetValue.Hidden || !holds })
    LaunchedEffect(target) {
        val leaves = target == null && shown != null
        if (target == null) sheet.hide()
        shown = target
        if (leaves) onGone()
    }
    val now = shown ?: return
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        shape = SafetyShape.Sheet, containerColor = SafetyColor.Page, contentColor = SafetyColor.Ink, scrimColor = SafetyColor.Scrim,
        tonalElevation = 0.dp, sheetMaxWidth = 560.dp,
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 8.dp).size(40.dp, 5.dp).background(SafetyColor.Line, CircleShape)) },
        contentWindowInsets = { WindowInsets(0) },
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !held),
    ) { key(now) { SheetBody(title(now)) { content(now) } } }
}

@Composable
fun SheetBody(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
    ) {
        DisplayText(title, Modifier.semantics { heading() }, style = SafetyType.headlineMedium, color = SafetyColor.Title)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

// ── The confirmation pill ─────────────────────────────────────────────────────────────────────────

@Stable
class Confirmations {
    class Message(val text: String, val action: String?, val onAction: () -> Unit)

    internal var current by mutableStateOf<Message?>(null)

    fun show(text: String, action: String? = null, onAction: () -> Unit = {}) {
        current = Message(text, action, onAction)
    }
}

val LocalConfirmations = staticCompositionLocalOf { Confirmations() }

/** Rises 18 and fades in, stays for 4.2 seconds (longer if Accessibility settings say so), then sinks 12. */
@Composable
fun ConfirmationHost(state: Confirmations, modifier: Modifier = Modifier) {
    val message = state.current ?: return
    val still = LocalReducedMotion.current
    val access = LocalAccessibilityManager.current
    val shown = remember(message) { Animatable(if (still) 1f else 0f) }
    var leaving by remember(message) { mutableStateOf(false) }
    LaunchedEffect(message) {
        shown.animateTo(1f, SafetyMotion.slide())
        delay(access?.calculateRecommendedTimeoutMillis(4200, containsIcons = false, containsText = true, containsControls = message.action != null) ?: 4200)
        leaving = true
        shown.animateTo(0f, tween(if (still) 0 else 180))
        if (state.current === message) state.current = null
    }
    Row(
        modifier
            .padding(horizontal = 20.dp)
            .graphicsLayer {
                alpha = shown.value.coerceIn(0f, 1f)
                translationY = (1f - shown.value) * (if (leaving) 12.dp else 18.dp).toPx()
            }
            .widthIn(max = 480.dp).fillMaxWidth()
            .dropShadow(SafetyShape.Pill, Shadow(28.dp, SafetyColor.Forest, spread = (-6).dp, offset = DpOffset(0.dp, 10.dp), alpha = .40f))
            .background(SafetyColor.Hero, SafetyShape.Pill)
            .heightIn(min = 56.dp)
            .padding(start = 20.dp, end = 8.dp)
            // Said at once, and the first thing to find after the page, because Undo does not stay for long.
            .semantics { liveRegion = LiveRegionMode.Polite; isTraversalGroup = true; traversalIndex = -1f },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(SafetyIcons.Check, null, Modifier.size(24.dp), SafetyColor.Green)
        Text(message.text, Modifier.weight(1f).padding(vertical = 8.dp), style = SafetyType.bodyLarge, color = SafetyColor.White)
        if (message.action != null) {
            Box(
                Modifier.pressable(SafetyShape.Pill) {
                    message.onAction()
                    state.current = null
                }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(message.action, style = SafetyType.titleMedium, color = SafetyColor.Green) }
        }
    }
}
