package app.safetykeyboard.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Home("Home", SafetyIcons.Home, SafetyIcons.HomeFilled),
    People("People", SafetyIcons.People, SafetyIcons.PeopleFilled),
    Help("Help", SafetyIcons.Heart, SafetyIcons.HeartFilled),
    Settings("Settings", SafetyIcons.Sliders, SafetyIcons.SlidersFilled),
}

private val tabLabels = Tab.entries.map { it.label }

/**
 * Where the bar floats: above Android's own buttons, and above the strip where a swipe goes home or to the last app, or
 * a finger that slides along the tabs would end up in another app.
 */
fun Modifier.aboveSystemGestures(): Modifier = composed {
    windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.mandatorySystemGestures).union(WindowInsets(bottom = 8.dp)).only(WindowInsetsSides.Bottom))
}

/**
 * A pill of glass, as in the iOS 26 UI kit: 375 x 56, white or #1C1C1E at 82%, and a drop of glass under the open tab.
 *
 * Tap a tab, or put a finger on the bar and slide: the drop follows the finger, flows like water while it is held, and
 * springs to the nearest tab when it is let go. Only then does the page change. Slide far away from the bar to change
 * your mind.
 */
@Composable
fun GlassTabBar(backdrop: Backdrop, selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val still = LocalReducedMotion.current
    val dark = LocalPalette.current.dark
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val drop = remember { Drop(selected.ordinal, scope) }
    drop.still = still
    val open by rememberUpdatedState(selected)
    val choose by rememberUpdatedState(onSelect)
    LaunchedEffect(selected) { drop.goTo(selected.ordinal) }

    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Labels in a bar of a fixed height can only grow so far. Icons, order and TalkBack names carry the rest.
    val density = LocalDensity.current
    Row(
        modifier
            .aboveSystemGestures()
            .padding(horizontal = 7.dp)
            .widthIn(max = 375.dp)
            .fillMaxWidth()
            .height(SafetySpace.tabBar)
            // The whole bar gives a little when the drop is pulled past the last tab.
            .graphicsLayer { translationX = drop.lean.value * 5.dp.toPx() * if (rightToLeft) -1 else 1 }
            .dropShadow(CircleShape, Shadow(24.dp, Color.Black, offset = DpOffset(0.dp, 8.dp), alpha = if (dark) .20f else .12f))
            .frostedGlass(backdrop)
            .pointerInput(rightToLeft) {
                val inset = 4.dp.toPx()
                fun placeOf(x: Float) = ((x - inset) / (size.width - 2 * inset)).let { if (rightToLeft) 1 - it else it } * Tab.entries.size - .5f
                slides(drop, haptics, ::placeOf, openNow = { open.ordinal }) { choose(Tab.entries[it]) }
            }
            .padding(4.dp)
            .dropOfGlass(drop, Tab.entries.size, rightToLeft)
            .selectableGroup(),
    ) {
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
            for (tab in Tab.entries) {
                val source = remember { MutableInteractionSource() }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .focusRing(source, CircleShape)
                        .selectable(selected = tab == selected, interactionSource = source, indication = null, role = Role.Tab) { onSelect(tab) },
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(if (tab == selected) tab.selectedIcon else tab.icon, null, Modifier.size(24.dp), SafetyColor.TabIdle)
                    FitLabel(tab.label, SafetyType.labelSmall, SafetyColor.TabIdle, Modifier.padding(horizontal = 2.dp), among = tabLabels)
                }
            }
        }
    }
}

// ── The drop ──────────────────────────────────────────────────────────────────────────────────────

/** The drop of glass under the open tab. [at] counts in tabs: 1.4 is on its way from the second tab to the third. */
private class Drop(tab: Int, private val scope: CoroutineScope) {
    val at = Animatable(tab.toFloat())

    /** 0 when it lies there, 1 while a finger holds it. Then it is bigger, clearer and lifted off the bar. */
    val lift = Animatable(0f)

    /** How far it is pulled past the first tab (to -1) or the last one (to 1). */
    val lean = Animatable(0f)
    var held by mutableStateOf(false)
        private set
    var still = false
    private val last = Tab.entries.lastIndex.toFloat()

    val water = Water()

    /** Counts the frames of moving water, so that the drop is drawn again for each. */
    var frame by mutableIntStateOf(0)
        private set
    private var flowing: Job? = null

    /** Keeps the water moving until it lies flat again. */
    private fun flow() {
        if (still || flowing?.isActive == true) return
        flowing = scope.launch {
            var before = withFrameNanos { it }
            do {
                val now = withFrameNanos { it }
                water.step((now - before) / 1e9f, at.velocity, held)
                before = now
                frame++
            } while (held || at.isRunning || lift.isRunning || !water.calm)
            water.still()
            frame++
        }
    }

    fun take() {
        held = true
        if (still) return
        scope.launch { lift.animateTo(1f, spring(.62f, 420f)) }
        water.splash()
        flow()
    }

    /** Stays under the finger. The spring is stiff, and there to smooth the steps between two touches. */
    fun follow(place: Float) {
        val within = place.coerceIn(0f, last)
        val over = place - within
        scope.launch { if (still) at.snapTo(within.roundToInt().toFloat()) else at.animateTo(within, spring(.83f, 1150f)) }
        if (!still) scope.launch { lean.snapTo(over / (1 + abs(over))) }
    }

    fun letGo(tab: Int) {
        held = false
        if (!still) water.splash()
        goTo(tab)
        scope.launch { lean.animateTo(0f, SafetyMotion.pop()) }
    }

    /** After a tap it hops: up, over and down again. */
    fun goTo(tab: Int) {
        if (held) return
        val to = tab.toFloat()
        val hop = abs(to - at.value) > .5f
        scope.launch { if (still) at.snapTo(to) else at.animateTo(to, SafetyMotion.drop()) }
        scope.launch {
            if (hop && !still) lift.animateTo(.8f, spring(1f, 900f))
            if (still) lift.snapTo(0f) else lift.animateTo(0f, SafetyMotion.pop())
        }
        if (hop) flow()
    }
}

/** Taps stay with the tabs themselves, for TalkBack and keyboards. This only takes over when a finger slides or rests. */
private suspend fun PointerInputScope.slides(
    drop: Drop, haptics: HapticFeedback, placeOf: (Float) -> Float, openNow: () -> Int, onChoose: (Int) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val tabs = Tab.entries.indices
    fun nearest(x: Float) = placeOf(x).roundToInt().coerceIn(tabs)
    val start = openNow()
    var near = start
    var sliding = false
    if (nearest(down.position.x) == start) drop.take()   // it is right under the finger, so it answers at once
    var x = down.position.x
    var reached = true
    var tapped = false
    while (true) {
        val event = if (drop.held) awaitPointerEvent() else withTimeoutOrNull(RESTS) { awaitPointerEvent() }
        if (event != null) {
            val finger = event.changes.firstOrNull { it.id == down.id }
            if (finger == null || !finger.pressed) {
                tapped = finger?.isConsumed == true   // the tab under it has already opened by itself
                break
            }
            if (!sliding && finger.isConsumed) break   // someone else's gesture
            x = finger.position.x
            reached = finger.position.y in -FAR.toPx()..size.height + FAR.toPx()
            if (!sliding && abs(x - down.position.x) < viewConfiguration.touchSlop) continue
            sliding = true
            finger.consume()
        }
        if (!drop.held) drop.take()
        drop.follow(if (reached) placeOf(x) else start.toFloat())
        val now = if (reached) nearest(x) else start
        if (now != near) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        near = now
    }
    if (drop.held) {
        drop.letGo(near)
        if (near != start && !tapped) onChoose(near)
    }
}

/** A finger that stays this long on another tab, in milliseconds, picks the drop up. A tap is shorter. */
private const val RESTS = 180L
private val FAR = 96.dp

/**
 * Draws the tabs with the drop over them: accented inside it and grey outside, so a word changes colour letter by letter
 * as the drop slides over it. While it moves it gets longer and thinner, and ripples like water: see [Water]. It stays
 * between the two ends of the bar, and swells a little over its top and bottom while held.
 */
private fun Modifier.dropOfGlass(drop: Drop, tabs: Int, rightToLeft: Boolean): Modifier = composed {
    val words = rememberGraphicsLayer()
    val inside = rememberGraphicsLayer()
    val shape = remember { Path() }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val lens = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Lens() else null }
    val dark = LocalPalette.current.dark
    val activeInk = SafetyColor.TabOpen
    val tint = remember(activeInk) { ColorFilter.tint(activeInk, BlendMode.SrcIn) }

    drawWithContent {
        words.record { this@drawWithContent.drawContent() }
        val lift = drop.lift.value
        drop.frame   // read it, so that moving water is drawn again
        val water = drop.water
        val lifted = lift.coerceIn(0f, 1f)
        val slot = size.width / tabs
        val spare = 2.dp.toPx()   // between the drop and the rim of the bar
        val big = lerp(1f, HELD, lift)
        val breath = water.breath
        val wide = slot * big * (1 + water.stretch + breath)
        val high = (size.height * big * (1 - water.stretch * .55f - breath * .8f)).coerceAtMost(size.height + 2 * spare + SWELL.toPx() * lifted)
        val middle = ((drop.at.value + .5f) * slot).let { if (rightToLeft) size.width - it else it }
        val left = (middle - wide / 2).coerceAtLeast(-spare)
        val right = (middle + wide / 2).coerceAtMost(size.width + spare)
        val area = Rect(left, (size.height - high) / 2, right, (size.height + high) / 2)
        water.outline(shape, area, WAVE.toPx())
        drawIntoCanvas {
            val fill = if (dark) Color.White.copy(alpha = lerp(.06f, .10f, lifted)) else lerp(DayDrop, Color.White, lifted)
            paint.color = fill.toArgb()
            // Its shadow, for as long as it is in the air.
            if (lifted > 0f && !dark) paint.setShadowLayer(7.dp.toPx(), 0f, 2.dp.toPx(), Color.Black.copy(alpha = .18f * lifted).toArgb()) else paint.clearShadowLayer()
            it.nativeCanvas.drawPath(shape.asAndroidPath(), paint)
        }

        // At night a glint sloshes about inside, under the words and behind the way it goes.
        if (dark && lifted > 0f && !drop.still) {
            val glint = Offset(area.center.x - water.drift * area.width * .28f + water.breath * area.width, area.top + area.height * .2f)
            clipPath(shape) {
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .16f * lifted), Color.Transparent), glint, area.height * .7f), area.height * .7f, glint)
            }
        }

        clipPath(shape, ClipOp.Difference) { drawLayer(words) }
        inside.colorFilter = tint
        inside.renderEffect = if (lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lifted > .01f) {
            lens.effect(area.size, edge = (WAVE * 2).toPx(), rim = 16.dp.toPx(), bend = 14.dp.toPx() * lifted)
        } else null
        // A little wider than the drop on every side, where the ripples go.
        val edge = (WAVE * 2).toPx()
        inside.record(IntSize((area.width + 2 * edge).roundToInt(), (area.height + 2 * edge).roundToInt())) {
            translate(edge, edge) { scale(big, pivot = Offset(area.width / 2, area.height / 2)) { translate(-area.left, -area.top) { drawLayer(words) } } }
        }
        clipPath(shape) { translate(area.left - edge, area.top - edge) { drawLayer(inside) } }

        // Light falls on it from above.
        val light = if (dark) Brush.verticalGradient(0f to Color.White.copy(alpha = lerp(.22f, .45f, lifted)), 1f to Color.White.copy(alpha = lerp(.06f, .18f, lifted)), startY = area.top, endY = area.bottom)
        else Brush.verticalGradient(0f to Color.White.copy(alpha = .9f), .5f to Color.White.copy(alpha = .25f), 1f to Color.White.copy(alpha = .7f), startY = area.top, endY = area.bottom)
        // By day white light does not show on a white bar, so a held drop also gets a faint outline.
        if (!dark && lifted > 0f) drawPath(shape, Color.Black.copy(alpha = .09f * lifted), style = Stroke(1.5.dp.toPx()))
        drawPath(shape, light, style = Stroke(1.dp.toPx()))
    }
}

/** How much bigger the drop is while it is held. */
private const val HELD = 1.07f
/** How far the held drop may swell beyond that, out over the bar. */
private val SWELL = 8.dp
/** The height of its ripples. */
private val WAVE = 2.2.dp
private val DayDrop = Color(0xFFEDEEF0)
