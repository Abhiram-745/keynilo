package org.example.safetykeyboard

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A small keyboard that can pause the user at two moments:
 *
 * 1. Before they reply. If the listener flagged a message in this app, the pause screen opens in
 *    place of the keys.
 * 2. Before they send. Drafts are checked shortly after typing stops, and again when the keyboard's
 *    own Send key is pressed.
 *
 * A keyboard cannot see or block the Send button inside a chat app. So when a draft gives away money
 * or private details, the keyboard takes the text back out of the box and holds it. There is then
 * nothing to send until the user decides. This needs no AccessibilityService.
 *
 * The key layout is deliberately basic. For a real product, put these hooks into an open-source
 * keyboard (see android.md).
 */
class SafetyKeyboardService : InputMethodService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings by lazy { Settings(this) }

    private lateinit var strip: TextView
    private lateinit var stage: FrameLayout
    private lateinit var keys: LinearLayout

    /** A draft taken out of the chat box, waiting for the user to decide. Kept in memory only. */
    private class Held(val app: String, val text: String, val verdict: Verdict)

    private var pending: Job? = null
    private var app = ""
    private var checkThisField = false
    private var held: Held? = null
    private var approvedDraft: String? = null   // the user has already said yes to this exact text
    private var shift = false
    private var symbols = false

    // ---------------------------------------------------------------- hooks

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val sameApp = app == info.packageName
        app = info.packageName.orEmpty()
        if (!sameApp) approvedDraft = null
        // Drafts are only read in the apps the user picked, and never in private boxes.
        checkThisField = settings.checkOutgoing && app in settings.watchedApps && !isPrivateField(info)
        // Some apps restart the keyboard when their text box changes. Leave an open pause screen alone.
        if (restarting && sameApp && stage.getChildAt(0) is PauseView) return
        showStrip(null)
        val draft = held?.takeIf { it.app == app }
        val risk = if (settings.checkIncoming) RiskStore.get(app) else null
        when {
            isPrivateField(info) -> showKeys()
            draft != null -> pauseBeforeSend(draft.verdict, taken = true)   // never lose a message we took back
            risk != null -> pauseBeforeReply(risk)
            else -> showKeys()
        }
    }

    override fun onFinishInput() {
        pending?.cancel()
        super.onFinishInput()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** Never look at passwords, PINs or other number boxes. Those belong to the app, not to a chat. */
    private fun isPrivateField(info: EditorInfo): Boolean {
        val kind = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return kind != InputType.TYPE_CLASS_TEXT ||
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    }

    private fun draft(): String {
        val ic = currentInputConnection ?: return ""
        val parts = listOf(ic.getTextBeforeCursor(MAX_DRAFT, 0), ic.getSelectedText(0), ic.getTextAfterCursor(MAX_DRAFT, 0))
        return parts.joinToString("") { it ?: "" }
    }

    /** Wait for a short gap in typing, then check the whole draft. A new key press cancels the old check. */
    private fun checkSoon() {
        pending?.cancel()
        if (!checkThisField) return
        val typed = draft()
        pending = scope.launch {
            delay(700)
            val text = draft().ifBlank { typed }   // an empty box may mean that it was sent just now, so still check it
            if (text.isBlank() || text == approvedDraft) return@launch showStrip(null)
            react(text, SafetyPipeline.get(this@SafetyKeyboardService).check(text, Direction.OUTGOING))
        }
    }

    /** The keyboard's own Send key: check first, then send. */
    private fun sendPressed() {
        val text = draft()
        if (!checkThisField || text.isBlank() || text == approvedDraft) return finishSend()
        pending?.cancel()
        pending = scope.launch {
            showStrip("Checking…")
            val verdict = SafetyPipeline.get(this@SafetyKeyboardService).check(text, Direction.OUTGOING)
            // Never get in the way of someone asking for help. Everything else gets a second look first.
            if (verdict.action == Action.ALLOW || verdict.isCrisis) finishSend()
            if (verdict.action == Action.WARN) {
                approvedDraft = text   // a warning is only advice, so pressing send again sends it
                adviceStrip(verdict, "Tap for advice, or press send again.")
            } else {
                react(text, verdict)
            }
        }
    }

    private fun react(text: String, verdict: Verdict) {
        val sentAlready = draft().isBlank()   // the app's own Send button can be faster than the check
        when {
            verdict.action == Action.ALLOW -> showStrip(null)
            // Support, not a barrier: the draft stays where it is.
            verdict.isCrisis -> pauseBeforeSend(verdict, taken = false)
            sentAlready && verdict.label == Label.FINANCIAL -> {
                val advice = Advice.afterSharing
                showStrip("${advice.title}  Tap for advice.") { showPause(advice, verdict, listOf(backToKeys)) }
            }
            sentAlready -> showStrip(null)
            verdict.action == Action.BLOCK_AND_PAUSE -> pauseBeforeSend(verdict, taken = takeBack(text, verdict))
            else -> adviceStrip(verdict, "Tap for advice.")
        }
    }

    private fun adviceStrip(verdict: Verdict, hint: String) =
        showStrip("${Advice.forOutgoing(verdict).title}  $hint") { pauseBeforeSend(verdict, taken = false) }

    /** Remove the draft from the chat box and hold it. Returns false if we cannot be sure of getting all of it. */
    private fun takeBack(text: String, verdict: Verdict): Boolean {
        val ic = currentInputConnection ?: return false
        if (!ic.getSelectedText(0).isNullOrEmpty()) return false
        val before = ic.getTextBeforeCursor(MAX_DRAFT, 0) ?: return false
        val after = ic.getTextAfterCursor(MAX_DRAFT, 0) ?: return false
        if ("$before$after" != text || before.length >= MAX_DRAFT || after.length >= MAX_DRAFT) return false
        if (!ic.deleteSurroundingText(before.length, after.length)) return false
        held = Held(app, text, verdict)
        return true
    }

    // ---------------------------------------------------------------- pause screens

    private fun pauseBeforeReply(risk: RiskStore.Risk) {
        val who = if (risk.from.isEmpty()) "" else " (from ${risk.from})"
        val base = Advice.forIncoming(risk.verdict)
        val advice = Advice(base.title, "About the last message$who. ${base.summary}", base.help, base.calm)
        showPause(advice, risk.verdict, listOf(
            PauseChoice("OK, open the keyboard", afterCountdown = true) {
                RiskStore.clear(app)
                showKeys()
            },
        ))
    }

    private fun pauseBeforeSend(verdict: Verdict, taken: Boolean) {
        val choices = if (taken) {
            listOf(
                PauseChoice("Throw it away", afterCountdown = false) {
                    held = null
                    showKeys()
                },
                PauseChoice("Put my message back", afterCountdown = true) {
                    approvedDraft = held?.text
                    held?.let { currentInputConnection?.commitText(it.text, 1) }
                    held = null
                    showKeys()
                },
            )
        } else {
            listOf(backToKeys)
        }
        showPause(Advice.forOutgoing(verdict), verdict, choices)
    }

    private val backToKeys = PauseChoice("Back to my message", afterCountdown = false) {
        approvedDraft = draft()
        showKeys()
    }

    private fun showPause(advice: Advice, verdict: Verdict, choices: List<PauseChoice>) {
        showStrip(null)
        stage.removeAllViews()
        // Tall enough to show every choice, but never more than about half of the screen.
        val height = minOf(dp(440), resources.displayMetrics.heightPixels * 55 / 100)
        stage.addView(
            PauseView(this, advice, verdict, choices, settings.trustedNumber),
            FrameLayout.LayoutParams(MATCH_PARENT, height),
        )
    }

    private fun showKeys() {
        stage.removeAllViews()
        stage.addView(keys)
    }

    private fun showStrip(message: String?, onTap: (() -> Unit)? = null) {
        strip.text = message ?: "Safety Keyboard"
        strip.setBackgroundColor(if (message == null) Color.rgb(0xE3, 0xE5, 0xE8) else Color.rgb(0xFF, 0xE2, 0xA8))
        strip.setOnClickListener { onTap?.invoke() }
        strip.isClickable = onTap != null
    }

    // ---------------------------------------------------------------- a very simple keyboard

    override fun onCreateInputView(): View {
        strip = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.rgb(0x1B, 0x1B, 0x1F))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            minHeight = dp(44)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE   // read out by TalkBack when it changes
        }
        keys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        stage = FrameLayout(this)
        buildKeys()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0xD5, 0xD8, 0xDD))
            addView(strip, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(stage, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            // Android 15 draws keyboards edge to edge: keep the bottom row above the navigation bar.
            setOnApplyWindowInsetsListener { v, insets ->
                v.setPadding(0, 0, 0, insets.getInsets(WindowInsets.Type.navigationBars()).bottom)
                insets
            }
        }
    }

    private fun buildKeys() {
        keys.removeAllViews()
        val rows = if (symbols) SYMBOLS else LETTERS
        for ((i, row) in rows.withIndex()) {
            val line = LinearLayout(this)
            if (i == 2) line.addView(key(if (symbols) "£€" else "⇧", 1.5f, "Shift") { shift = !shift; buildKeys() })
            for (c in row) {
                val s = if (shift) c.uppercase() else c.toString()
                line.addView(key(s, 1f) {
                    currentInputConnection?.commitText(s, 1)
                    if (shift) {
                        shift = false
                        buildKeys()
                    }
                    checkSoon()
                })
            }
            if (i == 2) line.addView(key("⌫", 1.5f, "Delete") { deleteOne(); checkSoon() })
            keys.addView(line)
        }
        keys.addView(LinearLayout(this).apply {
            addView(key(if (symbols) "ABC" else "123", 1.5f) { symbols = !symbols; buildKeys() })
            addView(key("⌨", 1f, "Change keyboard") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() })
            addView(key("⚙", 1f, "Settings") {
                startActivity(Intent(this@SafetyKeyboardService, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
            addView(key("space", 4f) { currentInputConnection?.commitText(" ", 1); checkSoon() })
            addView(key(".", 1f) { currentInputConnection?.commitText(".", 1); checkSoon() })
            addView(key("⏎", 1.5f, "Enter or send") { sendPressed() })
        })
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) ic.deleteSurroundingTextInCodePoints(1, 0) else ic.commitText("", 1)
    }

    /** Do what the Enter key means in this text box: send, search, or a new line. */
    private fun finishSend() {
        showStrip(null)
        val options = currentInputEditorInfo?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        val newLine = options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0 ||
            action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED
        if (newLine) currentInputConnection?.commitText("\n", 1) else currentInputConnection?.performEditorAction(action)
    }

    @SuppressLint("SetTextI18n")
    private fun key(label: String, weight: Float, spoken: String = label, onTap: () -> Unit) = Button(this).apply {
        text = label
        contentDescription = spoken
        isAllCaps = false
        textSize = 20f
        setTextColor(Color.rgb(0x1B, 0x1B, 0x1F))   // fixed colours, so the keys stay readable in dark mode
        val shape = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(Color.WHITE)
        }
        background = RippleDrawable(ColorStateList.valueOf(Color.LTGRAY), shape, null)
        minWidth = 0
        minimumWidth = 0
        setPadding(0, 0, 0, 0)
        layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) }
        setOnClickListener { onTap() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val MAX_DRAFT = 2000
        val LETTERS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val SYMBOLS = listOf("1234567890", "@#&-+()/:", "£!?'\",%")
    }
}
