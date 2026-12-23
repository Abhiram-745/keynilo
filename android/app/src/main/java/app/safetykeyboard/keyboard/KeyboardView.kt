package app.safetykeyboard.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyTransitions
import app.safetykeyboard.ui.theme.SafetyType

private val RowGap = 8.dp
private val KeyGap = 4.dp

/**
 * The whole keyboard: a tray with an optional card above the keys.
 *
 * [smoothSpace] opens the room for the card gradually. That is lovely inside our own screen. In the real keyboard
 * every step would make the chat app lay itself out again, so there the room opens in one go and only the card moves.
 */
@Composable
fun KeyboardSurface(state: KeyboardState, keys: Keys, modifier: Modifier = Modifier, smoothSpace: Boolean = false) {
    Column(
        modifier.fillMaxWidth().background(SafetyColor.KeyBoard, SafetyShape.Sheet).navigationBarsPadding().padding(bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The keys take their room first, and the card gets what is left. It scrolls if it must.
        WarningSlot(state.card, smoothSpace, Modifier.weight(1f, fill = false))
        KeyRows(state, keys, Modifier.widthIn(max = 720.dp).padding(top = if (state.card == null) 8.dp else 0.dp))
    }
}

// ── The card ──────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun WarningSlot(card: Card?, smoothSpace: Boolean, modifier: Modifier) {
    // Keep drawing the last card while it fades away.
    var shown by remember { mutableStateOf(card) }
    if (card != null) shown = card
    val still = LocalReducedMotion.current
    val rise = with(LocalDensity.current) { 16.dp.roundToPx() }
    val enter = when {
        still -> EnterTransition.None
        smoothSpace -> SafetyTransitions.warnIn
        else -> fadeIn(tween(220)) + slideInVertically(tween(320, easing = SafetyMotion.Emphasised)) { rise }
    }
    val exit = when {
        still -> ExitTransition.None
        smoothSpace -> SafetyTransitions.warnOut
        else -> fadeOut(tween(120))
    }
    AnimatedVisibility(card != null, modifier, enter = enter, exit = exit) {
        shown?.let { WarningCard(it, Modifier.widthIn(max = 720.dp).padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 4.dp)) }
    }
}

@Composable
fun WarningCard(card: Card, modifier: Modifier = Modifier) {
    val nudge = card.nudge
    val dark = nudge.support
    // The card may take what the keys leave. On a small phone with huge text it scrolls instead of hiding the keys.
    val limit = (LocalConfiguration.current.screenHeightDp * .45f).dp
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = limit)
            .background(if (dark) SafetyColor.Hero else SafetyColor.Pop, SafetyShape.Card)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            if (dark) {
                DisplayText(nudge.title, Modifier.semantics { heading() }, style = SafetyType.titleLarge, color = SafetyColor.Green)
                Spacer(Modifier.height(8.dp))
                Text(nudge.text, style = SafetyType.bodyLarge, color = SafetyColor.White)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(40.dp).background(if (nudge.gentle) SafetyColor.Warn else SafetyColor.Green, SafetyShape.Pill),
                        Alignment.Center,
                    ) { Icon(nudge.icon, null, Modifier.size(24.dp), if (nudge.gentle) SafetyColor.Title else SafetyColor.Forest) }
                    DisplayText(nudge.title, Modifier.semantics { heading() }, style = SafetyType.titleLarge, color = SafetyColor.Title)
                }
                Spacer(Modifier.height(12.dp))
                Text(nudge.text, style = SafetyType.bodyLarge, color = SafetyColor.Ink)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (card.call != null) {
            SafetyButton(card.call.label, Modifier.fillMaxWidth().height(52.dp), icon = SafetyIcons.Phone, onClick = card.call.run)
            Spacer(Modifier.height(8.dp))
        }
        ButtonRow {
            card.actions.forEachIndexed { i, action ->
                val kind = if (dark) ButtonKind.OnDark else if (i == 0) ButtonKind.Strong else ButtonKind.Outline
                SafetyButton(action.label, kind = kind, small = true, onClick = action.run)
            }
        }
    }
}

/**
 * Side by side when the words fit, with the room that is left shared equally, so the space inside every button is the
 * same. When they do not fit, the first button gets a line of its own, and then the others if they must.
 */
@Composable
private fun ButtonRow(content: @Composable () -> Unit) = Layout(content, Modifier.fillMaxWidth()) { buttons, constraints ->
    val gap = 8.dp.roundToPx()
    val width = constraints.maxWidth
    val natural = buttons.map { it.maxIntrinsicWidth(Constraints.Infinity) }
    fun fits(range: IntRange) = range.sumOf { natural[it] } + gap * (range.last - range.first) <= width
    val all = buttons.indices
    val rows = when {
        buttons.isEmpty() -> emptyList()
        fits(all) -> listOf(all)
        all.last > 1 && fits(1..all.last) -> listOf(0..0, 1..all.last)
        else -> all.map { it..it }
    }
    var y = 0
    val placed = buildList {
        for (row in rows) {
            val spare = (width - gap * (row.last - row.first) - row.sumOf { natural[it] }) / row.count()
            var x = 0
            val height = row.maxOf { i -> buttons[i].minIntrinsicHeight((natural[i] + spare).coerceAtMost(width)) }
            for (i in row) {
                val w = if (i == row.last) width - x else natural[i] + spare
                add(Triple(buttons[i].measure(Constraints.fixed(w, height)), x, y))
                x += w + gap
            }
            y += height + gap
        }
    }
    layout(width, (y - gap).coerceAtLeast(0)) { for ((button, x, top) in placed) button.placeRelative(x, top) }
}

// ── The keys ──────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun KeyRows(state: KeyboardState, keys: Keys, modifier: Modifier = Modifier) {
    val height = (if (LocalLargerText.current) 48.dp else 44.dp) + RowGap
    // Letters already have a size of their own. Android's font scale may still nudge them, but not off their keys.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Column(modifier.fillMaxWidth().padding(horizontal = 8.dp - KeyGap / 2)) {
            when (state.layer) {
                Layer.Numbers -> NumberRows(state, keys, height)
                Layer.Emoji -> EmojiRows(state, keys, height)
                else -> TextRows(state, keys, height)
            }
        }
    }
}

@Composable
private fun TextRows(state: KeyboardState, keys: Keys, height: Dp) {
    val type: (String) -> Unit = { text ->
        keys.type(text)
        state.typed(text)
    }
    val (top, middle, bottom) = state.rows
    Row(Modifier.height(height)) { for (k in top) LetterKey(state.face(k), type) }
    Row(Modifier.height(height)) {
        val indent = (10 - middle.size) / 2f
        if (indent > 0) Spacer(Modifier.weight(indent))
        for (k in middle) LetterKey(state.face(k), type)
        if (indent > 0) Spacer(Modifier.weight(indent))
    }
    Row(Modifier.height(height)) {
        val side = Modifier.width(50.dp + KeyGap)
        if (state.layer == Layer.Letters) {
            val icon = when (state.shift) {
                Shift.Off -> SafetyIcons.Shift
                Shift.Once -> SafetyIcons.ShiftOn
                Shift.Locked -> SafetyIcons.CapsLock
            }
            val now = when (state.shift) {
                Shift.Off -> "Off"
                Shift.Once -> "On"
                Shift.Locked -> "Caps lock"
            }
            IconKey(icon, "Shift", side, stateText = now) { state.tapShift(System.currentTimeMillis()) }
        } else {
            WordKey(if (state.layer == Layer.Symbols) "#+=" else "123", "More symbols", side, small = true) { state.toggleMoreSymbols() }
        }
        for (k in bottom) LetterKey(state.face(k), type)
        IconKey(SafetyIcons.Backspace, "Delete", side, onHold = keys::deleteWord, onPress = keys::delete)
    }
    Row(Modifier.height(height)) {
        if (state.layer == Layer.Letters) WordKey("123", "Numbers and symbols", Modifier.width(55.dp + KeyGap)) { state.toggleSymbols() } else HomeKey(state)
        val third = Modifier.width(48.dp + KeyGap)
        if (state.layer == Layer.Letters) IconKey(SafetyIcons.ShieldCheck, "Safety Keyboard", third, fill = SafetyColor.Green, onPress = keys::shield)
        else IconKey(SafetyIcons.Smile, "Emoji", third) { state.openEmoji() }
        SpaceKey(Modifier.weight(1f), { type(" ") }, keys)
        WordKey(state.enterLabel, state.enterLabel, Modifier.width(74.dp + KeyGap), onPress = keys::enter)
    }
}

@Composable
private fun NumberRows(state: KeyboardState, keys: Keys, height: Dp) {
    for (row in state.rows) Row(Modifier.height(height)) { for (k in row) LetterKey(k, keys::type) }
    Row(Modifier.height(height)) {
        LetterKey(state.numberExtra, keys::type)
        LetterKey("0", keys::type)
        IconKey(SafetyIcons.Backspace, "Delete", Modifier.weight(1f), onHold = keys::deleteWord, onPress = keys::delete)
    }
    Row(Modifier.height(height)) {
        IconKey(SafetyIcons.Swap, "Change keyboard", Modifier.width(50.dp + KeyGap), onPress = keys::switchKeyboard)
        WordKey("#+=", "Symbols", Modifier.width(55.dp + KeyGap), small = true) { state.toggleSymbols() }
        SpaceKey(Modifier.weight(1f), { keys.type(" ") }, keys)
        WordKey(state.enterLabel, state.enterLabel, Modifier.width(74.dp + KeyGap), onPress = keys::enter)
    }
}

/** Back to the letters, or to the number pad in a number box. */
@Composable
private fun HomeKey(state: KeyboardState) {
    val numbers = state.home == Layer.Numbers
    WordKey(if (numbers) "123" else "ABC", if (numbers) "Numbers" else "Letters", Modifier.width(55.dp + KeyGap)) { state.toggleSymbols() }
}

@Composable
private fun EmojiRows(state: KeyboardState, keys: Keys, height: Dp) {
    LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxWidth().height(height * 3), contentPadding = PaddingValues(bottom = RowGap)) {
        items(Emoji.all) { face ->
            val view = LocalView.current
            Box(
                Modifier.height(48.dp).clip(SafetyShape.Key).clickable(role = Role.Button) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    keys.type(face)
                },
                Alignment.Center,
            ) { Text(face, fontSize = 27.sp, maxLines = 1, softWrap = false) }
        }
    }
    Row(Modifier.height(height)) {
        HomeKey(state)
        SpaceKey(Modifier.weight(1f), { keys.type(" ") }, keys)
        IconKey(SafetyIcons.Backspace, "Delete", Modifier.width(50.dp + KeyGap), onHold = keys::deleteWord, onPress = keys::delete)
        WordKey(state.enterLabel, state.enterLabel, Modifier.width(74.dp + KeyGap), onPress = keys::enter)
    }
}

private val LetterStyle = TextStyle(fontSize = 25.sp, lineHeight = 30.sp, letterSpacing = 0.em)

@Composable
private fun RowScope.LetterKey(face: String, onType: (String) -> Unit) {
    KeyBox(face, Modifier.weight(1f), SafetyColor.Key, onPress = { onType(face) }) {
        Text(face, style = SafetyType.bodyLarge.merge(LetterStyle).let { if (LocalLargerText.current) it.copy(fontSize = 28.sp) else it }, color = SafetyColor.Ink)
    }
}

@Composable
private fun WordKey(word: String, spoken: String, modifier: Modifier, small: Boolean = false, onPress: () -> Unit) {
    KeyBox(spoken, modifier, SafetyColor.KeyFunction, onPress = onPress) {
        Text(word, style = SafetyType.titleSmall.copy(fontSize = (if (small) 15 else 16).let { if (LocalLargerText.current) it + 2 else it }.sp, fontWeight = FontWeight.Medium), color = SafetyColor.Ink, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun IconKey(
    icon: ImageVector, spoken: String, modifier: Modifier, fill: Color = SafetyColor.KeyFunction,
    stateText: String? = null, onHold: (() -> Unit)? = null, onPress: () -> Unit,
) {
    KeyBox(spoken, modifier, fill, stateText, onHold, onPress) { Icon(icon, null, Modifier.size(24.dp), SafetyColor.on(fill)) }
}

/** The part of a key that you see. The part that you touch reaches halfway into the gaps, so no tap is lost. */
@Composable
private fun KeyFace(pressed: Boolean, fill: Color, content: @Composable () -> Unit) {
    val down = when (fill) {
        SafetyColor.Key -> SafetyColor.KeyFunction
        SafetyColor.Green -> SafetyColor.GreenPressed
        else -> SafetyColor.KeyPressed
    }
    val colour by animateColorAsState(if (pressed) down else fill, if (pressed) snap() else tween(140), label = "key")
    Box(Modifier.padding(horizontal = KeyGap / 2, vertical = RowGap / 2).fillMaxSize().background(colour, SafetyShape.Key), Alignment.Center) { content() }
}

/**
 * A key acts when the finger lands, not when it lifts. Fast typists press the next key before letting go of the
 * last one, and acting on release would swap those two letters.
 */
@Composable
private fun KeyBox(
    spoken: String, modifier: Modifier, fill: Color, stateText: String? = null, onHold: (() -> Unit)? = null,
    onPress: () -> Unit, content: @Composable () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val press by rememberUpdatedState(onPress)
    val hold by rememberUpdatedState(onHold)
    val view = LocalView.current
    Box(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                if (stateText != null) stateDescription = stateText
                onClick { press(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    press()
                    val repeat = hold
                    if (repeat == null) {
                        waitForUpOrCancellation()
                    } else {
                        // Delete: letter by letter after a short wait, then word by word.
                        var wait = 420L
                        var times = 0
                        while (true) {
                            val lifted = withTimeoutOrNull(wait) { waitForUpOrCancellation(); true } ?: false
                            if (lifted) break
                            if (++times < 18) press() else repeat()
                            wait = if (times < 18) 55L else 160L
                        }
                    }
                    pressed = false
                }
            },
    ) { KeyFace(pressed, fill, content) }
}

/** Holding space opens Android's list of keyboards, and takes the space back. */
@Composable
private fun SpaceKey(modifier: Modifier, onSpace: () -> Unit, keys: Keys) {
    var pressed by remember { mutableStateOf(false) }
    val space by rememberUpdatedState(onSpace)
    val now by rememberUpdatedState(keys)
    val view = LocalView.current
    Box(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = "Space"
                role = Role.Button
                onClick { space(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    space()
                    val up = withTimeoutOrNull(550) { waitForUpOrCancellation(); true }
                    if (up == null) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        now.delete()
                        now.switchKeyboard()
                        waitForUpOrCancellation()
                    }
                    pressed = false
                }
            },
    ) {
        KeyFace(pressed, SafetyColor.Key) { Text("space", style = SafetyType.titleSmall.copy(fontSize = (if (LocalLargerText.current) 18 else 16).sp, fontWeight = null), color = SafetyColor.Ink) }
    }
}
