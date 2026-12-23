package app.safetykeyboard.ui.components

import android.graphics.Paint
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

// ── Touch and focus ───────────────────────────────────────────────────────────────────────────────

/** Keyboard and switch-access focus: a 3 dp outline with a 3 dp gap. */
fun Modifier.focusRing(source: MutableInteractionSource, shape: Shape, colour: Color = Color.Unspecified): Modifier = composed {
    val line = if (colour.isSpecified) colour else SafetyColor.Accent
    val focused by source.collectIsFocusedAsState()
    if (!focused) return@composed this
    drawWithContent {
        drawContent()
        val gap = 4.5.dp.toPx()   // gap + half of the line
        val outline = shape.createOutline(Size(size.width + gap * 2, size.height + gap * 2), layoutDirection, this)
        translate(-gap, -gap) { drawOutline(outline, line, style = Stroke(3.dp.toPx())) }
    }
}

/** Every tappable surface: 48 dp or more, and scales to 97% while it is held down. */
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
    val scale by animateFloatAsState(if (pressed) .97f else 1f, SafetyMotion.press, label = "press")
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

/** A round chip behind an icon. The icon is half as wide as the chip, or 24 dp in the usual 44 to 48 dp sizes. */
@Composable
fun IconChip(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 48.dp, fill: Color = SafetyColor.Card, iconSize: Dp = if (size < 44.dp) 22.dp else 24.dp) {
    Box(modifier.size(size).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(iconSize), SafetyColor.on(fill))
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

@Composable
fun Divider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(SafetyColor.Line))

/** A title with one line of help under it: the text half of every row in the app. */
@Composable
fun TwoLines(title: String, help: String?, modifier: Modifier = Modifier, helpColour: Color = SafetyColor.Grey) {
    Column(modifier) {
        WholeWords(title, SafetyType.titleMedium, SafetyColor.Ink)
        if (help != null) WholeWords(help, SafetyType.bodySmall, helpColour)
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
            val room = size.width - 2 * gap - wide.toPx()
            val left = gap + room * if (layoutDirection == LayoutDirection.Rtl) 1 - at else at
            knob.color = android.graphics.Color.WHITE
            knob.setShadowLayer(3.dp.toPx(), 0f, 2.dp.toPx(), Color.Black.copy(alpha = .22f).toArgb())
            val round = size.height / 2 - gap
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(left, gap, left + wide.toPx(), size.height - gap, round, round, knob) }
        },
    )
}

@Composable
fun SwitchRow(title: String, help: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .focusRing(source, SafetyShape.Field)
            .toggleable(on, source, indication = null, role = Role.Switch, onValueChange = onChange)
            .fillMaxWidth()
            .padding(vertical = 13.5.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TwoLines(title, help, Modifier.weight(1f))
        SwitchGlyph(on, source)
    }
}

/** A row that leads somewhere. */
@Composable
fun LinkRow(
    title: String,
    help: String?,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 13.5.dp,
    leading: (@Composable () -> Unit)? = null,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier.pressable(SafetyShape.Field, onClick = onClick).fillMaxWidth().padding(vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WholeWords(title, SafetyType.titleMedium, SafetyColor.Ink, Modifier.weight(1f))
                if (trailing != null && roomForTwo()) Text(trailing, style = SafetyType.bodySmall, color = SafetyColor.Grey)
            }
            if (help != null) WholeWords(help, SafetyType.bodySmall, SafetyColor.Grey)
            if (trailing != null && !roomForTwo()) Text(trailing, style = SafetyType.bodySmall, color = SafetyColor.Grey)
        }
        Spacer(Modifier.width(if (trailing != null) 10.dp else 8.dp))
        Icon(SafetyIcons.Chevron, null, Modifier.size(24.dp).offset(x = 2.dp), SafetyColor.Title)
    }
}

/** A mint card that holds rows, with a line between each pair. */
@Composable
fun RowCard(modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) {
    Column(modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(horizontal = 20.dp, vertical = 2.dp)) {
        rows.forEachIndexed { i, row ->
            if (i > 0) Divider()
            row()
        }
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
    BoxWithConstraints(modifier.fillMaxWidth().selectableGroup()) {
        val room = constraints.maxWidth / options.size - with(LocalDensity.current) { 20.dp.roundToPx() }
        val stacked = options.any { measurer.measure(it.second, style, softWrap = false).size.width > room }

        @Composable
        fun Option(option: Pair<T, String>, modifier: Modifier) {
            val source = remember { MutableInteractionSource() }
            Box(
                modifier
                    .focusRing(source, SafetyShape.Pill)
                    .selectable(option.first == selected, source, indication = null, role = Role.RadioButton) { onSelect(option.first) }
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

@Composable
fun Avatar(name: String, index: Int, modifier: Modifier = Modifier, size: Dp = 52.dp, shape: Shape = SafetyShape.Avatar) {
    val fill = listOf(SafetyColor.Green, SafetyColor.Yellow, SafetyColor.Line)[index.mod(3)]
    Box(modifier.size(size).background(fill, shape), contentAlignment = Alignment.Center) {
        val initial = name.trim().firstOrNull()?.uppercase()
        if (initial == null) Icon(SafetyIcons.Person, null, Modifier.size(24.dp), SafetyColor.on(fill))
        else DisplayText(initial, style = SafetyType.titleLarge, color = SafetyColor.on(fill))
    }
}

/** Keeps phones in one column and stops lines growing too long to read on tablets. */
val ReadingWidth = 560.dp

@Composable
fun ColumnScope.Gap(size: Dp = SafetySpace.section) = Spacer(Modifier.height(size))
