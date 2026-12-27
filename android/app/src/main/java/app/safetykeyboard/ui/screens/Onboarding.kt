package app.safetykeyboard.ui.screens

import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.data.Who
import app.safetykeyboard.data.Audience
import app.safetykeyboard.ui.components.SafetyField
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import app.safetykeyboard.ui.art.AllSetScene
import app.safetykeyboard.ui.art.ChooseScene
import app.safetykeyboard.ui.art.FamilyScene
import app.safetykeyboard.ui.art.LightsOnScene
import app.safetykeyboard.ui.art.NudgeScene
import app.safetykeyboard.ui.art.PrivacyScene
import app.safetykeyboard.ui.art.ReadScene
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.art.TurnOnScene
import app.safetykeyboard.ui.art.WelcomeScene
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DrawnTick
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.ReadingWidth
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.components.roomForPinnedButtons
import app.safetykeyboard.ui.components.roomForTwo
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.pagerIllustration
import app.safetykeyboard.ui.theme.pagerText
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * The frame of every set-up step. Buttons are fixed to the bottom, so they hold still from step to step. The words come
 * next, and the picture gets whatever is left. If the words need more than the screen has, they scroll. A picture that
 * says something, like progress, asks for [artHeight]. It keeps that much, or about half of a small screen.
 */
@Composable
fun SetupPage(
    art: @Composable (Modifier) -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    top: (@Composable () -> Unit)? = null,
    buttonGap: androidx.compose.ui.unit.Dp = 32.dp,
    artHeight: androidx.compose.ui.unit.Dp? = null,
    words: @Composable ColumnScope.() -> Unit,
) {
    val pinned = roomForPinnedButtons()
    Column(
        Modifier.fillMaxSize().background(SafetyColor.Page).statusBarsPadding().navigationBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (top != null) Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp)) { top() }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val room = maxHeight
            Column(
                Modifier.verticalScroll(rememberScrollState()).heightIn(min = room),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!pinned) Spacer(Modifier.height(12.dp))   // with large text there may be no picture to keep the words off the button above
                if (artHeight == null) art(Modifier.weight(1f).fillMaxWidth()) else {
                    Spacer(Modifier.weight(1f))
                    art(Modifier.height(artHeight.coerceAtMost((room * .52f).coerceAtLeast(120.dp))).fillMaxWidth())
                    Spacer(Modifier.weight(1f))
                }
                Column(Modifier.widthIn(max = ReadingWidth).fillMaxWidth().padding(horizontal = 24.dp)) { words() }
                Spacer(Modifier.height(buttonGap))
                if (!pinned) Buttons(buttons)
            }
        }
        if (pinned) Buttons(buttons)
    }
}

@Composable
private fun Buttons(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.widthIn(max = ReadingWidth).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
)

// ── 01 ────────────────────────────────────────────────────────────────────────────────────────────

class WelcomeActions(val google: () -> Unit = {}, val email: () -> Unit = {}, val start: () -> Unit = {})

/** Signing up comes first, and never stands in the way: without an account, or without a connection, the checks still work. */
@Composable
fun WelcomeScreen(actions: WelcomeActions, accounts: Boolean = true, signedIn: Boolean = false, busy: Boolean = false, trouble: Trouble? = null) = SetupPage(
    art = { WelcomeScene(it) },
    buttonGap = 20.dp,
    buttons = {
        when {
            !accounts -> SafetyButton("Get started", Modifier.fillMaxWidth(), onClick = actions.start)
            signedIn -> SafetyButton("Carry on", Modifier.fillMaxWidth(), onClick = actions.start)
            else -> {
                if (trouble != null) Problem(trouble)
                GoogleButton(if (busy) "Opening Google…" else "Continue with Google", enabled = !busy, onClick = actions.google)
                SafetyButton("Use my email", Modifier.fillMaxWidth(), ButtonKind.Secondary, enabled = !busy, onClick = actions.email)
                Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Carry on without an account", onClick = actions.start) }
            }
        }
    },
) {
    RevealHeadline(listOf("CHAT SAFELY.", "STAY YOU."), SafetyType.displayLarge)
    Spacer(Modifier.height(16.dp))
    Text("A gentle nudge when a message looks risky. Your messages never leave your phone.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    if (accounts) {
        Spacer(Modifier.height(8.dp))
        Text(
            if (signedIn) "You’re signed in." else "For people of 13 or older. Clerk looks after the accounts, and learns nothing about your messages.",
            style = SafetyType.bodySmall, color = SafetyColor.Grey,
        )
    }
}

// ── 02 ────────────────────────────────────────────────────────────────────────────────────────────

/** The one question that shapes the rest. A tap is the whole answer. */
@Composable
fun WhoScreen(onBack: () -> Unit, onPick: (Who) -> Unit) = SetupPage(
    top = { BackButton(onClick = onBack) },
    art = { FamilyScene(it) },
    buttonGap = 8.dp,
    buttons = {},
) {
    RevealHeadline(listOf("Who is it for?"), SafetyType.headlineLarge)
    Spacer(Modifier.height(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PickCard("Just me", "It checks my messages, and nobody is told.", Spot.Lock) { onPick(Who.SOLO) }
        PickCard("Set up my family", "I look out for someone, and hear when something is risky.", Spot.People) { onPick(Who.HELPER) }
        PickCard("Someone looks out for me", "A simpler app, with them one tap away.", Spot.Support) { onPick(Who.HELPED) }
    }
}

@Composable
private fun PickCard(title: String, help: String, picture: Spot, onPick: () -> Unit) = RowCard(rows = listOf {
    LinkRow(title, help, leading = { SpotIcon(picture) }, onClick = onPick)
})

// ── 02a, 02b, 02c ─────────────────────────────────────────────────────────────────────────────────

private class HowPage(val title: List<String>, val text: String, val art: @Composable (Modifier, Boolean) -> Unit)

private val howPages = listOf(
    HowPage(listOf("We spot the signs"), "Scams, money or password asks, people pretending to be someone else, pressure and bullying.") { modifier, active -> ReadScene(modifier, active) },
    HowPage(listOf("You get a calm", "heads-up"), "A short note says why a message looks risky. No alarms. No blame.") { modifier, active -> NudgeScene(modifier, active) },
    HowPage(listOf("You stay in charge"), "Block, ask someone you trust, or say it’s fine. You always decide.") { modifier, active -> ChooseScene(modifier, active) },
)

@Composable
fun HowScreen(onBack: () -> Unit, onDone: () -> Unit, startPage: Int = 0) {
    val pager = rememberPagerState(startPage) { howPages.size }
    val scope = rememberCoroutineScope()
    val still = LocalReducedMotion.current
    fun go(page: Int) = scope.launch {
        if (still) pager.scrollToPage(page) else pager.animateScrollToPage(page, animationSpec = SafetyMotion.slide())
    }
    androidx.activity.compose.BackHandler(pager.currentPage > 0) { go(pager.currentPage - 1) }

    Column(Modifier.fillMaxSize().background(SafetyColor.Page).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton { if (pager.currentPage > 0) go(pager.currentPage - 1) else onBack() }
            if (pager.currentPage < howPages.lastIndex) Box(Modifier.pressable(SafetyShape.Pill, onClick = onDone).padding(horizontal = 12.dp), Alignment.Center) {
                Text("Skip", style = SafetyType.titleMedium, color = SafetyColor.Title)
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { i ->
            val page = howPages[i]
            val offset = { i - (pager.currentPage + pager.currentPageOffsetFraction) }
            BoxWithConstraints(contentAlignment = Alignment.TopCenter) {
                Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight), horizontalAlignment = Alignment.CenterHorizontally) {
                    val art = Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp)
                    page.art(if (still) art else art.pagerIllustration(offset), pager.currentPage == i)
                    Spacer(Modifier.height(32.dp))
                    // The same height on every page, so the title does not jump when it runs to two lines.
                    Column(Modifier.widthIn(max = ReadingWidth).fillMaxWidth().heightIn(min = 188.dp).padding(horizontal = 24.dp).pagerText(offset)) {
                        RevealHeadline(page.title, SafetyType.headlineLarge)
                        Spacer(Modifier.height(12.dp))
                        Text(page.text, style = SafetyType.bodyLarge, color = SafetyColor.Grey)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        PageDots(pager)
        Spacer(Modifier.height(24.dp))
        SafetyButton(
            if (pager.currentPage == howPages.lastIndex) "Got it" else "Next",
            Modifier.widthIn(max = ReadingWidth).padding(horizontal = 24.dp).fillMaxWidth(),
        ) { if (pager.currentPage == howPages.lastIndex) onDone() else go(pager.currentPage + 1) }
        Spacer(Modifier.height(8.dp))
    }
}

/** The long dot follows the finger: one grows from 8 to 28 as the other shrinks. */
@Composable
private fun PageDots(pager: PagerState) {
    val idle = SafetyColor.Edge
    val ink = SafetyColor.Accent
    Canvas(
        Modifier.size((8 * pager.pageCount + 20 + 8 * (pager.pageCount - 1)).dp, 8.dp).semantics {
            contentDescription = "Page"
            stateDescription = "${pager.currentPage + 1} of ${pager.pageCount}"
        },
    ) {
        val position = pager.currentPage + pager.currentPageOffsetFraction
        var x = 0f
        repeat(pager.pageCount) { i ->
            val near = (1f - abs(position - i)).coerceIn(0f, 1f)
            val width = lerp(8.dp, 28.dp, near).toPx()
            drawRoundRect(androidx.compose.ui.graphics.lerp(idle, ink, near), Offset(x, 0f), Size(width, size.height), CornerRadius(size.height / 2))
            x += width + 8.dp.toPx()
        }
    }
}

// ── 03 ────────────────────────────────────────────────────────────────────────────────────────────

/** The promise, in a build without families. With them, the welcome page makes it. */
@Composable
fun PromiseScreen(onBack: () -> Unit, onNext: () -> Unit) = SetupPage(
    top = { BackButton(onClick = onBack) },
    art = { PrivacyScene(it) },
    buttonGap = 24.dp,
    buttons = { SafetyButton("Sounds good", Modifier.fillMaxWidth(), onClick = onNext) },
) {
    RevealHeadline(listOf("Your messages never", "leave your phone"), SafetyType.headlineMedium)
    Spacer(Modifier.height(24.dp))
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        InfoRow(SafetyIcons.DeviceCheck, "Checked on your phone", "Even with no internet.", air = 0.dp)
        InfoRow(SafetyIcons.CloudOff, "Nothing is uploaded", "We don’t see your messages.", air = 0.dp)
        InfoRow(SafetyIcons.People, "Sharing is your choice", "Nobody is told unless you choose it.", air = 0.dp)
    }
}

// ── 04 ────────────────────────────────────────────────────────────────────────────────────────────

internal class Step(val title: String, val help: String, val button: String)

private val steps = listOf(
    Step("Turn on the keyboard", "In Settings, switch on Keynilo.", "Open keyboard settings"),
    Step("Make it your keyboard", "Choose it from the keyboard list.", "Open keyboard list"),
    Step("Allow notification access", "So new messages can be checked, here on your phone.", "Open notification access"),
)

@Composable
fun TurnOnScreen(status: SetupStatus, onBack: () -> Unit, onStep: (Int) -> Unit, onLater: () -> Unit, onDone: () -> Unit, title: List<String> = listOf("Turn on in 3 steps")) = SetupPage(
    top = { BackButton(onClick = onBack) },
    art = { if (status.done) LightsOnScene(it.padding(bottom = 20.dp)) else TurnOnScene(it) },
    buttonGap = 24.dp,
    buttons = {
        if (status.done) {
            SafetyButton("Carry on", Modifier.fillMaxWidth(), onClick = onDone)
        } else {
            SafetyButton(steps[status.next].button, Modifier.fillMaxWidth()) { onStep(status.next) }
            SafetyButton("Do this later", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onLater)
        }
    },
) {
    RevealHeadline(title, SafetyType.headlineLarge)
    Spacer(Modifier.height(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        steps.forEachIndexed { i, step -> StepCard(i, step, done = status.isDone(i), current = status.next == i) { onStep(i) } }
    }
}

@Composable
internal fun StepCard(index: Int, step: Step, done: Boolean, current: Boolean, onClick: () -> Unit) {
    val still = LocalReducedMotion.current
    val outline by animateDpAsState(if (current) 2.dp else 0.dp, if (still) snap() else SafetyMotion.pop(), label = "outline")
    val fill by animateColorAsState(if (current) SafetyColor.Page else SafetyColor.Card, label = "card")
    Row(
        Modifier
            .pressable(SafetyShape.Card, enabled = current || done, onClick = onClick)
            .fillMaxWidth()
            .background(fill, SafetyShape.Card)
            .then(if (outline > 0.dp) Modifier.border(outline, SafetyColor.Accent, SafetyShape.Card) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { stateDescription = if (done) "Done" else if (current) "Next step" else "Not yet" },
        horizontalArrangement = Arrangement.spacedBy(if (roomForTwo()) 16.dp else 12.dp),
        verticalAlignment = if (roomForTwo()) Alignment.CenterVertically else Alignment.Top,
    ) {
        val circle by animateColorAsState(if (current) SafetyColor.Green else SafetyColor.Page, label = "number")
        val wide = if (roomForTwo()) 40.dp else 36.dp
        Box(Modifier.size(wide), Alignment.Center) {
            if (!done) Box(Modifier.matchParentSize().background(circle, CircleShape), Alignment.Center) {
                Text("${index + 1}", style = SafetyType.titleMedium.inCircle(), color = if (current) SafetyColor.Forest else SafetyColor.Title, textAlign = TextAlign.Center)
            }
            DrawnTick(done, wide)
        }
        TwoLines(step.title, step.help, Modifier.weight(1f))
    }
}

/** Inside a circle that does not grow, the number does not grow either. */
@Composable
private fun TextStyle.inCircle() = with(LocalDensity.current) { copy(fontSize = 18.dp.toSp(), lineHeight = 23.dp.toSp()) }

// ── 04b ───────────────────────────────────────────────────────────────────────────────────────────

/**
 * [trusted] is the first name of somebody they trust, once there is one. Until then [add] offers to add one, or null does not.
 * Only what we don't know yet is asked: a [name] often came with the account, and [onAudience] is null for whoever looks out for others.
 */
@Composable
fun AllSetScreen(
    name: String, onName: (String) -> Unit, onAddPerson: () -> Unit, onHome: () -> Unit, trusted: String? = null,
    audience: Audience = Audience.ANYONE, onAudience: ((Audience) -> Unit)? = {}, add: String? = "Add someone I trust", text: String? = null,
) {
    val ask = rememberSaveable { name.isBlank() }
    var called by rememberSaveable { mutableStateOf(name) }
    val focus = LocalFocusManager.current
    val offer = add.takeIf { trusted == null }
    SetupPage(
        art = { AllSetScene(it) },
        buttons = {
            if (offer != null) SafetyButton(offer, Modifier.fillMaxWidth(), onClick = onAddPerson)
            SafetyButton("Go to home", Modifier.fillMaxWidth(), if (offer != null) ButtonKind.Secondary else ButtonKind.Primary, onClick = onHome)
        },
    ) {
        RevealHeadline(called.trim().let { if (it.isEmpty()) listOf("You’re all set!") else listOf("You’re all set,", "$it!") }, if (called.isBlank()) SafetyType.displayMedium else SafetyType.headlineLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            text ?: if (trusted == null) "We’ll only pop up when something looks off." else "We’ll only pop up when something looks off. Then you can ask $trusted.",
            style = SafetyType.bodyLarge, color = SafetyColor.Grey,
        )
        if (ask) {
            Spacer(Modifier.height(20.dp))
            SafetyField(
                "What should we call you?", called,
                {
                    called = it.take(20)
                    onName(called)
                },
                hint = "Your first name", options = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done), actions = KeyboardActions { focus.clearFocus() },
            )
        }
        if (onAudience != null) {
            Spacer(Modifier.height(20.dp))
            AudienceChoice(audience, onAudience)
        }
    }
}
