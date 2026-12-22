// Safety App design kit for Jetpack Compose
// Needs: compose-bom, material3, io.github.kyant0:backdrop (lens glass)
// Fonts: Bricolage Grotesque and DM Sans in res/font
// Imports are left to the IDE. Reference code: not yet compiled against a project.

package app.safety.design

// ── 1. Tokens ──────────────────────────────────────────────
object SafetyColor {
    val Mint = Color(0xFFF2F5EE)
    val Line = Color(0xFFE3E8DE)
    val Green = Color(0xFF9FE870)
    val Forest = Color(0xFF163300)
    val White = Color(0xFFFFFFFF)
    val Ink = Color(0xFF0E130A)        // row titles, message text
    val Grey = Color(0xFF454745)       // supporting text
    val YellowSoft = Color(0xFFFFF0A8) // risk chip, alert icon
    val Yellow = Color(0xFFFFE15C)     // highlight in a message
    val Edge = Color(0xFF7B8573)       // field outlines, idle page dots
    val SwitchOff = Color(0xFF76806F)
    val KeyFunction = Color(0xFFCFD7C7)
    val GlassTint = Color(0xFF102E00)  // draw at 68%
}

object SafetySpace {
    val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp
    val xl = 20.dp; val screen = 24.dp; val section = 32.dp
}

object SafetyShape {
    val Key = RoundedCornerShape(8.dp)
    val Field = RoundedCornerShape(16.dp)
    val Card = RoundedCornerShape(24.dp)
    val Hero = RoundedCornerShape(28.dp)
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Message = RoundedCornerShape(24.dp, 24.dp, 24.dp, 8.dp)
    val Pill = CircleShape
}

private val DisplayFamily = FontFamily(
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold),
)
private val TextFamily = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
)
private fun display(size: Int, line: Int, w: FontWeight = FontWeight.ExtraBold) =
    TextStyle(fontFamily = DisplayFamily, fontWeight = w, fontSize = size.sp,
        lineHeight = line.sp, letterSpacing = (-0.02).em)
private fun text(size: Int, line: Int, w: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = TextFamily, fontWeight = w, fontSize = size.sp, lineHeight = line.sp,
        letterSpacing = if (size == 18) (-0.01).em else 0.em)

val SafetyType = Typography(
    displayLarge = display(56, 52),                       // Welcome
    displayMedium = display(46, 48),                      // Take a moment, big numbers
    headlineLarge = display(38, 40),                      // screen titles
    headlineMedium = display(32, 36),                     // hero card, privacy, sheets
    titleLarge = display(24, 28, FontWeight.Bold),        // sections, warnings
    titleMedium = text(18, 24, FontWeight.SemiBold),      // rows, buttons
    bodyLarge = text(18, 26),                             // all reading text
    bodySmall = text(16, 22),                             // supporting text
    labelMedium = text(14, 18, FontWeight.Medium),        // tab bar, chart labels
)

// ── 2. Motion ──────────────────────────────────────────────
object SafetyMotion {
    fun <T> pop() = spring<T>(dampingRatio = 0.60f, stiffness = 260f)
    fun <T> slide() = spring<T>(dampingRatio = 0.86f, stiffness = 380f)
    fun <T> toggle() = spring<T>(dampingRatio = 0.72f, stiffness = 420f)
    fun <T> pillLead() = spring<T>(dampingRatio = 0.74f, stiffness = 520f)
    fun <T> pillTrail() = spring<T>(dampingRatio = 0.74f, stiffness = 230f)
    val Press = tween<Float>(160, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
}

/** True when the person has turned animations off in Android settings. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Every tappable surface: 48 dp or more, and scales to 0.97 while pressed. */
@Composable
fun Modifier.pressable(role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, SafetyMotion.Press, label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, indication = null, role = role, onClick = onClick)
        .defaultMinSize(minHeight = 48.dp)
}

/** Pops an illustration layer in with a slight overshoot. */
@Composable
fun PopIn(delayMs: Int, from: GraphicsLayerScope.(Float) -> Unit, content: @Composable () -> Unit) {
    val still = rememberReducedMotion()
    val t = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) { delay(delayMs.toLong()); t.animateTo(1f, SafetyMotion.pop()) } }
    Box(Modifier.graphicsLayer { alpha = (t.value * 2).coerceIn(0f, 1f); from(1f - t.value) }) { content() }
}
// Teen on 01:   PopIn(60)  { translationX = -52.dp.toPx() * it; rotationZ = -7f * it }
// Shield on 04b: PopIn(420) { translationY = -size.height * .14f * it; scaleX = 1 - .6f * it; scaleY = scaleX }

/** Headline that rises out of its own line, one line at a time. */
@Composable
fun RevealHeadline(lines: List<String>, style: TextStyle, startMs: Int = 160, stepMs: Int = 80) {
    val still = rememberReducedMotion()
    Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
        lines.forEachIndexed { i, line ->
            val y = remember { Animatable(if (still) 0f else 1.12f) }
            LaunchedEffect(Unit) {
                if (!still) { delay(startMs + i * stepMs.toLong()); y.animateTo(0f, SafetyMotion.slide()) }
            }
            Box(Modifier.clipToBounds()) {
                Text(line, style = style, color = SafetyColor.Forest,
                    modifier = Modifier.graphicsLayer { translationY = size.height * y.value })
            }
        }
    }
}

/** 02a to 02c: the picture travels further than the words. offset = page - (currentPage + fraction) */
fun Modifier.pagerIllustration(offset: Float) = graphicsLayer {
    translationX = size.width * 0.18f * offset
    rotationZ = 7f * offset
    val s = 1f - 0.14f * abs(offset).coerceAtMost(1f); scaleX = s; scaleY = s
    alpha = 1f - abs(offset).coerceAtMost(1f)
}
fun Modifier.pagerText(offset: Float) = graphicsLayer {
    alpha = (1f - 2.2f * abs(offset)).coerceIn(0f, 1f)      // old words are gone before new ones land
}

/** Screen changes, for composable(enterTransition = …) in Navigation Compose. */
object SafetyTransitions {
    // Between set-up steps: a quick fade. New pieces then arrive with PopIn and RevealHeadline.
    val setupIn = fadeIn(tween(1))
    val setupOut = fadeOut(tween(150, easing = LinearEasing))
    // Between tabs: fade through, never both screens at once
    val tabIn = fadeIn(tween(280, 90)) + slideInVertically(tween(280, 90)) { 30 }
    val tabOut = fadeOut(tween(90, easing = LinearEasing))
    // Into 06 and 07, and back out again
    val detailIn = slideInHorizontally(SafetyMotion.slide()) { it }
    val behindOut = slideOutHorizontally(SafetyMotion.slide()) { -it * 24 / 100 }
    val behindIn = slideInHorizontally(SafetyMotion.slide()) { -it * 24 / 100 }
    val detailOut = slideOutHorizontally(tween(340, easing = CubicBezierEasing(.3f, 0f, .2f, 1f))) { it }
    // Keyboard warning: AnimatedVisibility(visible, enter = warnIn, exit = warnOut)
    val warnIn = expandVertically(SafetyMotion.slide()) + fadeIn(tween(220, 80))
    val warnOut = shrinkVertically(tween(280)) + fadeOut(tween(120))
}

// ── 3. Buttons ─────────────────────────────────────────────
enum class ButtonKind { Primary, Secondary, Strong, Outline }

@Composable
fun SafetyButton(label: String, kind: ButtonKind = ButtonKind.Primary,
                 modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (fill, ink) = when (kind) {
        ButtonKind.Primary -> SafetyColor.Green to SafetyColor.Forest
        ButtonKind.Secondary -> SafetyColor.Mint to SafetyColor.Forest
        ButtonKind.Strong -> SafetyColor.Forest to SafetyColor.Green
        ButtonKind.Outline -> Color.Transparent to SafetyColor.Forest
    }
    Box(
        modifier.pressable(onClick = onClick)
            .heightIn(min = 56.dp)
            .background(fill, SafetyShape.Pill)
            .then(if (kind == ButtonKind.Outline)
                Modifier.border(2.dp, SafetyColor.Forest, SafetyShape.Pill) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SafetyType.titleMedium, color = ink, textAlign = TextAlign.Center) }
}

// ── 4. Liquid glass tab bar ────────────────────────────────
// In the parent:
//   val backdrop = rememberLayerBackdrop { drawRect(Color.White); drawContent() }
//   Box(Modifier.layerBackdrop(backdrop)) { /* the tab's screen */ }
//   GlassTabBar(backdrop, tabs, selected, onSelect, Modifier.align(Alignment.BottomCenter))

data class Tab(val label: String, @DrawableRes val icon: Int)

@Composable
fun GlassTabBar(backdrop: Backdrop, tabs: List<Tab>, selected: Int,
                onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val still = rememberReducedMotion()
    val lens = Build.VERSION.SDK_INT >= 33
    val glass = Build.VERSION.SDK_INT >= 31
    BoxWithConstraints(
        modifier.navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 8.dp)
            .fillMaxWidth().height(68.dp)
            .shadow(16.dp, CircleShape, ambientColor = SafetyColor.Forest, spotColor = SafetyColor.Forest)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {                       // order matters: colour, blur, lens
                    colorControls(brightness = -0.12f, saturation = 1.8f)
                    blur(8.dp.toPx())
                    if (lens) lens(refractionHeight = 15.dp.toPx(), refractionAmount = 24.dp.toPx())
                },
                onDrawSurface = { drawRect(SafetyColor.GlassTint.copy(alpha = if (glass) 0.68f else 0.96f)) },
            )
            .border(1.dp, Brush.verticalGradient(
                0f to Color.White.copy(alpha = .92f), .35f to Color.White.copy(alpha = .24f),
                1f to Color.White.copy(alpha = .40f)), CircleShape)
            .padding(4.dp),
    ) {
        val slot = maxWidth / tabs.size
        val start = remember { Animatable(selected.toFloat()) }     // left edge, in slots
        val end = remember { Animatable(selected + 1f) }            // right edge, in slots
        LaunchedEffect(selected) {
            if (still) { start.snapTo(selected.toFloat()); end.snapTo(selected + 1f); return@LaunchedEffect }
            val right = selected > start.value                      // the leading edge is stiffer
            launch { start.animateTo(selected.toFloat(),
                if (right) SafetyMotion.pillTrail() else SafetyMotion.pillLead()) }
            launch { end.animateTo(selected + 1f,
                if (right) SafetyMotion.pillLead() else SafetyMotion.pillTrail()) }
        }
        Box(Modifier
            .offset { IntOffset((slot * start.value).roundToPx(), 0) }
            .width(slot * (end.value - start.value).coerceAtLeast(0.7f)).fillMaxHeight()
            .background(Color.White.copy(alpha = .17f), CircleShape)
            .border(1.dp, Brush.verticalGradient(
                listOf(Color.White.copy(alpha = .70f), Color.White.copy(alpha = .16f))), CircleShape))
        Row(Modifier.fillMaxSize().selectableGroup()) {
            tabs.forEachIndexed { i, tab ->
                val on = i == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().selectable(
                        selected = on, role = Role.Tab, indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { onSelect(i) }),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(painterResource(tab.icon), null, Modifier.size(24.dp),
                        tint = if (on) SafetyColor.Green else Color(0xFFE8F0DF))
                    Text(tab.label, style = SafetyType.labelMedium, color = Color.White, maxLines = 1,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

// ── 5. Keyboard warning (drawn inside the input method view) ─
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyboardWarning(title: String, advice: String,
                    main: Pair<String, () -> Unit>, others: List<Pair<String, () -> Unit>>) {
    Column(
        Modifier.fillMaxWidth().background(SafetyColor.White, SafetyShape.Card).padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(SafetyColor.Green, CircleShape), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_shield_check), null, tint = SafetyColor.Forest)
            }
            Text(title, style = SafetyType.titleLarge, color = SafetyColor.Forest)
        }
        Text(advice, style = SafetyType.bodyLarge, color = SafetyColor.Ink)
        // Wraps by itself when text is larger, so nothing is cut off
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SafetyButton(main.first, ButtonKind.Strong, Modifier.weight(1f), main.second)
            others.forEach { (label, tap) -> SafetyButton(label, ButtonKind.Outline, Modifier.weight(1f), tap) }
        }
    }
}
