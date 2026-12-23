package app.safetykeyboard.keyboard

import android.content.Intent
import android.text.InputType
import android.text.TextUtils
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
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
import app.safetykeyboard.ui.theme.animationsOff
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The keyboard. It speaks up at two moments:
 *
 * 1. Before a reply. If the listener flagged a message in this app, "Before you reply" opens above the keys.
 * 2. While typing. Drafts are checked shortly after typing stops, and again when our own Send key is pressed.
 *
 * It never changes the text by itself. "Clear reply" does that, and it can be undone. A keyboard cannot see
 * or stop the Send button inside a chat app, so for a message that is already gone there is a card about what
 * to do next. Someone who may be in crisis sees the support card, and can always send.
 *
 * Drafts stay in this class, in memory, for as long as they are in the text box. They are never saved, logged
 * or learnt from.
 */
open class SafetyKeyboardService : ComposeInputService(), Keys {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings by lazy { graph.settings }
    internal val state = KeyboardState()

    private var pending: Job? = null
    private var app = ""
    private var checkThisField = false
    private var privateField = false

    /** Kinds of risk that the person has already said yes to, for the draft that is in the box now. */
    private val fine = mutableSetOf<Label>()

    /** Our Send key was pressed and is waiting for an answer. "It's fine" then also sends. */
    private var sendWaiting = false
    private var counted = false
    private var shownFor: Any? = null

    /** What tells this text box from the next one, and its text when we last looked. */
    private var field: Any? = null
    private var seen = ""

    override fun onCreate() {
        super.onCreate()
        graph.people.items   // read them now, so that the first card already knows who to ask
    }

    @Composable
    override fun Keyboard() {
        val choices by settings.snapshot.collectAsStateWithLifecycle()
        val still = remember { animationsOff() }
        SafetyTheme(largerText = choices.largerText) {
            CompositionLocalProvider(LocalReducedMotion provides still) { KeyboardSurface(state, this) }
            ColourTheBar(SafetyColor.KeyBoard)
        }
    }

    // ---------------------------------------------------------------- hooks

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        app = info.packageName.orEmpty()
        privateField = isPrivateField(info)
        // Drafts are only read in the apps the person picked, and never in private boxes.
        checkThisField = settings.checkOutgoing && app in settings.watchedApps && !privateField
        // Some apps restart the keyboard while someone types. Leave an open card and the keys alone. But a restart can
        // also mean another box: Compose screens and web pages have one view for all of theirs.
        val same = field == fieldOf(info)
        field = fieldOf(info)
        if (restarting && same) return
        pending?.cancel()
        newDraft()
        state.start(numbers = isNumberField(info), enter = enterLabel(info), extra = extraNumberKey(info))
        capitals()
        show(null)
        if (checkThisField) SafetyPipeline.get(this).warmUp()
        val risk = if (settings.checkIncoming && !privateField) RiskStore.get(app) else null
        if (risk == null) return checkSoon()   // there may be a saved draft in the box already
        seen = if (checkThisField) draft() else ""
        beforeReply(risk)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        pending?.cancel()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onUpdateSelection(oldStart: Int, oldEnd: Int, newStart: Int, newEnd: Int, composingStart: Int, composingEnd: Int) {
        super.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, composingStart, composingEnd)
        capitals()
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

    /** Wait for a short gap in typing, then check the whole draft. A new key press cancels the old check. */
    private fun checkSoon() {
        pending?.cancel()
        sendWaiting = false
        state.enterLabel = enterLabel(currentInputEditorInfo)
        if (!checkThisField) return
        val typed = draft()
        seen = typed
        pending = scope.launch {
            delay(700)
            val text = draft().ifBlank { typed }   // an empty box may mean that it was sent just now, so still check it
            if (text.isBlank()) {
                if (shownFor is Label) show(null)
                return@launch
            }
            val verdict = SafetyPipeline.get(this@SafetyKeyboardService).check(text, Direction.OUTGOING)
            count()
            react(text, verdict)
        }
    }

    private fun react(text: String, verdict: Verdict) {
        val sentAlready = draft().isBlank()   // the app's own Send button can be faster than the check
        when {
            verdict.action == Action.ALLOW -> if (shownFor is Label) show(null)
            verdict.label in fine -> Unit
            verdict.isCrisis -> supportCard(Explain.whileTyping(verdict, text), verdict.label) { fine += verdict.label }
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
            val verdict = SafetyPipeline.get(this@SafetyKeyboardService).check(text, Direction.OUTGOING)
            state.enterLabel = enterLabel(currentInputEditorInfo)
            count()
            when {
                // Never get in the way of someone asking for help. Everything else gets a second look first.
                verdict.action == Action.ALLOW || verdict.label in fine -> finishSend()
                verdict.isCrisis -> {
                    finishSend()
                    supportCard(Explain.whileTyping(verdict, text), verdict.label) {}
                }
                else -> react(text, verdict)
            }
        }
    }

    private fun itsFine(verdict: Verdict) {
        fine += verdict.label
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
            call = CardAction("Call 116 123") { open(Advice.dial("116123")) },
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

    /** The green shield key: what is switched on here, and the way out. */
    override fun shield() {
        if (shownFor == ABOUT) return show(null)
        val text = when {
            privateField -> "This box is private, so nothing you type here is checked."
            checkThisField -> "Checks are on in this app. Everything stays on this phone."
            settings.checkOutgoing -> "This app isn’t on your list, so nothing you type here is checked."
            else -> "Keyboard warnings are switched off."
        }
        show(
            Card(
                Nudge("Safety Keyboard", text, SafetyIcons.ShieldCheck, gentle = false, support = false),
                listOf(CardAction("Settings") { openApp { putExtra(MainActivity.EXTRA_TAB, "Settings") } }, CardAction("Switch keyboard", ::switchKeyboard)),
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
        if (text == " " && KeyboardState.isDoubleSpace(before)) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            ic.endBatchEdit()
            capitals(before.dropLast(1) + ". ")
        } else {
            ic.commitText(text, 1)
            capitals(before + text)
        }
        if (shownFor == CLEARED || shownFor == ABOUT) show(null)
        checkSoon()
    }

    override fun delete() {
        if (wantsKeyPresses()) return sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) {
            val before = ic.getTextBeforeCursor(32, 0) ?: ""
            // Some web pages do not say what is before the cursor. A key press still works there.
            if (before.isEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else ic.deleteSurroundingText(Emoji.lastLength(before), 0)
        } else {
            ic.commitText("", 1)
        }
        checkSoon()
    }

    override fun deleteWord() {
        if (wantsKeyPresses()) return sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        val before = currentInputConnection?.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        val keep = before.trimEnd().dropLastWhile { !it.isWhitespace() }.length
        if (before.length - keep > 0) currentInputConnection?.deleteSurroundingText(before.length - keep, 0)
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
    }
}
