package app.safetykeyboard.keyboard

import android.view.HapticFeedbackConstants
import android.view.View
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
import androidx.compose.runtime.key
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val bubble = remember { mutableStateOf<Bubble?>(null) }
    val view = LocalView.current
    LaunchedEffect(view) { Spoken.markKeys(view) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.onGloballyPositioned { origin = it.positionInRoot() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(SafetyColor.KeyBoard, SafetyShape.Sheet)
                // The gesture bar or the three buttons below the keys, and in landscape the camera or the buttons beside them.
                // Android 15 counts the strip with its hide and switch buttons as a caption bar, which is taller than the
                // gesture bar. Without it, those buttons lie over the last row of keys.
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(bottom = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The keys take their room first, and the card gets what is left. It scrolls if it must.
            WarningSlot(state.card, smoothSpace, Modifier.weight(1f, fill = false))
            KeyRows(state, keys, bubble, Modifier.widthIn(max = 720.dp).padding(top = if (state.card == null) 8.dp else 0.dp))
        }
        bubble.value?.let { HoldBubble(it, origin) }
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
    val limit = LocalWindowInfo.current.containerDpSize.height * .45f
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = limit)
            .semantics { isTraversalGroup = true }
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
private fun KeyRows(state: KeyboardState, keys: Keys, bubble: MutableState<Bubble?>, modifier: Modifier = Modifier) {
    // A phone on its side has little height. The keys get lower, so that the chat above them can still be read.
    val low = LocalWindowInfo.current.containerDpSize.height < 480.dp
    val height = (if (low) 36.dp else if (LocalLargerText.current) 48.dp else 44.dp) + RowGap
    val typing = remember(state, keys) { Typing(state, keys, bubble) }
    // Letters already have a size of their own. Android's font scale may still nudge them, but not off their keys.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Column(modifier.fillMaxWidth().semantics { isTraversalGroup = true; paneTitle = state.pageName }.padding(horizontal = 8.dp - KeyGap / 2)) {
            // The card needs the room more than the words and the extra row do. Everything below stays where it was.
            state.suggestions?.takeIf { state.card == null }?.let { WordStrip(it, state.notice, typing, (if (low) 34.dp else 40.dp) + RowGap) }
            if (state.card == null && !low) Row(Modifier.height(40.dp + RowGap)) { for (k in state.extras) LetterKey(k, typing) }
            when (state.layer) {
                Layer.Numbers -> NumberRows(state, keys, typing, height)
                Layer.Emoji -> EmojiRows(state, keys, typing, height)
                else -> TextRows(state, keys, typing, height, low)
            }
        }
    }
}

/** What every key that types or deletes goes through. */
@Stable
private class Typing(val state: KeyboardState, val keys: Keys, val bubble: MutableState<Bubble?>) {
    fun type(text: String) {
        state.struck()
        state.typed(text)   // first, because the keyboard may ask for a capital as soon as it has typed
        keys.type(text)
    }

    fun delete() {
        state.struck()
        keys.delete()
    }

    fun deleteWord() {
        state.struck()
        keys.deleteWord()
    }

    /** The letter is there already. Take it back and put the chosen sign in its place. */
    fun swap(text: String) {
        delete()
        type(text)
    }
}

/** Three words of the same width. The middle of an empty strip stays empty, so that nothing jumps while typing. */
@Composable
private fun WordStrip(words: List<Suggestion>, notice: String, typing: Typing, height: Dp) {
    Box(Modifier.height(height).semantics { isTraversalGroup = true }) {
        Box(Modifier.matchParentSize().semantics { liveRegion = LiveRegionMode.Polite; if (notice.isNotEmpty()) contentDescription = notice })
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            words.forEachIndexed { i, word ->
                if (i > 0) Box(Modifier.size(1.dp, 20.dp).background(SafetyColor.KeyPressed))
                key(i) { WordChoice(word, typing) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.WordChoice(choice: Suggestion, typing: Typing) {
    val view = LocalView.current
    val own = choice.kind == Suggestion.Kind.Own
    Box(
        Modifier
            .weight(1f).fillMaxSize().clip(SafetyShape.Key)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = if (own) "Forget this word" else null,
                onLongClick = if (own) ({ typing.keys.hold(choice) }) else null,
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                typing.state.struck()
                typing.keys.pick(choice)
            }
            .semantics {
                contentDescription = when (choice.kind) {
                    Suggestion.Kind.Typed -> "Keep ${choice.word}"
                    Suggestion.Kind.Fix -> "Change to ${choice.word}"
                    else -> "Suggestion, ${choice.word}"
                }
            }
            .padding(horizontal = 6.dp),
        Alignment.Center,
    ) {
        val fix = choice.kind == Suggestion.Kind.Fix
        Text(
            if (choice.kind == Suggestion.Kind.Typed) "“${choice.word}”" else choice.word, Modifier.clearAndSetSemantics {},
            style = SafetyType.titleSmall.copy(fontSize = (if (LocalLargerText.current) 20 else 17).sp, fontWeight = if (fix) FontWeight.Bold else FontWeight.Medium),
            color = SafetyColor.Ink, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
        )
    }
}

@Composable
private fun TextRows(state: KeyboardState, keys: Keys, typing: Typing, height: Dp, low: Boolean) {
    val (top, middle, bottom) = state.rows
    Row(Modifier.height(height)) { for (k in top) LetterKey(state.face(k), typing) }
    Row(Modifier.height(height)) {
        val indent = (10 - middle.size) / 2f
        if (indent > 0) Spacer(Modifier.weight(indent))
        for (k in middle) LetterKey(state.face(k), typing)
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
            ShiftKey(icon, now, state, side)
        } else {
            WordKey(if (state.layer == Layer.Symbols) "#+=" else "123", "More symbols", side, small = true) { state.toggleMoreSymbols() }
        }
        for (k in bottom) LetterKey(state.face(k), typing)
        IconKey(SafetyIcons.Backspace, "Delete", side, onHold = typing::deleteWord, onPress = typing::delete)
    }
    Row(Modifier.height(height)) {
        HomeKey(state)   // one key that changes, so that a screen reader stays on it
        val third = Modifier.width(48.dp + KeyGap)
        if (state.layer == Layer.Letters) IconKey(SafetyIcons.ShieldCheck, "Safety Keyboard", third, fill = SafetyColor.Green, quick = false, onPress = keys::shield)
        else IconKey(SafetyIcons.Smile, "Emoji", third) { state.openEmoji() }
        SpaceKey(Modifier.weight(if (low) 5f else 1f), typing)
        // On its side there is no room for the punctuation row. Hold this one for the rest.
        if (low && state.layer == Layer.Letters) LetterKey(".", typing)
        EnterKey(state, keys)
    }
}

@Composable
private fun NumberRows(state: KeyboardState, keys: Keys, typing: Typing, height: Dp) {
    for (row in state.rows) Row(Modifier.height(height)) { for (k in row) LetterKey(k, typing) }
    Row(Modifier.height(height)) {
        LetterKey(state.numberExtra, typing)
        LetterKey("0", typing)
        IconKey(SafetyIcons.Backspace, "Delete", Modifier.weight(1f), onHold = typing::deleteWord, onPress = typing::delete)
    }
    Row(Modifier.height(height)) {
        IconKey(SafetyIcons.Swap, "Change keyboard", Modifier.width(50.dp + KeyGap), quick = false, onPress = keys::switchKeyboard)
        WordKey("#+=", "Symbols", Modifier.width(55.dp + KeyGap), small = true) { state.toggleSymbols() }
        SpaceKey(Modifier.weight(1f), typing)
        EnterKey(state, keys)
    }
}

/** To the symbols, and back to the letters, or to the number pad in a number box. */
@Composable
private fun HomeKey(state: KeyboardState) {
    val (word, spoken) = when {
        state.layer == Layer.Letters -> "123" to "Numbers and symbols"
        state.home == Layer.Numbers -> "123" to "Numbers"
        else -> "ABC" to "Letters"
    }
    WordKey(word, spoken, Modifier.width(55.dp + KeyGap)) { state.toggleSymbols() }
}

@Composable
private fun EmojiRows(state: KeyboardState, keys: Keys, typing: Typing, height: Dp) {
    LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxWidth().height(height * 3), contentPadding = PaddingValues(bottom = RowGap)) {
        items(Emoji.all) { face ->
            val view = LocalView.current
            Box(
                Modifier.height(48.dp).clip(SafetyShape.Key).testTag(Spoken.KEY).clickable(role = Role.Button) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    typing.type(face)
                },
                Alignment.Center,
            ) { Text(face, fontSize = 27.sp, maxLines = 1, softWrap = false) }
        }
    }
    Row(Modifier.height(height)) {
        HomeKey(state)
        SpaceKey(Modifier.weight(1f), typing)
        IconKey(SafetyIcons.Backspace, "Delete", Modifier.width(50.dp + KeyGap), onHold = typing::deleteWord, onPress = typing::delete)
        EnterKey(state, keys)
    }
}

@Composable
private fun EnterKey(state: KeyboardState, keys: Keys) {
    val word = state.enterLabel
    val spoken = if (word == "…") "Checking" else word.replaceFirstChar(Char::uppercase)
    WordKey(word, spoken, Modifier.width(74.dp + KeyGap), quick = false, onPress = keys::enter)   // never sent by lifting a finger
}

private val LetterStyle = TextStyle(fontSize = 25.sp, lineHeight = 30.sp, letterSpacing = 0.em)

@Composable
private fun RowScope.LetterKey(face: String, typing: Typing) {
    KeyBox(Spoken.of(face), Modifier.weight(1f), SafetyColor.Key, face = face, typing = typing, onPress = { typing.type(face) }) {
        Text(face, style = SafetyType.bodyLarge.merge(LetterStyle).let { if (LocalLargerText.current) it.copy(fontSize = 28.sp) else it }, color = SafetyColor.Ink)
    }
}

@Composable
private fun WordKey(word: String, spoken: String, modifier: Modifier, small: Boolean = false, quick: Boolean = true, onPress: () -> Unit) {
    KeyBox(spoken, modifier, SafetyColor.KeyFunction, quick = quick, onPress = onPress) {
        Text(word, style = SafetyType.titleSmall.copy(fontSize = (if (small) 15 else 16).let { if (LocalLargerText.current) it + 2 else it }.sp, fontWeight = FontWeight.Medium), color = SafetyColor.Ink, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun IconKey(
    icon: ImageVector, spoken: String, modifier: Modifier, fill: Color = SafetyColor.KeyFunction,
    onHold: (() -> Unit)? = null, quick: Boolean = true, onPress: () -> Unit,
) {
    KeyBox(spoken, modifier, fill, onHold, quick = quick, onPress = onPress) { Icon(icon, null, Modifier.size(24.dp), SafetyColor.on(fill)) }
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

@Composable
private fun ShiftKey(icon: ImageVector, now: String, state: KeyboardState, modifier: Modifier) {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = "Shift"
                testTag = Spoken.KEY
                role = Role.Button
                stateDescription = now
                onClick { state.tapShift(System.currentTimeMillis()); true }
                onLongClick("Caps lock") { state.lockShift(); true }
            }
            .pointerInput(state) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    state.tapShift(System.currentTimeMillis())
                    val before = state.strokes
                    val lifted = withTimeoutOrNull(HOLD_MS) { waitForUpOrCancellation(); true } ?: false
                    if (!lifted) {
                        if (state.strokes == before) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        state.lockShift()
                        waitForUpOrCancellation()
                    }
                    if (state.strokes != before) state.releaseShift()
                    pressed = false
                }
            },
    ) { KeyFace(pressed, SafetyColor.KeyFunction) { Icon(icon, null, Modifier.size(24.dp), SafetyColor.on(SafetyColor.KeyFunction)) } }
}

// ── Holding a key ─────────────────────────────────────────────────────────────────────────────────

private const val HOLD_MS = 380L
private val OptionWidth = 40.dp
private val BubbleHeight = 52.dp

/** The choices above a key that is held down. [chosen] is -1 when the finger has moved away to change its mind. */
private data class Bubble(val options: List<String>, val chosen: Int, val key: Rect, val first: Float, val step: Float)

/** Only a picture: the finger never leaves the key, so the key itself does all the work. */
@Composable
private fun HoldBubble(bubble: Bubble, origin: Offset) {
    Row(
        Modifier
            .layout { measurable, constraints ->
                val it = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                // No size of its own, or the whole keyboard would grow with it.
                layout(0, 0) { it.place((bubble.first - origin.x).roundToInt(), (bubble.key.top - origin.y - it.height).roundToInt().coerceAtLeast(0)) }
            }
            .shadow(6.dp, SafetyShape.Key)
            .background(SafetyColor.Pop, SafetyShape.Key)
            .border(1.dp, SafetyColor.Line, SafetyShape.Key)
            .clearAndSetSemantics {},
    ) {
        bubble.options.forEachIndexed { i, option ->
            Box(
                Modifier.size(with(LocalDensity.current) { bubble.step.toDp() }, BubbleHeight).padding(3.dp).background(if (i == bubble.chosen) SafetyColor.Green else Color.Transparent, SafetyShape.Key),
                Alignment.Center,
            ) { Text(option, style = SafetyType.bodyLarge.merge(LetterStyle), color = if (i == bubble.chosen) SafetyColor.Forest else SafetyColor.Ink) }
        }
    }
}

/** Starts when the key has been down for a while. Slide to choose, lift to take it, move well away to keep the letter. */
private suspend fun AwaitPointerEventScope.chooseAlternate(options: List<String>, key: Rect, room: Float, typing: Typing, view: View) {
    val step = OptionWidth.toPx().coerceAtMost((room - 8.dp.toPx()) / options.size)   // eight just fit on the smallest phone
    // The first choice is right above the finger. Near the right edge the row moves over to fit.
    val first = (key.center.x - step / 2).coerceAtMost(room - step * options.size - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())
    val start = ((key.center.x - first) / step).toInt().coerceIn(options.indices)
    // The most likely ones come first in the list, so they go nearest to the finger, wherever in the row that is.
    val shown = options.indices.sortedBy { abs(it - start) }.zip(options).sortedBy { it.first }.map { it.second }
    var chosen = start
    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    typing.bubble.value = Bubble(shown, chosen, key, first, step)
    try {
        while (true) {
            val change = awaitPointerEvent().changes.first()
            change.consume()
            if (!change.pressed) break
            val away = change.position.y > key.height * 1.6f || change.position.y < -key.height * 2.5f
            val now = if (away) -1 else ((key.left + change.position.x - first) / step).toInt().coerceIn(shown.indices)
            if (now != chosen) {
                chosen = now
                if (now >= 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                typing.bubble.value = Bubble(shown, chosen, key, first, step)
            }
        }
        shown.getOrNull(chosen)?.let(typing::swap)
    } finally {
        typing.bubble.value = null   // also when the keyboard goes away under the finger
    }
}

/**
 * A key acts when the finger lands, not when it lifts. Fast typists press the next key before letting go of the
 * last one, and acting on release would swap those two letters.
 */
@Composable
private fun KeyBox(
    spoken: String, modifier: Modifier, fill: Color, onHold: (() -> Unit)? = null,
    face: String = "", typing: Typing? = null, quick: Boolean = true, onPress: () -> Unit, content: @Composable () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val press by rememberUpdatedState(onPress)
    val hold by rememberUpdatedState(onHold)
    val now by rememberUpdatedState(face)
    val view = LocalView.current
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { place = it }
            .clearAndSetSemantics {
                contentDescription = spoken
                if (typing != null) customActions = Alternates.of(face).map { CustomAccessibilityAction(Spoken.of(it)) { typing.type(it); true } }
                role = Role.Button
                if (quick) testTag = Spoken.KEY
                onClick { press(); true }
                hold?.let { more -> onLongClick("Delete a word") { more(); true } }   // only Delete has one
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    val options = if (typing == null) emptyList() else Alternates.of(now)   // before shift changes the face
                    press()
                    val repeat = hold
                    if (typing != null && options.isNotEmpty()) {
                        val mine = typing.state.strokes
                        val lifted = withTimeoutOrNull(HOLD_MS) { waitForUpOrCancellation(); true } ?: false
                        val at = place?.takeIf { it.isAttached }
                        // Not when another key was typed meanwhile: then the last letter is no longer ours to take back.
                        if (!lifted && at != null && typing.state.strokes == mine) {
                            chooseAlternate(options, at.boundsInRoot(), at.findRootCoordinates().size.width.toFloat(), typing, view)
                        } else if (!lifted) {
                            waitForUpOrCancellation()
                        }
                    } else if (repeat == null) {
                        waitForUpOrCancellation()
                    } else {
                        // Delete: letter by letter after a short wait, then word by word.
                        var wait = 420L
                        var times = 0
                        while (true) {
                            val lifted = withTimeoutOrNull(wait) { waitForUpOrCancellation(); true } ?: false
                            if (lifted) break
                            if (++times < 18) press() else repeat()
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
private fun SpaceKey(modifier: Modifier, typing: Typing) {
    var pressed by remember { mutableStateOf(false) }
    val view = LocalView.current
    Box(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = "Space"
                testTag = Spoken.KEY
                role = Role.Button
                onClick { typing.type(" "); true }
                onLongClick("Switch keyboard") { typing.keys.switchKeyboard(); true }
            }
            .pointerInput(typing) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    typing.type(" ")
                    val mine = typing.state.strokes
                    val up = withTimeoutOrNull(550) { waitForUpOrCancellation(); true }
                    if (up == null && typing.state.strokes == mine) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        typing.delete()
                        typing.keys.switchKeyboard()
                    }
                    if (up == null) waitForUpOrCancellation()
                    pressed = false
                }
            },
    ) {
        KeyFace(pressed, SafetyColor.Key) { Text("space", style = SafetyType.titleSmall.copy(fontSize = (if (LocalLargerText.current) 18 else 16).sp, fontWeight = null), color = SafetyColor.Ink) }
    }
}
