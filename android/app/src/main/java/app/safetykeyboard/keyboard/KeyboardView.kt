package app.safetykeyboard.keyboard

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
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
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyTransitions
import app.safetykeyboard.ui.theme.SafetyType
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.launch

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
    val typing = remember(state, keys) { Typing(state, keys) }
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
            KeyRows(typing, Modifier.widthIn(max = 720.dp).padding(top = if (state.card == null) 8.dp else 0.dp))
        }
        GlideRibbon(typing.trail, origin, Modifier.matchParentSize())
        typing.bubble?.let { HoldBubble(it, origin) }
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
    // These words are large already. With Android's largest text they would push the buttons out of sight.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) { Column(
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
                    if (nudge.icon == SafetyIcons.ShieldCheck) Mascot(Modifier.height(44.dp), Mood.Careful, whole = false)
                    else Box(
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
    } }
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
private fun KeyRows(typing: Typing, modifier: Modifier = Modifier) {
    val state = typing.state
    // A phone on its side has little height. The keys get lower, so that the chat above them can still be read.
    val low = LocalWindowInfo.current.containerDpSize.height < 480.dp
    val height = (if (low) 36.dp else if (LocalLargerText.current) 48.dp else 44.dp) + RowGap
    // Letters already have a size of their own. Android's font scale may still nudge them, but not off their keys.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Column(modifier.fillMaxWidth().semantics { isTraversalGroup = true; paneTitle = state.pageName }.padding(horizontal = 8.dp - KeyGap / 2)) {
            // The card needs the room more than the words and the extra row do. Everything below stays where it was.
            state.suggestions?.takeIf { state.card == null }?.let { WordStrip(it, state.notice, typing, (if (low) 34.dp else 40.dp) + RowGap) }
            if (state.card == null && !low && state.layer != Layer.Emoji) Row(Modifier.height(40.dp + RowGap)) {
                if (state.layer == Layer.Letters) IconKey(SafetyIcons.Smile, "Emoji", Modifier.weight(1f)) { state.openEmoji() }
                for (k in state.extras) {
                    if (state.layer != Layer.Letters || (k != "," && k != ".")) LetterKey(k, typing)
                }
            }
            when (state.layer) {
                Layer.Numbers -> NumberRows(typing, height)
                Layer.Emoji -> EmojiRows(typing, height, groups = state.card == null && !low)
                else -> TextRows(typing, height, low)
            }
        }
    }
}

/** What every key that types or deletes goes through, and what is drawn over the keys while a finger is down. */
@Stable
private class Typing(val state: KeyboardState, val keys: Keys) {
    var bubble by mutableStateOf<Bubble?>(null)

    /** The finger that is writing a word. */
    var trail by mutableStateOf<Trail?>(null)

    /** Where the letters a to z are. */
    val places = arrayOfNulls<LayoutCoordinates>(26)

    fun type(text: String) {
        finish()
        state.struck()
        state.typed(text)   // first, because the keyboard may ask for a capital as soon as it has typed
        keys.type(text)
    }

    fun delete() {
        finish()
        state.struck()
        keys.delete()
    }

    fun takeBackSpace() {
        finish()
        state.struck()
        keys.takeBackSpace()
    }

    fun deleteWord() {
        finish()
        state.struck()
        keys.deleteWord()
    }

    fun enter() {
        finish()
        keys.enter()
    }

    /** The letter is there already. Take it back and put the chosen sign in its place. */
    fun swap(text: String) {
        delete()
        type(text)
    }

    /** The finger has written its word. Or the other thumb is typing on already, and then the word comes first. */
    fun finish() {
        val path = trail ?: return
        trail = null
        val letters = FloatArray(2 * places.size)
        places.forEachIndexed { i, place ->
            val key = place?.takeIf { it.isAttached }?.boundsInRoot() ?: return
            letters[2 * i] = key.center.x
            letters[2 * i + 1] = key.center.y
        }
        state.struck()
        keys.glide(path.letter, GlidePath(path.points(), letters, path.unit))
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
                    Suggestion.Kind.Fix, Suggestion.Kind.Other -> "Change to ${choice.word}"
                    else -> "Suggestion, ${choice.word}"
                }
            }
            .padding(horizontal = 6.dp),
        Alignment.Center,
    ) {
        val fix = choice.kind == Suggestion.Kind.Fix
        // A long word gets smaller. With its middle cut out, "tom…ow" would leave people guessing.
        BasicText(
            if (choice.kind == Suggestion.Kind.Typed) "“${choice.word}”" else choice.word, Modifier.clearAndSetSemantics {},
            style = SafetyType.titleSmall.copy(fontWeight = if (fix) FontWeight.Bold else FontWeight.Medium, color = SafetyColor.Ink),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(9.sp, (if (LocalLargerText.current) 20 else 17).sp, 1.sp),
        )
    }
}

@Composable
private fun TextRows(typing: Typing, height: Dp, low: Boolean) {
    val state = typing.state
    val (top, middle, bottom) = state.rows
    // A finger that slides away from a letter at the edge, such as p, is not going back a page.
    val edges = Modifier.height(height).then(if (state.glides && state.layer == Layer.Letters) Modifier.systemGestureExclusion() else Modifier)
    Row(edges) { for (k in top) LetterKey(state.face(k), typing) }
    Row(edges) {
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
        val punctuation = state.layer == Layer.Letters && !low
        if (punctuation) LetterKey(",", typing)
        val third = Modifier.width(48.dp + KeyGap)
        if (state.layer == Layer.Letters) KeyBox("Keynilo", third, SafetyColor.KeyFunction, quick = false, onPress = typing.keys::shield) {
            Mascot(Modifier.height(30.dp), alive = false, whole = false)
        }
        else IconKey(SafetyIcons.Smile, "Emoji", third) { state.openEmoji() }
        SpaceKey(Modifier.weight(if (low) 5f else if (punctuation) 3f else 1f), typing)
        // On its side there is no room for the punctuation row. Hold this one for the rest.
        if (punctuation || (low && state.layer == Layer.Letters)) LetterKey(".", typing)
        EnterKey(typing)
    }
}

@Composable
private fun NumberRows(typing: Typing, height: Dp) {
    val state = typing.state
    for (row in state.rows) Row(Modifier.height(height)) { for (k in row) LetterKey(k, typing) }
    Row(Modifier.height(height)) {
        LetterKey(state.numberExtra, typing)
        LetterKey("0", typing)
        IconKey(SafetyIcons.Backspace, "Delete", Modifier.weight(1f), onHold = typing::deleteWord, onPress = typing::delete)
    }
    Row(Modifier.height(height)) {
        IconKey(SafetyIcons.Swap, "Change keyboard", Modifier.width(50.dp + KeyGap), quick = false, onPress = typing.keys::switchKeyboard)
        WordKey("#+=", "Symbols", Modifier.width(55.dp + KeyGap), small = true) { state.toggleSymbols() }
        SpaceKey(Modifier.weight(1f), typing)
        EnterKey(typing)
    }
}

/** To the symbols, and back to the letters, or to the number pad in a number box. */
@Composable
private fun HomeKey(state: KeyboardState) {
    val (word, spoken) = when {
        state.layer == Layer.Letters -> "?123" to "Numbers and symbols"
        state.home == Layer.Numbers -> "123" to "Numbers"
        else -> "ABC" to "Letters"
    }
    WordKey(word, spoken, Modifier.width(55.dp + KeyGap)) { state.toggleSymbols() }
}

@Composable
private fun EmojiRows(typing: Typing, height: Dp, groups: Boolean) {
    val grid = rememberLazyGridState()
    if (groups) EmojiGroups(grid)
    LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxWidth().height(height * 3), grid, contentPadding = PaddingValues(bottom = RowGap)) {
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
        HomeKey(typing.state)
        SpaceKey(Modifier.weight(1f), typing)
        IconKey(SafetyIcons.Backspace, "Delete", Modifier.width(50.dp + KeyGap), onHold = typing::deleteWord, onPress = typing::delete)
        EnterKey(typing)
    }
}

/** The first picture of every group. A tap jumps there, and the group that is on the screen has a lighter key. */
@Composable
private fun EmojiGroups(grid: LazyGridState) {
    val scope = rememberCoroutineScope()
    val starts = remember { Emoji.groups.runningFold(0) { at, group -> at + group.faces.size } }
    val current by remember(grid) {
        derivedStateOf {
            val end = !grid.canScrollForward && grid.canScrollBackward   // the last group may be too short to reach the top
            if (end) Emoji.groups.lastIndex else Emoji.groups.indices.last { starts[it] <= grid.firstVisibleItemIndex + 1 }
        }
    }
    Row(Modifier.height(40.dp + RowGap).semantics { isTraversalGroup = true }) {
        Emoji.groups.forEachIndexed { i, group ->
            KeyBox(group.name, Modifier.weight(1f), if (i == current) SafetyColor.Key else SafetyColor.KeyFunction, quick = false, onPress = { scope.launch { grid.scrollToItem(starts[i]) } }) {
                Text(group.faces.first(), fontSize = 20.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun EnterKey(typing: Typing) {
    val word = typing.state.enterLabel
    val spoken = if (word == "…") "Checking" else word.replaceFirstChar(Char::uppercase)
    WordKey(word, spoken, Modifier.width(74.dp + KeyGap), quick = false, onPress = typing::enter)   // never sent by lifting a finger
}

private val LetterStyle = TextStyle(fontSize = 25.sp, lineHeight = 30.sp, letterSpacing = 0.em)

@Composable
private fun RowScope.LetterKey(face: String, typing: Typing) {
    // What the top row gives when it is held down. Nobody would guess it otherwise.
    val number = if (typing.state.layer == Layer.Letters) Alternates.of(face).firstOrNull()?.takeIf { it.single().isDigit() } else null
    KeyBox(Spoken.of(face), Modifier.weight(1f), SafetyColor.Key, face = face, typing = typing, onPress = { typing.type(face) }) {
        if (number != null) Box(Modifier.fillMaxSize().padding(end = 4.dp, top = 1.dp), Alignment.TopEnd) {
            Text(number, style = SafetyType.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp), color = SafetyColor.Grey)
        }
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

/** The last part of that wait, apart from the rest: the moves of a finger come in with the pictures on the screen, so they are often a little late. */
private const val LATE_MS = 40L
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

/**
 * Starts when the key has been down for a while. Slide to choose, lift to take it, move well away to keep the letter. True when
 * there is nothing to choose, because [slid] saw that the finger was on its way to other letters: a busy phone hears of that late.
 */
private suspend fun AwaitPointerEventScope.chooseAlternate(options: List<String>, key: Rect, room: Float, typing: Typing, view: View, slid: (PointerInputChange) -> Boolean): Boolean {
    val step = OptionWidth.toPx().coerceAtMost((room - 8.dp.toPx()) / options.size)   // eight just fit on the smallest phone
    // The first choice is right above the finger. Near the right edge the row moves over to fit.
    val first = (key.center.x - step / 2).coerceAtMost(room - step * options.size - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())
    val start = ((key.center.x - first) / step).toInt().coerceIn(options.indices)
    // The most likely ones come first in the list, so they go nearest to the finger, wherever in the row that is.
    val shown = options.indices.sortedBy { abs(it - start) }.zip(options).sortedBy { it.first }.map { it.second }
    var chosen = start
    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    typing.bubble = Bubble(shown, chosen, key, first, step)
    try {
        while (true) {
            val change = awaitPointerEvent().changes.first()
            if (slid(change)) return true
            change.consume()
            if (!change.pressed) break
            val away = change.position.y > key.height * 1.6f || change.position.y < -key.height * 2.5f
            val now = if (away) -1 else ((key.left + change.position.x - first) / step).toInt().coerceIn(shown.indices)
            if (now != chosen) {
                chosen = now
                if (now >= 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                typing.bubble = Bubble(shown, chosen, key, first, step)
            }
        }
        shown.getOrNull(chosen)?.let(typing::swap)
        return false
    } finally {
        typing.bubble = null   // also when the keyboard goes away under the finger
    }
}

// ── Sliding from letter to letter ─────────────────────────────────────────────────────────────────

/** Where a finger has been since it landed on the key of this [letter], in pixels from the corner of the window. */
@Stable
private class Trail(val letter: String, private val key: Rect) {
    private var spots = FloatArray(200)

    /** How many points there are. The ribbon is drawn again when this changes. */
    var size by mutableIntStateOf(0)
        private set

    val unit = minOf(key.width, key.height)

    fun at(i: Int) = Offset(spots[2 * i], spots[2 * i + 1])
    fun points() = spots.copyOf(2 * size)

    /** Adds the last moves of the finger. True when it was too far away for a tap at some time before [by], even if we only hear of it now. */
    fun follow(finger: PointerInputChange, by: Long = Long.MAX_VALUE): Boolean {
        var slid = false
        for (past in finger.historical) slid = add(past.position) && past.uptimeMillis < by || slid   // a screen sees more than one move for every picture that it shows
        return add(finger.position) && finger.uptimeMillis < by || slid
    }

    /** True when this is well away from where the finger landed, and not on that key any more. Anything less is a tap that slipped a little. */
    private fun add(spot: Offset): Boolean {
        if (2 * size == spots.size) spots = spots.copyOf(2 * spots.size)
        val at = key.topLeft + spot
        spots[2 * size] = at.x
        spots[2 * size + 1] = at.y
        size++
        return !key.contains(at) && (at - at(0)).getDistance() > Glide.STARTS * unit
    }
}

/** True as soon as the finger slides too far for a tap, false when it lifts before that. */
private suspend fun AwaitPointerEventScope.slides(finger: PointerId, trail: Trail): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == finger }
        if (change == null || !change.pressed) return false
        if (trail.follow(change)) return true
    }
}

/** The key where the finger landed hears of all its moves, wherever it goes. */
private suspend fun AwaitPointerEventScope.glide(finger: PointerId, trail: Trail, typing: Typing) {
    typing.trail = trail
    try {
        while (typing.trail === trail) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == finger } ?: break
            if (!change.pressed && change.isConsumed) break   // Android took the finger away for something else
            trail.follow(change)
            if (!change.pressed) typing.finish()
            change.consume()
        }
    } finally {
        if (typing.trail === trail) typing.trail = null
    }
}

private val RibbonLength = 220.dp
private val RibbonWidth = 10.dp
private const val RIBBON_STEPS = 55

/** The last part of the way, from the finger backwards in even steps. The corners are a little rounder than they were, as with a brush. */
private fun Trail.tail(step: Float): List<Offset> {
    var from = at(size - 1)
    val spots = arrayListOf(from)
    var next = step
    var i = size - 1
    while (--i >= 0 && spots.size <= RIBBON_STEPS) {
        val far = (at(i) - from).getDistance()
        while (next <= far) {
            spots += lerp(from, at(i), next / far)
            next += step
        }
        next -= far
        from = at(i)
    }
    return spots.indices.map { spot ->
        val near = minOf(3, spot, spots.lastIndex - spot)
        (spot - near..spot + near).fold(Offset.Zero) { sum, n -> sum + spots[n] } / (2f * near + 1)
    }
}

/** A ribbon behind the finger. It gets thinner towards its end, and tints the keys as a felt pen would, so the letters can still be read. */
@Composable
private fun GlideRibbon(trail: Trail?, origin: Offset, modifier: Modifier) {
    val still = LocalReducedMotion.current
    val dark = LocalPalette.current.dark
    var last by remember { mutableStateOf<Trail?>(null) }
    val strength = remember { Animatable(1f) }
    LaunchedEffect(trail) {
        if (trail == null && last != null && !still) strength.animateTo(0f, tween(200))
        last = trail
        strength.snapTo(1f)
    }
    val shown = trail ?: last ?: return
    Canvas(modifier) {
        val spots = shown.tail(RibbonLength.toPx() / RIBBON_STEPS)
        val ink = Paint().apply {
            blendMode = if (dark) BlendMode.Screen else BlendMode.Multiply
            alpha = strength.value * if (dark) .5f else 1f
        }
        drawIntoCanvas { canvas ->
            // One picture of the whole ribbon, laid over the keys in one go. Otherwise it would be darker where its pieces meet.
            canvas.saveLayer(size.toRect(), ink)
            for (i in 1..spots.lastIndex) drawLine(SafetyColor.Green, spots[i - 1] - origin, spots[i] - origin, RibbonWidth.toPx() * (1 - .8f * i / RIBBON_STEPS), StrokeCap.Round)
            canvas.restore()
        }
    }
}

private fun letterOf(face: String): Char? = face.singleOrNull()?.lowercaseChar()?.takeIf { it in 'a'..'z' }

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
    val letter = letterOf(face)
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned {
                place = it
                if (letter != null) typing?.places?.set(letter - 'a', it)
            }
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
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    val options = if (typing == null) emptyList() else Alternates.of(now)   // before shift changes the face
                    val landed = now
                    press()
                    val repeat = hold
                    if (typing != null && options.isNotEmpty()) {
                        val mine = typing.state.strokes
                        val at = place?.takeIf { it.isAttached }
                        val trail = if (typing.state.glides && letterOf(landed) != null && at != null) Trail(landed, at.boundsInRoot()).also { it.follow(down) } else null
                        suspend fun AwaitPointerEventScope.slid(within: Long): Boolean? = withTimeoutOrNull(within) {
                            if (trail != null) slides(down.id, trail) else false.also { waitForUpOrCancellation() }
                        }
                        // Not when another key was typed meanwhile: then the last letter is no longer ours to take back.
                        fun ours() = at != null && at.isAttached && typing.state.strokes == mine
                        val slid = slid(HOLD_MS - LATE_MS) ?: slid(LATE_MS) ?: if (at != null && ours()) {
                            chooseAlternate(options, at.boundsInRoot(), at.findRootCoordinates().size.width.toFloat(), typing, view) {
                                trail != null && it.id == down.id && trail.follow(it, by = down.uptimeMillis + HOLD_MS)
                            }
                        } else {
                            waitForUpOrCancellation()
                            false
                        }
                        if (slid && trail != null && ours()) {
                            pressed = false
                            glide(down.id, trail, typing)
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

/** Follows the finger until it lifts, or until the other hand types on. */
private suspend fun AwaitPointerEventScope.moveCursor(down: PointerInputChange, typing: Typing, view: View) {
    val mine = typing.state.strokes
    var at = down.position.x + sign(currentEvent.changes.first { it.id == down.id }.position.x - down.position.x) * SlideStarts.toPx()
    val step = SlideStep.toPx()
    while (typing.state.strokes == mine) {
        val finger = currentEvent.changes.firstOrNull { it.id == down.id } ?: return
        while (abs(finger.position.x - at) >= step) {
            val right = finger.position.x > at
            at += if (right) step else -step
            typing.keys.moveCursor(right)
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        finger.consume()
        if (!finger.pressed) return
        awaitPointerEvent()
    }
}

/** How far a finger slides along the space bar before it moves the cursor, and then for every place that it moves. */
private val SlideStarts = 20.dp
private val SlideStep = 9.dp

/** Holding space opens Android's list of keyboards. Sliding along it moves the cursor. Both take the space back. */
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
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    typing.type(" ")
                    val mine = typing.state.strokes
                    // Null when the finger rested on the key, true when it slid along it, false when it lifted.
                    val slid = withTimeoutOrNull(550) {
                        var far = false
                        while (!far) {
                            val finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!finger.pressed) break
                            far = abs(finger.position.x - down.position.x) > SlideStarts.toPx()
                        }
                        far
                    }
                    if (slid != false && typing.state.strokes == mine) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        typing.takeBackSpace()
                        if (slid == true) moveCursor(down, typing, view) else typing.keys.switchKeyboard()
                    }
                    while (currentEvent.changes.any { it.id == down.id && it.pressed }) awaitPointerEvent().changes.forEach { it.consume() }
                    pressed = false
                }
            },
    ) {
        KeyFace(pressed, SafetyColor.Key) { Text("space", style = SafetyType.titleSmall.copy(fontSize = (if (LocalLargerText.current) 18 else 16).sp, fontWeight = null), color = SafetyColor.Ink) }
    }
}
