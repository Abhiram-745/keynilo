package app.safetykeyboard.keyboard

import android.content.Intent
import android.text.InputType
import android.text.TextUtils
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safetykeyboard.MainActivity
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.advice.Nudge
import app.safetykeyboard.advice.TrustedContact
import app.safetykeyboard.advice.open
import app.safetykeyboard.data.OwnWords
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.graph
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.isDark
import app.safetykeyboard.ui.theme.animationsOff
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The keyboard, with word suggestions and a check for risky messages. The check speaks up at two moments:
 *
 * 1. Before a reply. If the listener flagged a message in this app, "Before you reply" opens above the keys.
 * 2. While typing. Drafts are checked shortly after typing stops, and again when our own Send key is pressed.
 *
 * A warning never changes the text by itself. "Clear reply" does that, and it can be undone. A keyboard cannot see
 * or stop the Send button inside a chat app, so for a message that is already gone there is a card about what
 * to do next. Someone who may be in crisis sees the support card, and can always send.
 *
 * Drafts stay in this class, in memory, for as long as they are in the text box. They are never saved or logged.
 * If the person has agreed to it, single new words such as names are kept for the suggestions: see [OwnWords].
 */
open class SafetyKeyboardService : ComposeInputService(), Keys {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings by lazy { graph.settings }
    internal val state = KeyboardState()

    private var pending: Job? = null
    private var app = ""
    private var checkThisField = false
    private var privateField = false
    private var modelWanted = false

    /** Kinds of risk that the person has already said yes to, for the draft that is in the box now. */
    private val fine = mutableSetOf<Any>()

    /** "It’s fine" about unkind words says nothing about a cry for help under the same label. */
    private val Verdict.kind: Any get() = if (isCrisis) CRISIS else label

    /** Our Send key was pressed and is waiting for an answer. "It's fine" then also sends. */
    private var sendWaiting = false
    private var counted = false
    private var shownFor: Any? = null

    /** What tells this text box from the next one, and its text when we last looked. */
    private var field: Any? = null
    private var seen = ""

    /** Null for the moment that it takes to read the list. */
    private var suggester: Suggester? = null
    private var reader: Glide? = null

    /** Whether this box gets suggestions, has its slips mended, and may teach us a word. */
    private var suggests = false
    private var mends = false
    private var learns = false

    /** Words that we changed and the person changed back. Those are left alone until another box is opened. */
    private val kept = mutableSetOf<String>()

    private class Mended(val typed: String, val word: String, val end: String)

    /** What we have just mended, so that Delete can take it back. */
    private var mended: Mended? = null

    /** A mend that we took back ourselves, because a letter came right behind the full stop, as in an address. */
    private var address: Mended? = null

    /** The space before the cursor came with a word, from the strip or from a glide, so a full stop may take its place. */
    private var spaced = false

    private class Slid(val word: String, val end: String, val others: List<String>, val now: String)

    /** The last thing that happened was a glide. The strip shows how else to read it, and Delete takes back the whole word. */
    private var slid: Slid? = null

    private class Spacing(val before: String, val now: String)

    /** What the last press of space did: added a space, mended a word, or made a full stop out of two. */
    private var spacing: Spacing? = null

    /** The cursor is inside a word or something is selected. No suggestions then. */
    private var inside = false

    override fun onCreate() {
        super.onCreate()
        graph.people.items   // read them now, so that the first card already knows who to ask
        graph.words.items
        scope.launch {
            withContext(SafetyPipeline.background) {
                val list = WordList.get(this@SafetyKeyboardService)
                Suggester(list) { graph.words.byKey } to Glide(list) { graph.words.byKey }
            }.let { (words, glides) ->
                suggester = words
                reader = glides
            }
            suggest()
        }
    }

    @Composable
    override fun Keyboard() {
        val choices by settings.snapshot.collectAsStateWithLifecycle()
        val still = remember { animationsOff() }
        SafetyTheme(choices.largerText, choices.appearance.isDark()) {
            CompositionLocalProvider(LocalReducedMotion provides still) { KeyboardSurface(state, this) }
            ColourTheBar(SafetyColor.KeyBoard)
        }
    }

    // ---------------------------------------------------------------- hooks

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        app = info.packageName.orEmpty()
        privateField = isPrivateField(info)
        // Never check private boxes. Of the rest, check every normal text box in the apps that the person chose, but no URL, email address or search box.
        checkThisField = settings.checkOutgoing && !privateField && shouldCheckField(info)
        // Some apps restart the keyboard while someone types. Leave an open card and the keys alone. But a restart can
        // also mean another box: Compose screens and web pages have one view for all of theirs.
        val same = field == fieldOf(info)
        field = fieldOf(info)
        if (restarting && same) return
        pending?.cancel()
        newDraft()
        state.start(numbers = isNumberField(info), enter = enterLabel(info), extra = extraNumberKey(info))
        wordHelp(info)
        capitals()
        show(null)
        suggest()
        modelInUse(checkThisField)
        val risk = if (settings.checkIncoming && !privateField) RiskStore.get(app) else null
        if (risk == null) return checkSoon()   // there may be a saved draft in the box already
        seen = if (checkThisField) draft() else ""
        beforeReply(risk)
    }

    /** The model is only worth its memory and its battery while somebody types in a box that is checked. */
    private fun modelInUse(yes: Boolean) {
        if (!yes && !modelWanted) return
        modelWanted = yes
        scope.launch { SafetyPipeline.ready(this@SafetyKeyboardService).keyboard(open = modelWanted) }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        pending?.cancel()
        modelInUse(false)
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        modelInUse(false)
        scope.cancel()
        super.onDestroy()
    }

    override fun onUpdateSelection(oldStart: Int, oldEnd: Int, newStart: Int, newEnd: Int, composingStart: Int, composingEnd: Int) {
        super.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, composingStart, composingEnd)
        capitals()
        suggest()
        val text = if (checkThisField) draft() else return
        // Pasted, filled in, or a reply that the app suggested: none of those come through our keys.
        if (text.isNotBlank() && text != seen) return checkSoon()
        if (text.isBlank()) seen = ""
        // The chat app has emptied the box, so the message has gone. Look at it once more, then start afresh.
        if (newStart == 0 && newEnd == 0 && oldEnd > 0 && text.isEmpty() && pending?.isActive != true) {
            newDraft()
            if (shownFor is Label) show(null)
        }
    }

    private fun fieldOf(info: EditorInfo) = listOf(
        info.packageName, info.fieldId, info.inputType and (InputType.TYPE_MASK_CLASS or InputType.TYPE_MASK_VARIATION),
        action(info), info.hintText?.toString(),
    )

    /** Never look at passwords, PINs or other number boxes. Those belong to the app, not to a chat. */
    private fun isPrivateField(info: EditorInfo): Boolean {
        val kind = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return kind != InputType.TYPE_CLASS_TEXT ||
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    }

    private fun isNumberField(info: EditorInfo) = when (info.inputType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> true
        else -> false
    }

    private fun extraNumberKey(info: EditorInfo): String = when (info.inputType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_PHONE -> "+"
        InputType.TYPE_CLASS_DATETIME -> if (info.inputType and InputType.TYPE_MASK_VARIATION == InputType.TYPE_DATETIME_VARIATION_TIME) ":" else "/"
        else -> if (info.inputType and InputType.TYPE_NUMBER_FLAG_SIGNED != 0 && info.inputType and InputType.TYPE_NUMBER_FLAG_DECIMAL == 0) "-" else "."
    }

    /** Terminals and some games have no text box. They only understand key presses. */
    private fun wantsKeyPresses() = currentInputEditorInfo?.inputType == InputType.TYPE_NULL

    private fun draft(): String {
        val ic = currentInputConnection ?: return ""
        val parts = listOf(ic.getTextBeforeCursor(MAX_DRAFT, 0), ic.getSelectedText(0), ic.getTextAfterCursor(MAX_DRAFT, 0))
        return parts.joinToString("") { it ?: "" }
    }

    private fun newDraft() {
        fine.clear()
        sendWaiting = false
        counted = false
    }

    // ---------------------------------------------------------------- checking

    private var nextPreview = 0L

    /** Keep a fixed deadline as typing continues, then refine the result after a pause. */
    private fun checkSoon() {
        pending?.cancel()
        sendWaiting = false
        state.enterLabel = enterLabel(currentInputEditorInfo)
        if (!checkThisField) return
        val typed = draft()
        if (shownFor == ABOUT) show(null)
        seen = typed
        pending = scope.launch {
            val now = android.os.SystemClock.uptimeMillis()
            if (nextPreview == 0L) nextPreview = now + 140
            delay((nextPreview - now).coerceIn(0L, 140L))
            nextPreview = android.os.SystemClock.uptimeMillis() + 140
            if (typed.isNotBlank() && draft() == typed && (shownFor == null || shownFor is Label)) {
                val quick = SafetyPipeline.ready(this@SafetyKeyboardService).draftPreview(typed)
                if (quick.action != Action.ALLOW && draft() == typed) react(typed, quick)
            }
            delay(160)
            val text = draft().ifBlank { typed }   // an empty box may mean that it was sent just now, so still check it
            if (text.isBlank()) {
                if (shownFor is Label) show(null)
                return@launch
            }
            val verdict = SafetyPipeline.ready(this@SafetyKeyboardService).check(text, Direction.OUTGOING)
            count()
            react(text, verdict)
        }
    }

    private fun react(text: String, verdict: Verdict) {
        val sentAlready = draft().isBlank()   // the app's own Send button can be faster than the check
        when {
            verdict.action == Action.ALLOW -> if (shownFor is Label) show(null)
            verdict.kind in fine -> Unit
            verdict.isCrisis -> supportCard(Explain.whileTyping(verdict, text), verdict.label) { fine += verdict.kind }
            sentAlready && verdict.label == Label.FINANCIAL -> show(
                Card(
                    Explain.alreadySent,
                    listOf(CardAction("Call 159") { open(Advice.dial("159")) }, askSomeone(), CardAction("Close") { show(null) }),
                ),
                SENT,
            )
            sentAlready -> if (shownFor is Label) show(null)
            else -> show(
                Card(Explain.whileTyping(verdict, text), listOf(CardAction("Clear reply") { clearReply() }, askSomeone(), CardAction("It’s fine") { itsFine(verdict) })),
                verdict.label,
            )
        }
        if (sentAlready) newDraft()
    }

    /** Our own Send key: check first, then send. Pressing it again never waits for the check. */
    override fun enter() {
        val text = draft()
        pending?.cancel()   // also when it is pressed again, or the first press would send a second time
        state.enterLabel = enterLabel(currentInputEditorInfo)
        if (!sends() || !checkThisField || text.isBlank() || sendWaiting) return finishSend()
        sendWaiting = true
        pending = scope.launch {
            state.enterLabel = "…"
            val verdict = SafetyPipeline.ready(this@SafetyKeyboardService).check(text, Direction.OUTGOING)
            state.enterLabel = enterLabel(currentInputEditorInfo)
            count()
            when {
                // Never get in the way of someone asking for help. Everything else gets a second look first.
                verdict.action == Action.ALLOW || verdict.kind in fine -> finishSend()
                verdict.isCrisis -> {
                    finishSend()
                    supportCard(Explain.whileTyping(verdict, text), verdict.label) {}
                }
                else -> react(text, verdict)
            }
        }
    }

    private fun itsFine(verdict: Verdict) {
        fine += verdict.kind
        show(null)
        if (sendWaiting) finishSend()
    }

    /** One draft counts as one checked message, however often it was looked at while it was being typed. */
    private fun count() {
        if (!counted) graph.stats.addChecked()
        counted = true
    }

    /** Empties the box, and keeps the words in memory for as long as the "Put it back" button is there. */
    private fun clearReply() {
        val ic = currentInputConnection ?: return
        val text = draft()
        ic.beginBatchEdit()
        ic.commitText("", 1)   // removes a selection, if there is one
        val before = ic.getTextBeforeCursor(MAX_DRAFT, 0)?.length ?: 0
        val after = ic.getTextAfterCursor(MAX_DRAFT, 0)?.length ?: 0
        ic.deleteSurroundingText(before, after)
        ic.endBatchEdit()
        pending?.cancel()
        newDraft()
        show(
            Card(
                Nudge("Reply cleared", "Nothing was sent.", SafetyIcons.Check, gentle = false, support = false),
                listOf(
                    CardAction("OK") { show(null) },
                    CardAction("Put it back") {
                        currentInputConnection?.commitText(text, 1)
                        show(null)
                        checkSoon()
                    },
                ),
            ),
            CLEARED,
        )
    }

    // ---------------------------------------------------------------- cards

    private fun beforeReply(risk: RiskStore.Risk) {
        val done = {
            RiskStore.clear(app)
            show(null)
        }
        val nudge = Explain.beforeReply(risk.verdict)
        if (nudge.support) return supportCard(nudge, REPLY, done)
        show(
            Card(
                nudge,
                listOf(
                    CardAction("See why") {
                        openApp { putExtra(MainActivity.EXTRA_ALERT, risk.alertId) }
                        done()
                    },
                    askSomeone(), CardAction("It’s fine", done),
                ),
            ),
            REPLY,
        )
    }

    private fun supportCard(nudge: Nudge, key: Any, onClose: () -> Unit) = show(
        Card(
            nudge,
            listOf(
                CardAction("Tell someone I trust", askSomeone().run),
                CardAction("Not now") {
                    onClose()
                    show(null)
                },
            ),
            call = Advice.lifeline(settings.audience).let { line -> CardAction("Call ${line.number}") { open(line.dial()) } },
        ),
        key,
    )

    /** "Ask Mum", or whoever is first in the list. Opens a ready-made text that leaves the risky message out. */
    private fun askSomeone(): CardAction {
        val first = graph.people.items.value.firstOrNull()?.name?.trim()?.substringBefore(' ')?.take(10)
        return CardAction("Ask ${first ?: "someone"}") {
            val person = graph.people.items.value.firstOrNull()
            if (person != null) open(TrustedContact.request(person.number)) else openApp { putExtra(MainActivity.EXTRA_TAB, "People") }
        }
    }

    private fun checkNow() {
        if (!checkThisField || sendWaiting) return
        val text = draft()
        if (text.isBlank()) return show(null)
        pending?.cancel()
        show(Card(Nudge("Checking…", "Your draft stays on this phone.", SafetyIcons.Clock, false, false), emptyList()), ABOUT)
        pending = scope.launch {
            val result = SafetyPipeline.ready(this@SafetyKeyboardService).check(text, Direction.OUTGOING)
            if (draft() != text || shownFor != ABOUT) return@launch
            count()
            if (result.action == Action.ALLOW) {
                show(Card(Nudge("No warning signs found", "Checks can miss things. Verify unusual requests directly.", SafetyIcons.ShieldCheck, false, false),
                    listOf(CardAction("Close") { show(null) })), ABOUT)
            } else {
                show(null)
                fine.remove(result.kind)
                react(text, result)
            }
        }
    }

    /** Search and address boxes hold no message, so they are left alone in every app. The privacy policy promises that. */
    private fun shouldCheckField(info: EditorInfo): Boolean =
        settings.watches(app) && info.inputType and InputType.TYPE_MASK_VARIATION !in NO_WORDS && action(info) != EditorInfo.IME_ACTION_SEARCH

    /** The green shield key: what is switched on here, and the way out. */
    override fun shield() {
        if (shownFor == ABOUT) return show(null)
        val text = when {
            privateField -> "This box is private, so nothing you type here is checked."
            checkThisField -> "Checks run on this phone as you type. Swipe across letters to type a word. Slide along space to move the cursor."
            settings.checkOutgoing && settings.watches(app) -> "Checks pause in search, number and address boxes."
            settings.checkOutgoing && settings.checkAllMessages -> "Checks are skipped for this app in Settings."
            settings.checkOutgoing -> "This app isn’t on your list, so nothing you type here is checked."
            else -> "Keyboard warnings are switched off."
        }
        show(
            Card(
                Nudge("Kaution", text, SafetyIcons.ShieldCheck, gentle = false, support = false),
                listOfNotNull(if (checkThisField && !sendWaiting && draft().isNotBlank()) CardAction("Check now", ::checkNow) else null, CardAction("Settings") { openApp { putExtra(MainActivity.EXTRA_TAB, MainActivity.SETTINGS) } }, CardAction("Switch keyboard", ::switchKeyboard)),
            ),
            ABOUT,
        )
    }

    private fun show(card: Card?, key: Any? = null) {
        state.card = card
        shownFor = if (card == null) null else key
    }

    private fun openApp(extras: Intent.() -> Unit) {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply(extras))
    }

    // ---------------------------------------------------------------- typing

    override fun type(text: String) {
        val ic = currentInputConnection ?: return
        val before = if (privateField) "" else ic.getTextBeforeCursor(CAPITAL_LOOK, 0)?.toString().orEmpty()
        val last = mended?.takeIf { before.endsWith(it.word + it.end) }
        val space = spaced && before.endsWith(' ')
        mended = null
        address = null
        spaced = false
        slid = null
        val now = when {
            space && text == " " -> before   // the word has already brought one
            space && text.length == 1 && (text in STICKERS || text == "\"" && Suggester.inQuotes(before)) -> ic.replace(before, 1, text)
            text == " " && KeyboardState.isDoubleSpace(before) -> ic.replace(before, 1, ". ")
            // "gmail." and then a letter: an address, not the end of a sentence. Put the first part back.
            last?.end == "." && text.length == 1 && text[0].isLetterOrDigit() -> ic.replace(before, last.word.length + 1, last.typed + "." + text).also { address = last }
            suggests && text.length == 1 && (text == " " || text in CLOSERS) -> endWord(ic, before, text)
            else -> ic.replace(before, 0, text)
        }
        spacing = if (text == " " && !privateField) Spacing(before, now) else null
        capitals(now)
        suggest(now)
        if (shownFor == CLEARED || shownFor == ABOUT || shownFor == FORGET) show(null)
        checkSoon()
    }

    /** Puts [text] in the place of the last few letters, and returns what is before the cursor now. */
    private fun InputConnection.replace(before: String, letters: Int, text: String): String {
        if (letters == 0) {
            commitText(text, 1)
        } else {
            beginBatchEdit()
            deleteSurroundingText(letters, 0)
            commitText(text, 1)
            endBatchEdit()
        }
        return before.dropLast(letters) + text
    }

    // ---------------------------------------------------------------- words

    /** What a word needs when it is finished: mending, or remembering, or nothing. */
    private fun endWord(ic: InputConnection, before: String, end: String): String {
        val typed = Suggester.wordAt(before)
        if (typed.isNullOrEmpty() || inside) return ic.replace(before, 0, end)
        val first = Suggester.startsSentence(before.dropLast(typed.length))
        val better = if (mends && key(typed) !in kept) suggester?.fix(typed, first) else null
        if (better == null) {
            learn(typed, exact = !first)
            return ic.replace(before, 0, end)
        }
        mended = Mended(typed, better, end)
        state.notice = "Changed $typed to $better"
        return ic.replace(before, typed.length, better + end)
    }

    private fun learn(word: String, sure: Boolean = false, exact: Boolean = true) {
        if (learns && suggester?.canLearn(word) == true) graph.words.used(word, sure, exact)
    }

    /** The word that was there before we changed it. We will not change it again. */
    private fun putBack(ic: InputConnection, before: String): Boolean {
        val last = mended ?: return false
        mended = null
        if (!before.endsWith(last.word + last.end)) return false
        kept += key(last.typed)
        learn(last.typed, sure = true)
        state.notice = "Changed back to ${last.typed}"
        val now = ic.replace(before, last.word.length + last.end.length, last.typed + last.end)
        capitals(now)
        suggest(now)
        return true
    }

    override fun pick(suggestion: Suggestion) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(CAPITAL_LOOK, 0)?.toString().orEmpty()
        val typed = (if (suggestion.kind == Suggestion.Kind.Other) slid(before)?.run { word + end } else Suggester.wordAt(before)) ?: return
        val end = spaceAfter(ic)
        mended = null
        slid = null
        if (suggestion.kind == Suggestion.Kind.Typed) {
            kept += key(typed)
            learn(typed, sure = true)
        } else {
            learn(suggestion.word)
        }
        val now = ic.replace(before, typed.length, suggestion.word + end)
        state.typed(suggestion.word)
        spaced = end.isNotEmpty()
        capitals(now)
        suggest(now)
        checkSoon()
    }

    /** What goes behind a whole word: a space, unless there is one already. */
    private fun spaceAfter(ic: InputConnection) = if (ic.getTextAfterCursor(1, 0)?.firstOrNull()?.isWhitespace() == true) "" else " "

    /**
     * The letter where the finger landed is in the box already. The word takes its place, and gets a space in front if it needs
     * one. When the path is like no word at all, the letter stays.
     */
    override fun glide(landed: String, path: GlidePath) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(CAPITAL_LOOK, 0)?.toString().orEmpty()
        if (!before.endsWith(landed, ignoreCase = true)) return
        val words = reader?.read(path, before.dropLast(landed.length)).orEmpty()
        if (words.isEmpty()) return
        val end = spaceAfter(ic)
        ic.beginBatchEdit()
        var now = ic.replace(before, landed.length, "")
        address?.let { now = ic.replace(now, it.typed.length + it.end.length, it.word + it.end) }   // it was a new sentence after all
        if (!Suggester.startsHere(now)) {
            now = endWord(ic, now, " ")
            capitals(now)   // only now can the box tell whether a sentence starts here
        }
        val loud = state.shift == Shift.Locked || (currentInputEditorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS != 0
        val capital = landed[0].isUpperCase() || state.shift == Shift.Once
        val written = words.map { with(Suggester) { if (loud) it.uppercase() else if (capital) it.capital() else it } }
        now = ic.replace(now, 0, written[0] + end)
        ic.endBatchEdit()
        slid = Slid(written[0], end, written.drop(1), now)
        spaced = end.isNotEmpty()
        capitals(now)
        suggest(now)
        checkSoon()
    }

    /** The last glide, if nothing has changed since. */
    private fun slid(before: String) = slid?.takeIf { it.now.takeLast(CAPITAL_LOOK) == before.takeLast(CAPITAL_LOOK) }

    override fun hold(suggestion: Suggestion) {
        if (suggestion.kind != Suggestion.Kind.Own) return
        show(
            Card(
                Nudge("Forget “${suggestion.word}”?", "You taught the keyboard this word. If you forget it, it won’t be suggested any more.", SafetyIcons.Keyboard, gentle = false, support = false),
                listOf(
                    CardAction("Forget it") {
                        graph.words.forget(suggestion.word)
                        show(null)
                        scope.launch {
                            graph.words.loaded()
                            suggest()
                        }
                    },
                    CardAction("Keep it") { show(null) },
                ),
            ),
            FORGET,
        )
    }

    /** Fills the strip. [known] is the text before the cursor, when we have just written it ourselves. */
    private fun suggest(known: String? = null) {
        if (state.suggestions == null) return
        val ic = currentInputConnection
        val words = suggester
        if (ic == null || words == null) return
        if (known == null) inside = !ic.getSelectedText(0).isNullOrEmpty() || ic.getTextAfterCursor(1, 0)?.firstOrNull()?.isLetterOrDigit() == true
        val before = known ?: ic.getTextBeforeCursor(CAPITAL_LOOK, 0)?.toString().orEmpty()
        val others = slid(before)?.others.orEmpty().map { Suggestion(it, Suggestion.Kind.Other) }
        val found = if (inside) emptyList() else others.ifEmpty { words.suggest(before, state.shift != Shift.Off, mends, kept) }
        state.suggestions = if (state.shift == Shift.Locked) found.map { if (it.kind == Suggestion.Kind.Typed) it else it.copy(word = it.word.uppercase()) } else found
    }

    /** Which help this box wants. An address is not made of words, and some apps bring suggestions of their own. */
    private fun wordHelp(info: EditorInfo) {
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val refused = InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE
        val words = !privateField && variation !in NO_WORDS
        suggests = words && info.inputType and refused == 0
        // With a screen reader, a finger that slides is looking for a key.
        state.glides = words && settings.glideTyping && !getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
        // The rule that Android's own keyboard has: a box of one line has to ask for it.
        mends = suggests && settings.fixTypos && info.inputType and (InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        learns = suggests && settings.learnWords && info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0 &&
            action(info) != EditorInfo.IME_ACTION_SEARCH
        state.suggestions = if (suggests && settings.suggestWords) emptyList() else null
        state.notice = ""
        kept.clear()
        mended = null
        address = null
        spaced = false
        slid = null
        spacing = null
        inside = false
    }

    private fun key(word: String) = with(Suggester) { word.small() }

    // ---------------------------------------------------------------- deleting and sending

    override fun delete() {
        if (wantsKeyPresses()) return sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        val ic = currentInputConnection ?: return
        spaced = false
        if (ic.getSelectedText(0).isNullOrEmpty()) {
            val before = ic.getTextBeforeCursor(CAPITAL_LOOK, 0) ?: ""
            val last = slid(before.toString())
            slid = null
            if (last == null && putBack(ic, before.toString())) return checkSoon()
            // Some web pages do not say what is before the cursor. A key press still works there.
            if (before.isEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else ic.deleteSurroundingText(last?.run { word.length + end.length } ?: Emoji.lastLength(before), 0)
        } else {
            ic.commitText("", 1)
        }
        suggest()
        checkSoon()
    }

    /** Not the same as Delete: that one would also undo a mended word for good, or leave the full stop that two spaces made. */
    override fun takeBackSpace() {
        val last = spacing ?: return delete()
        spacing = null
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(CAPITAL_LOOK, 0)?.toString().orEmpty()
        if (before != last.now.takeLast(CAPITAL_LOOK)) return delete()
        val same = last.before.commonPrefixWith(last.now).length
        mended = null
        slid = null
        val now = ic.replace(before, last.now.length - same, last.before.substring(same))
        capitals(now)
        suggest(now)
        checkSoon()
    }

    /** By whole letters and whole emojis. At the end of the text it stays there, and never jumps to the next box. */
    override fun moveCursor(right: Boolean) {
        if (wantsKeyPresses()) return sendDownUpKeyEvents(if (right) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
        val ic = currentInputConnection ?: return
        val step = if (right) Emoji.firstLength(ic.getTextAfterCursor(CAPITAL_LOOK, 0) ?: "") else Emoji.lastLength(ic.getTextBeforeCursor(CAPITAL_LOOK, 0) ?: "")
        if (step == 0) return
        val text = ic.getExtractedText(ExtractedTextRequest(), 0) ?: return   // a few boxes do not say where the cursor is
        val at = text.startOffset + if (right) text.selectionEnd + step else text.selectionStart - step
        mended = null
        slid = null
        spaced = false
        ic.setSelection(at, at)
    }

    override fun deleteWord() {
        if (wantsKeyPresses()) return sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        val before = currentInputConnection?.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        val keep = before.trimEnd().dropLastWhile { !it.isWhitespace() }.length
        if (before.length - keep > 0) currentInputConnection?.deleteSurroundingText(before.length - keep, 0)
        mended = null
        slid = null
        suggest()
        checkSoon()
    }

    override fun switchKeyboard() = getSystemService(InputMethodManager::class.java).showInputMethodPicker()

    /**
     * Work it out from the words as well. Some apps report what was typed a moment later, and by then a fast typist has
     * already pressed the first letter of the next sentence.
     */
    private fun capitals(words: String) {
        val type = currentInputEditorInfo?.inputType ?: return
        if (!privateField) state.autoCapital(TextUtils.getCapsMode(words, words.length, type) != 0)
    }

    /** Ask the text box whether the next letter starts a sentence. */
    private fun capitals() {
        val info = currentInputEditorInfo ?: return
        if (privateField || info.inputType == InputType.TYPE_NULL) return
        state.autoCapital((currentInputConnection?.getCursorCapsMode(info.inputType) ?: 0) != 0)
    }

    /** Do what the Enter key means in this text box: send, search, or a new line. */
    private fun finishSend() {
        sendWaiting = false
        if (wantsKeyPresses()) return sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        if (sends()) {
            if (shownFor is Label) show(null)
            newDraft()
            currentInputConnection?.performEditorAction(action(currentInputEditorInfo))
        } else {
            currentInputConnection?.commitText("\n", 1)
            checkSoon()
        }
    }

    private fun action(info: EditorInfo?) = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION

    private fun sends(): Boolean {
        val options = currentInputEditorInfo?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        return options and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
    }

    private fun enterLabel(info: EditorInfo?): String {
        if (info == null || info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return "return"
        return when (action(info)) {
            EditorInfo.IME_ACTION_SEND -> "send"
            EditorInfo.IME_ACTION_SEARCH -> "search"
            EditorInfo.IME_ACTION_GO -> "go"
            EditorInfo.IME_ACTION_NEXT -> "next"
            EditorInfo.IME_ACTION_DONE -> "done"
            else -> "return"
        }
    }

    private companion object {
        const val MAX_DRAFT = 2000
        const val CAPITAL_LOOK = 64

        // What a card is about, when it is not a kind of risk in the draft.
        const val REPLY = "reply"
        const val SENT = "sent"
        const val CLEARED = "cleared"
        const val ABOUT = "about"
        const val FORGET = "forget"

        /** In [fine]. */
        const val CRISIS = "crisis"

        /** These end a word, and belong right behind it. */
        const val CLOSERS = ".,!?:;)"

        /** These stick to a word, so the space that came with it gives way. */
        const val STICKERS = "$CLOSERS…'/"

        val NO_WORDS = setOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_FILTER,
        )
    }
}
