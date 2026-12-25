package app.safetykeyboard.ui.screens

import androidx.compose.ui.platform.LocalContext
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.connect.Given
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.keyboard.Card
import app.safetykeyboard.keyboard.CardAction
import app.safetykeyboard.keyboard.Emoji
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.KeyboardSurface
import app.safetykeyboard.keyboard.Keys
import app.safetykeyboard.R
import app.safetykeyboard.ui.art.AdviceIcon
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.CircleButton
import app.safetykeyboard.ui.components.Confirmations
import app.safetykeyboard.ui.components.DrawnTick
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.LocalConfirmations
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.SafetyField
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.rememberEntrance
import kotlinx.coroutines.delay

/**
 * 07. A pretend chat with the real keyboard, so people can meet the warning before they need it. The chat is acted
 * out: the draft is already there and the warning always comes. Nothing leaves this page.
 */
@Composable
fun PracticeScreen(trusted: String, onBack: () -> Unit, startDelay: Long = 700) {
    val confirmations = LocalConfirmations.current
    val sent = remember { mutableStateListOf<String>() }
    var draft by rememberSaveable { mutableStateOf("OK the code is 48") }
    var fine by rememberSaveable { mutableStateOf(false) }
    val state = remember { KeyboardState() }
    val keys = remember { PracticeKeys(state, confirmations, { draft }, { draft = it }) { sent += it } }

    LaunchedEffect(draft, fine) {
        val risky = !fine && "code" in draft.lowercase() && draft.count { it.isDigit() } >= 2
        if (!risky) {
            state.card = null
            return@LaunchedEffect
        }
        if (state.card != null) return@LaunchedEffect
        delay(startDelay)
        val verdict = Verdict(Label.FINANCIAL, .95, listOf("sharing private details"), Action.BLOCK_AND_PAUSE, Source.RULES)
        state.card = Card(
            Explain.whileTyping(verdict, draft),
            listOf(
                CardAction("Clear reply") {
                    val old = draft
                    draft = ""
                    confirmations.show("Reply cleared", "Put it back") { draft = old }
                },
                CardAction("Ask $trusted") { confirmations.show("In a real chat, this opens a text to $trusted") },
                CardAction("It’s fine") { fine = true },
            ),
        )
    }

    // The chat is scenery. Its words may grow, but not so much that they push the warning and the keys off the screen.
    val density = LocalDensity.current
    // On a short phone with large text the warning needs every bit of room, for its reason and its first button.
    val short = density.fontScale > 1.3f && LocalWindowInfo.current.containerDpSize.height < 640.dp
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(if (short) 1f else 1.3f))) { Column(Modifier.fillMaxSize().background(SafetyColor.Page)) {
        Row(Modifier.statusBarsPadding().fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.pressable(CircleShape, onClick = onBack).size(48.dp).semantics { contentDescription = "Back" }, Alignment.Center) {
                Icon(SafetyIcons.Back, null, Modifier.size(24.dp), SafetyColor.Title)
            }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(44.dp).background(SafetyColor.Card, CircleShape), Alignment.Center) { Text("?", style = SafetyType.titleMedium, color = SafetyColor.Title) }
            Spacer(Modifier.width(16.dp))
            TwoLines("+44 7700 900482", "Not in your contacts", Modifier.weight(1f))
        }
        Divider()
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(), reverseScrolling = true).padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        ) {
            Text("This is a practice chat", Modifier.fillMaxWidth(), style = SafetyType.bodySmall, color = SafetyColor.Grey, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Bubble("Your bank account is locked.")
            Bubble("Send us the 6-digit code now or lose your money.")
            for (text in sent) Bubble(text, mine = true)
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).border(1.5.dp, SafetyColor.Edge, SafetyShape.Pill).padding(horizontal = 16.dp, vertical = 10.dp)
                    .semantics { contentDescription = "Your reply" },
                contentAlignment = Alignment.CenterStart,
            ) { Draft(draft) }
            CircleButton(SafetyIcons.Send, "Send", fill = SafetyColor.Line) { keys.enter() }
        }
        CompositionLocalProvider(LocalDensity provides density) { KeyboardSurface(state, keys, smoothSpace = true) }
    } }
}

@Composable
private fun Draft(text: String) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val ink = SafetyColor.Accent
    if (text.isEmpty()) Text("Message", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Text(
        text, style = SafetyType.bodyLarge, color = SafetyColor.Ink, onTextLayout = { layout = it },
        modifier = Modifier.drawWithContent {
            drawContent()
            val caret = layout?.takeIf { it.layoutInput.text.text == text }?.getCursorRect(text.length) ?: return@drawWithContent
            val x = caret.left + 1.dp.toPx()
            drawLine(ink, Offset(x, caret.top), Offset(x, caret.bottom), 2.dp.toPx())
        },
    )
}

@Composable
private fun Bubble(text: String, mine: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.widthIn(max = 322.dp).background(if (mine) SafetyColor.Green else SafetyColor.Card, if (mine) SafetyShape.MyMessage else SafetyShape.Message).padding(horizontal = 16.dp, vertical = 12.dp),
        ) { Text(text, style = SafetyType.bodyLarge.copy(lineBreak = LineBreak.Simple), color = if (mine) SafetyColor.OnBright else SafetyColor.Ink) }
    }
}

private class PracticeKeys(
    private val state: KeyboardState,
    private val confirmations: Confirmations,
    private val read: () -> String,
    private val write: (String) -> Unit,
    private val send: (String) -> Unit,
) : Keys {
    override fun type(text: String) {
        val before = read()
        write(if (text == " " && KeyboardState.isDoubleSpace(before)) before.dropLast(1) + ". " else (before + text).take(200))
        state.typed(text)
    }

    override fun delete() = write(read().let { it.dropLast(Emoji.lastLength(it)) })
    override fun deleteWord() = write(read().trimEnd().dropLastWhile { it != ' ' })

    override fun enter() {
        val text = read().trim()
        if (text.isEmpty()) return
        send(text)
        write("")
        confirmations.show("Only pretend. Nothing was sent.")
    }

    override fun shield() = confirmations.show("Checks are on. Everything stays on this phone.")
    override fun switchKeyboard() = confirmations.show("In a real chat, this changes the keyboard.")
}

// ── Check a message ───────────────────────────────────────────────────────────────────────────────

class CheckResult(
    val verdict: Verdict,
    val text: String,
    val marks: List<IntRange>,
    /** What the model itself says, in debug builds. It can take many seconds, so it is asked for once the answer is there. */
    val raw: (suspend () -> String)? = null,
    val shortOfMemory: Boolean = false,
    val qrPayload: String? = null,
    val visualCue: String? = null,
    val fromScreenshot: Boolean = false,
    val visionUsed: Boolean = false,
)

/** One tap on a check button. Two of them are never equal, so the same words can be checked again. */
private class Ask(val image: android.net.Uri?)

/** For a letter, an email, a screenshot, or a message from an app that we do not watch. Also opened by Share in other apps. */
@Composable
fun CheckScreen(
    shared: String,
    onBack: () -> Unit,
    onAsk: () -> Unit,
    rulesOnly: Boolean = false,
    sharedImage: android.net.Uri? = null,
    visionOffered: Boolean = false,
    visionReady: Boolean = false,
    onVisionModel: () -> Unit = {},
    checkImage: (suspend (android.net.Uri) -> CheckResult)? = null,
    check: suspend (String, Direction) -> CheckResult,
) {
    var text by rememberSaveable { mutableStateOf(shared.take(2_000)) }
    var image by rememberSaveable { mutableStateOf(sharedImage) }

    // An answer belongs to exactly these words. It is worked out again when this page comes back, and gone once the words change.
    var wanted by rememberSaveable { mutableStateOf(shared.isNotBlank() || sharedImage != null) }
    var ask by remember { mutableStateOf(if (wanted) Ask(image) else null) }
    var result by remember { mutableStateOf<CheckResult?>(null) }
    val busy = ask != null && result == null

    fun start(picture: android.net.Uri?) {
        image = picture
        wanted = true
        result = null
        ask = Ask(picture)
    }

    /** Also stops a check that is still running, or its answer would appear next to words that nobody has checked. */
    fun changed() {
        image = null
        wanted = false
        result = null
        ask = null
    }

    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) start(uri) }

    LaunchedEffect(ask) {
        val mine = ask ?: return@LaunchedEffect
        val found = if (mine.image != null && checkImage != null) checkImage(mine.image) else if (text.isNotBlank()) check(text, Direction.INCOMING) else null
        if (ask !== mine) return@LaunchedEffect
        if (found == null) ask = null else if (mine.image != null) text = found.text.take(2_000)
        result = found
    }

    val focus = LocalFocusManager.current
    val view = remember { BringIntoViewRequester() }
    var writing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val confirmations = LocalConfirmations.current
    var typing by rememberSaveable { mutableStateOf(false) }

    /** What was copied is checked at once. Nobody has to find the box, hold it, paste and then press a second button. */
    fun paste() = when (val given = Given.copied(context)) {
        is Given.Words -> {
            text = given.text
            start(null)
        }
        is Given.Picture -> if (checkImage != null) start(given.uri) else typing = true
        is Given.Nothing -> confirmations.show(if (given.secret) "That looks like a password, so we left it alone" else "Copy the message first, then tap Paste")
    }

    val empty = text.isBlank() && !typing && !busy && result == null
    DetailPage("Check a message", onBack, "New messages are checked for you. This is for the rest: an email, a letter or a screenshot.") {
        if (empty) {
            Picture(R.drawable.art_letter, 208.dp)
            Spacer(Modifier.height(24.dp))
            SafetyButton("Paste a message", Modifier.fillMaxWidth(), onClick = ::paste)
        } else {
            SafetyField("The message", text, {
                if (it != text) changed()
                typing = true   // or the box would go when its last letter does
                text = it.take(2_000)
            }, Modifier.onFocusChanged { writing = it.hasFocus }, singleLine = false, minHeight = 128.dp, options = KeyboardOptions(KeyboardCapitalization.Sentences))
            // The answer below is about these words, so there is nothing to press until they change.
            // Unless the phone was short of memory: a second try can be a better one.
            if (result == null || result?.shortOfMemory == true) {
                Spacer(Modifier.height(16.dp))
                SafetyButton(if (result != null) "Check again" else if (!busy) "Check it" else if (image != null) "Reading screenshot" else "Checking", Modifier.fillMaxWidth(), enabled = text.isNotBlank() && !busy, busy = busy) {
                    focus.clearFocus()   // the answer is worth more than the keyboard now
                    start(null)
                }
            }
        }
        result?.let {
            key(it) {
                val arrive = rememberEntrance(0, SafetyMotion.slide())
                // Not while someone is in the text box: with the keyboard open, that would push the box off the screen.
                LaunchedEffect(Unit) { if (!writing) view.bringIntoView() }
                Column(
                    Modifier.bringIntoViewRequester(view).padding(top = 24.dp).graphicsLayer {
                        alpha = arrive.value.coerceIn(0f, 1f)
                        translationY = (1f - arrive.value) * 16.dp.toPx()
                    },
                ) { Answer(it, rulesOnly, onAsk, picture = true) }
            }
        }
        if (empty) {
            if (checkImage != null) {
                Spacer(Modifier.height(12.dp))
                SafetyButton("Choose a screenshot", Modifier.fillMaxWidth(), ButtonKind.Secondary) {
                    pickImage.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Type it instead") { typing = true } }
        }
        // Only worth its 546 MB to somebody who has just used a screenshot.
        if (result?.fromScreenshot == true && visionOffered && !visionReady) {
            Spacer(Modifier.height(12.dp))
            SafetyButton("Add screenshot reader (546 MB)", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onVisionModel)
        }
    }
}

@Composable
internal fun Answer(result: CheckResult, rulesOnly: Boolean, onAsk: () -> Unit, where: String = "above", picture: Boolean = false) {
    val safe = result.verdict.action == Action.ALLOW
    if (result.fromScreenshot && safe && result.text.isBlank()) {
        Text("Nothing could be checked. Try a clearer screenshot or paste the message $where.",
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = SafetyType.bodyLarge, color = SafetyColor.Ink)
        return
    }
    Column(
        Modifier.fillMaxWidth().background(if (safe) SafetyColor.Card else SafetyColor.Warn, SafetyShape.Card).padding(20.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        val category = Explain.category(result.verdict)
        if (safe && picture) Picture(R.drawable.art_tea, 176.dp, Modifier.padding(bottom = 16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (safe) DrawnTick(true, 44.dp, arrive = true, fill = SafetyColor.Green, ink = SafetyColor.Forest) else AdviceIcon(category.icon)
            DisplayText(if (safe && result.fromScreenshot && !result.visionUsed) "QR code only" else if (safe) "No warning signs" else category.title, Modifier.weight(1f).semantics { heading() }, style = SafetyType.titleLarge, color = SafetyColor.Title)
        }
        Spacer(Modifier.height(16.dp))
        if (safe) {
            Text(
                if (result.fromScreenshot && !result.visionUsed)
                    "Only the QR code was checked. Paste the message $where to check its text too."
                else "That doesn’t prove it’s safe. If something feels off, ask someone before you reply.",
                style = SafetyType.bodyLarge, color = SafetyColor.Ink,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (reason in Explain.reasons(result.verdict, result.text)) TwoLines(reason.title, reason.body, helpColour = SafetyColor.Ink)
            }
        }
        if (!result.qrPayload.isNullOrBlank()) {
            Text("QR code: ${result.qrPayload.take(160)}", Modifier.padding(top = 12.dp), style = SafetyType.bodySmall, color = SafetyColor.Ink)
        }
        if (!result.visualCue.isNullOrBlank()) {
            Text("Visual note: ${result.visualCue}", Modifier.padding(top = 8.dp), style = SafetyType.bodySmall, color = SafetyColor.Ink)
        }
        if (rulesOnly || result.shortOfMemory) Text(
            if (rulesOnly) "Checked by the built-in rules. The smarter checker notices more, and you can add it in Settings."
            else "Checked by the built-in rules, because this phone is short of memory. Close a few apps to use the smarter checker.",
            Modifier.padding(top = 16.dp), style = SafetyType.bodySmall, color = if (safe) SafetyColor.Grey else SafetyColor.Ink,
        )
        if (BuildConfig.DEBUG && result.raw != null) Text("Test build, model says: ${produceState("…") { value = result.raw() }.value}", Modifier.padding(top = 8.dp), style = SafetyType.bodySmall, color = SafetyColor.Grey)
    }
    Spacer(Modifier.height(12.dp))
    SafetyButton("Ask someone I trust", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onAsk)
}
