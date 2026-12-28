package app.safetykeyboard.ui.components

import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.AdviceIcon
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

// ── Touch and focus ───────────────────────────────────────────────────────────────────────────────

/** Keyboard and switch-access focus: a 3 dp outline with a 3 dp gap. [inside] is for a row that fills a card, where there is no room around it. */
fun Modifier.focusRing(source: MutableInteractionSource, shape: Shape, colour: Color = Color.Unspecified, inside: Boolean = false): Modifier = composed {
    val line = if (colour.isSpecified) colour else SafetyColor.Accent
    val focused by source.collectIsFocusedAsState()
    if (!focused) return@composed this
    drawWithContent {
        drawContent()
        val gap = (if (inside) (-3).dp else 4.5.dp).toPx()   // gap + half of the line
        val outline = shape.createOutline(Size(size.width + gap * 2, size.height + gap * 2), layoutDirection, this)
        translate(-gap, -gap) { drawOutline(outline, line, style = Stroke(3.dp.toPx())) }
    }
}

/** Every tappable surface: 48 dp or more, and scales to 96% while it is held down, and springs back. */
fun Modifier.pressable(
    shape: Shape,
    enabled: Boolean = true,
    role: Role = Role.Button,
    label: String? = null,
    source: MutableInteractionSource? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val touches = source ?: remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, if (pressed) SafetyMotion.press else SafetyMotion.release, label = "press")
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .focusRing(touches, shape)
        .clickable(touches, indication = null, enabled = enabled, role = role, onClickLabel = label, onClick = onClick)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
}

// ── Buttons ───────────────────────────────────────────────────────────────────────────────────────

enum class ButtonKind { Primary, Secondary, Strong, Outline, OnDark }

@Composable
fun SafetyButton(
    label: String,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    small: Boolean = false,
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill = when {
        !enabled -> SafetyColor.Line
        kind == ButtonKind.Primary -> if (pressed) SafetyColor.GreenPressed else SafetyColor.Green
        kind == ButtonKind.Secondary -> if (pressed) SafetyColor.Line else SafetyColor.Card
        kind == ButtonKind.Strong -> SafetyColor.Accent
        kind == ButtonKind.OnDark -> Color.White.copy(alpha = if (pressed) .18f else .12f)
        else -> Color.Transparent
    }
    val ink = when {
        !enabled -> SafetyColor.Grey
        kind == ButtonKind.Strong -> SafetyColor.OnAccent
        kind == ButtonKind.OnDark -> SafetyColor.White
        kind == ButtonKind.Primary -> SafetyColor.Forest
        else -> SafetyColor.Title
    }
    Row(
        modifier
            .pressable(SafetyShape.Pill, enabled, source = source, onClick = onClick)
            .heightIn(min = (if (small) 48.dp else 56.dp) + if (LocalLargerText.current) 4.dp else 0.dp)
            .background(fill, SafetyShape.Pill)
            .then(if (kind == ButtonKind.Outline) Modifier.border(2.dp, SafetyColor.Accent, SafetyShape.Pill) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(if (small) 8.dp else 12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(if (small) 20.dp else 24.dp), ink)
        Text(label, style = if (small) SafetyType.titleSmall else SafetyType.titleMedium, color = ink, textAlign = TextAlign.Center)
        if (busy) Hopping(ink)
    }
}

/** An underlined text button. The line is drawn, so its weight and distance match the design at every size. */
@Composable
fun TextLink(label: String, modifier: Modifier = Modifier, style: TextStyle = SafetyType.titleMedium, onClick: () -> Unit) {
    val ink = SafetyColor.Title
    Box(modifier.pressable(SafetyShape.Field, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            label, style = style, color = ink,
            modifier = Modifier.drawBehind {
                val y = size.height - 1.dp.toPx()
                drawLine(ink, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            },
        )
    }
}

@Composable
fun CircleButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, fill: Color = SafetyColor.Card, size: Dp = 48.dp, onClick: () -> Unit) {
    Box(
        modifier.pressable(CircleShape, onClick = onClick).size(size).background(fill, CircleShape).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(24.dp), SafetyColor.on(fill)) }
}

@Composable
fun BackButton(modifier: Modifier = Modifier, onClick: () -> Unit) = CircleButton(SafetyIcons.Back, "Back", modifier, onClick = onClick)

/** A round chip behind an icon, always 44 dp. It is mint on a page and as light as the page in a mint card. */
@Composable
fun IconChip(icon: ImageVector, modifier: Modifier = Modifier, fill: Color = if (LocalPlace.current == Place.Card) SafetyColor.Page else SafetyColor.Card) {
    Box(modifier.size(44.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), SafetyColor.on(fill))
    }
}

@Composable
fun RiskChip(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier.background(SafetyColor.Warn, SafetyShape.Pill).padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), SafetyColor.Title)
        Text(label, style = SafetyType.titleSmall, color = SafetyColor.Title)
    }
}

// ── Text ──────────────────────────────────────────────────────────────────────────────────────────

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    DisplayText(text, modifier.semantics { heading() }, style = SafetyType.titleLarge, color = SafetyColor.Title)

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) =
    DisplayText(text, modifier.semantics { heading() }, style = SafetyType.headlineLarge, color = SafetyColor.Title)

/** The top of every page: what it is called, and a sentence about it. */
@Composable
fun PageTop(title: String, intro: String? = null) = Column {
    ScreenTitle(title)
    if (intro != null) Text(intro, Modifier.padding(top = SafetySpace.s), style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(SafetySpace.xl))
}

/** A heading with air above it, and a [link] if there is more to see. Rows bring air of their own, so only a [card] needs some below. */
@Composable
fun Section(title: String, top: Dp = SafetySpace.section, card: Boolean = false, link: String? = null, onLink: () -> Unit = {}) = Column {
    Spacer(Modifier.height(top))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(title, Modifier.weight(1f))
        if (link != null) TextLink(link, Modifier.withoutHeight(), style = SafetyType.titleSmall, onClick = onLink)
    }
    if (card) Spacer(Modifier.height(SafetySpace.m))
}

/** Does not count for the height of its row. A small link keeps its 48 dp for the finger, and the page keeps its rhythm. */
private fun Modifier.withoutHeight() = layout { measurable, constraints ->
    val link = measurable.measure(constraints.copy(minHeight = 0))
    layout(link.width, 0) { link.place(0, -link.height / 2) }
}

/** A title with one line of help under it: the text half of every row in the app. If it needs two lines, they are about as long. */
@Composable
fun TwoLines(title: String, help: String?, modifier: Modifier = Modifier, helpColour: Color = SafetyColor.Grey) {
    Column(modifier) {
        WholeWords(title, SafetyType.titleMedium, SafetyColor.Ink)
        if (help != null) WholeWords(help, SafetyType.bodySmall, helpColour)
    }
}

// ── Rows ──────────────────────────────────────────────────────────────────────────────────────────

/** Where the words start in a row that begins with a picture, whether that is a chip of 44 or a face of 48. */
private val TextStart = 60.dp

/** What a row lies on. In a card its words stay clear of the sides. */
private enum class Place(val inset: Dp) { Page(0.dp), Card(20.dp), Outline(20.dp) }

private val LocalPlace = staticCompositionLocalOf { Place.Page }

/**
 * A row gets a little darker while a finger is on it. It does not shrink as a button does, or the lines above and below it
 * would seem to move. In a card the colour fills the whole width. On a page it reaches 12 dp past the words.
 */
private fun Modifier.rowTouch(touches: MutableInteractionSource): Modifier = composed {
    val place = LocalPlace.current
    val inCard = place != Place.Page
    val pressed by touches.collectIsPressedAsState()
    val tint by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 60 else 240), label = "row")
    val colour = if (place == Place.Card) SafetyColor.Line else SafetyColor.Card
    this
        .drawBehind {
            if (tint == 0f) return@drawBehind
            val past = if (inCard) 0f else 12.dp.toPx()
            drawRoundRect(colour, Offset(-past, 0f), Size(size.width + 2 * past, size.height), CornerRadius(if (inCard) 0f else 16.dp.toPx()), alpha = tint)
        }
        .focusRing(touches, SafetyShape.Field, inside = inCard)
}

/** The line between two rows. It starts where the words start: [picture] says that the rows begin with a chip or a face. */
@Composable
fun Divider(modifier: Modifier = Modifier, picture: Boolean = false) =
    Box(modifier.padding(start = LocalPlace.current.inset + if (picture) TextStart else 0.dp).fillMaxWidth().height(1.dp).background(SafetyColor.Line))

/** A row that only says something. A longer text starts level with the top of its chip. */
@Composable
fun InfoRow(icon: ImageVector, title: String, text: String? = null, air: Dp = SafetySpace.row) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = LocalPlace.current.inset, vertical = air).semantics(mergeDescendants = true) {},
        verticalAlignment = if (text == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        Box(Modifier.width(TextStart)) { AdviceIcon(icon) }
        TwoLines(title, text, Modifier.weight(1f))
    }
}

/** One step of several. Its number stands where other rows have a picture. */
@Composable
fun StepRow(number: Int, title: String, text: String) = Row(Modifier.fillMaxWidth().padding(vertical = SafetySpace.s).semantics(mergeDescendants = true) {}) {
    Box(Modifier.width(TextStart)) {
        Box(Modifier.size(44.dp).background(SafetyColor.Card, CircleShape), Alignment.Center) { Text("$number", style = SafetyType.titleMedium, color = SafetyColor.Title) }
    }
    TwoLines(title, text, Modifier.weight(1f))
}

/** A row that leads somewhere. */
@Composable
fun LinkRow(
    title: String,
    help: String?,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier.rowTouch(source).clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .fillMaxWidth().padding(horizontal = LocalPlace.current.inset, vertical = SafetySpace.row),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) Box(Modifier.width(TextStart)) { leading() }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WholeWords(title, SafetyType.titleMedium, SafetyColor.Ink, Modifier.weight(1f))
                if (trailing != null && roomForTwo()) Text(trailing, style = SafetyType.bodySmall, color = SafetyColor.Grey)
            }
            if (help != null) WholeWords(help, SafetyType.bodySmall, SafetyColor.Grey)
            if (trailing != null && !roomForTwo()) Text(trailing, style = SafetyType.bodySmall, color = SafetyColor.Grey)
        }
        Spacer(Modifier.width(8.dp))
        Icon(SafetyIcons.Chevron, null, Modifier.size(24.dp).offset(x = 2.dp), SafetyColor.Title)
    }
}

/** A row that opens to say more, so that a page shows only the short of it. */
@Composable
fun FoldRow(title: String, help: String?, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val still = LocalReducedMotion.current
    val turn by animateFloatAsState(if (open) 270f else 90f, if (still) snap() else tween(240, easing = SafetyMotion.Emphasised), label = "fold")
    val source = remember { MutableInteractionSource() }
    val inset = LocalPlace.current.inset
    Column(modifier) {
        Row(
            Modifier.rowTouch(source).clickable(source, indication = null, role = Role.Button, onClickLabel = if (open) "Show less" else "Show more") { open = !open }
                .semantics { stateDescription = if (open) "Open" else "Closed" }.fillMaxWidth().padding(horizontal = inset, vertical = SafetySpace.row),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Box(Modifier.width(TextStart)) { leading() }
            TwoLines(title, help, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Icon(SafetyIcons.Chevron, null, Modifier.size(24.dp).graphicsLayer { rotationZ = turn }, SafetyColor.Title)
        }
        val more = @Composable { Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, bottom = 20.dp), content = content) }
        if (still) {
            if (open) more()
        } else AnimatedVisibility(open, enter = expandVertically(tween(280, easing = SafetyMotion.Emphasised)) + fadeIn(tween(200, 80)), exit = shrinkVertically(tween(240, easing = SafetyMotion.Emphasised)) + fadeOut(tween(120))) { more() }
    }
}

/** A mint card that holds rows, with a line between each pair. */
@Composable
fun RowCard(modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) = CompositionLocalProvider(LocalPlace provides Place.Card) {
    Column(modifier.fillMaxWidth().clip(SafetyShape.Card).background(SafetyColor.Card)) {
        rows.forEachIndexed { i, row ->
            if (i > 0) Divider()
            row()
        }
    }
}

/** The same with an outline. For words that explain the card above it. */
@Composable
fun OutlineCard(content: @Composable ColumnScope.() -> Unit) = CompositionLocalProvider(LocalPlace provides Place.Outline) {
    Column(Modifier.fillMaxWidth().clip(SafetyShape.Card).border(1.5.dp, SafetyColor.Line, SafetyShape.Card), content = content)
}

private class Listed<T>(val id: Any, item: T, there: Boolean) {
    var item by mutableStateOf(item)
    val state = MutableTransitionState(there).apply { targetState = true }
}

/** Rows that begin with a picture. One that is added opens up between its neighbours, and one that goes closes behind itself. */
@Composable
fun <T : Any> Rows(items: List<T>, id: (T) -> Any = { it }, row: @Composable (T) -> Unit) {
    val still = LocalReducedMotion.current
    val shown = remember { mutableStateListOf<Listed<T>>().apply { addAll(items.map { Listed(id(it), it, there = true) }) } }
    LaunchedEffect(items) {
        val before = shown.toList()
        val now = items.map { item -> before.firstOrNull { it.id == id(item) }?.also { it.item = item } ?: Listed(id(item), item, there = still) }.toMutableList()
        now.forEach { it.state.targetState = true }
        // Whatever has gone stays behind the same neighbour until it has closed.
        before.forEachIndexed { i, gone -> if (!still && gone !in now) now.add(now.indexOf(before.getOrNull(i - 1)) + 1, gone.also { it.state.targetState = false }) }
        shown.clear()
        shown += now
    }
    Column {
        shown.forEachIndexed { i, one ->
            key(one.id) {
                AnimatedVisibility(
                    one.state,
                    enter = expandVertically(tween(280, easing = SafetyMotion.Emphasised)) + fadeIn(tween(200, 80)),
                    exit = shrinkVertically(tween(280, easing = SafetyMotion.Emphasised)) + fadeOut(tween(120)),
                ) {
                    Column {
                        if (i > 0) Divider(picture = true)
                        row(one.item)
                    }
                }
                if (one.state.isIdle && !one.state.currentState) LaunchedEffect(Unit) { shown.remove(one) }
            }
        }
    }
}

// ── Controls ──────────────────────────────────────────────────────────────────────────────────────

/**
 * The picture of a switch, as on an iPhone: 51 x 31, with a knob of 27. The row around it takes the tap, so the whole row
 * is the target. The knob gets wider while a finger is on that row.
 */
@Composable
fun SwitchGlyph(on: Boolean, touches: InteractionSource, modifier: Modifier = Modifier) {
    val still = LocalReducedMotion.current
    val pressed by touches.collectIsPressedAsState()
    val at by animateFloatAsState(if (on) 1f else 0f, if (still) snap() else SafetyMotion.toggle(), label = "knob")
    val wide by animateDpAsState(if (pressed && !still) 32.dp else 27.dp, SafetyMotion.toggle(), label = "knob width")
    val off = SafetyColor.SwitchOff
    val knob = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    Box(
        modifier.size(51.dp, 31.dp).drawBehind {
            drawRoundRect(lerp(off, SafetyColor.SwitchOn, at.coerceIn(0f, 1f)), cornerRadius = CornerRadius(size.height / 2))
            val gap = 2.dp.toPx()
            // It stretches on its way across, like a drop.
            val wide = wide.toPx() + 28.dp.toPx() * (at * (1 - at)).coerceAtLeast(0f)
            val room = size.width - 2 * gap - wide
            val left = gap + room * if (layoutDirection == LayoutDirection.Rtl) 1 - at else at
            knob.color = android.graphics.Color.WHITE
            knob.setShadowLayer(3.dp.toPx(), 0f, 2.dp.toPx(), Color.Black.copy(alpha = .22f).toArgb())
            val round = size.height / 2 - gap
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(left, gap, left + wide, size.height - gap, round, round, knob) }
            val tick = 15.dp.toPx()
            translate(left + (wide - tick) / 2, (size.height - tick) / 2) {
                inset(0f, 0f, size.width - tick, size.height - tick) { tick(((at - .45f) / .55f).coerceIn(0f, 1f), Color(0xFF1C7A37), 3f) }
            }
        },
    )
}

@Composable
fun SwitchRow(title: String, help: String?, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .rowTouch(source)
            .toggleable(on, source, indication = null, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            }
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = LocalPlace.current.inset, vertical = SafetySpace.row),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TwoLines(title, help, Modifier.weight(1f))
        SwitchGlyph(on, source)
    }
}

/** Side by side, or one above the other when the words are too long for that. */
@Composable
fun <T> SegmentedControl(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val still = LocalReducedMotion.current
    val measurer = rememberTextMeasurer()
    val style = SafetyType.titleMedium
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val slide by animateFloatAsState(index.toFloat(), if (still) snap() else SafetyMotion.toggle(), label = "segment")
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxWidth().selectableGroup()) {
        val room = constraints.maxWidth / options.size - with(LocalDensity.current) { 20.dp.roundToPx() }
        val stacked = options.any { measurer.measure(it.second, style, softWrap = false).size.width > room }

        @Composable
        fun Option(option: Pair<T, String>, modifier: Modifier) {
            val source = remember { MutableInteractionSource() }
            Box(
                modifier
                    .focusRing(source, SafetyShape.Pill)
                    .selectable(option.first == selected, source, indication = null, role = Role.RadioButton) {
                        if (option.first != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(option.first)
                    }
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) { Text(option.second, style = style, color = if (option.first == selected) SafetyColor.Forest else SafetyColor.Title, maxLines = 1) }
        }

        val shape = if (stacked) RoundedCornerShape(28.dp) else SafetyShape.Pill
        Box(
            Modifier.fillMaxWidth().background(SafetyColor.Card, shape).padding(4.dp).drawBehind {
                val slot = if (stacked) Size(size.width, size.height / options.size) else Size(size.width / options.size, size.height)
                val at = if (stacked) Offset(0f, slot.height * slide) else Offset(slot.width * slide, 0f)
                drawRoundRect(SafetyColor.Green, at, slot, CornerRadius(slot.height / 2))
            },
        ) {
            if (stacked) Column { for (option in options) Option(option, Modifier.fillMaxWidth()) }
            else Row { for (option in options) Option(option, Modifier.weight(1f)) }
        }
    }
}

/** A face for somebody without a photo. The colour goes with the person ([id]), so it stays the same when others come and go. */
@Composable
fun Avatar(name: String, id: String, modifier: Modifier = Modifier) {
    val fill = listOf(SafetyColor.Green, SafetyColor.Yellow, SafetyColor.Line)[id.hashCode().mod(3)]
    Box(modifier.size(48.dp).background(fill, SafetyShape.Avatar), contentAlignment = Alignment.Center) {
        val initial = name.trim().firstOrNull()?.uppercase()
        if (initial == null) Icon(SafetyIcons.Person, null, Modifier.size(24.dp), SafetyColor.on(fill))
        else DisplayText(initial, style = SafetyType.titleLarge, color = SafetyColor.on(fill))
    }
}

/** Keeps phones in one column and stops lines growing too long to read on tablets. */
val ReadingWidth = 560.dp
