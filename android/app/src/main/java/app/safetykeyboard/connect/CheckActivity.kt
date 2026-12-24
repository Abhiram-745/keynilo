package app.safetykeyboard.connect

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safetykeyboard.MainActivity
import app.safetykeyboard.advice.TrustedContact
import app.safetykeyboard.advice.open
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.graph
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.components.SheetHost
import app.safetykeyboard.ui.screens.AskSheetContent
import app.safetykeyboard.ui.screens.CheckResult
import app.safetykeyboard.ui.screens.QuickCheckContent
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.animationsOff
import app.safetykeyboard.ui.theme.isDark

/**
 * The quick check: a sheet over whatever app the person is in, with the answer. Closing it leaves them where they were.
 * Opened by the menu over selected text and by Share.
 */
open class CheckActivity : ComponentActivity() {
    private var given by mutableStateOf<Given?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        given = first()
        setContent {
            val choices by graph.settings.snapshot.collectAsStateWithLifecycle()
            SafetyTheme(choices.largerText, choices.appearance.isDark()) {
                CompositionLocalProvider(LocalReducedMotion provides remember { animationsOff() }) { Sheet() }
            }
        }
    }

    /** What to check, if that is known before the sheet is on the screen. */
    protected open fun first(): Given? = Given.from(intent)

    protected fun check(what: Given) {
        given = what
    }

    protected val waiting get() = given == null

    private enum class Page(val title: String) { Check("Quick check"), Ask("Who would you like to ask?") }

    @Composable
    private fun Sheet() {
        val people by graph.people.items.collectAsStateWithLifecycle()
        val model by graph.model.status.collectAsStateWithLifecycle()
        var page by remember { mutableStateOf<Page?>(Page.Check) }
        val now = given ?: return
        SheetHost(page, Page::title, onClose = { page = null }, onGone = ::finish) {
            when (it) {
                Page.Check -> QuickCheckContent(
                    now, rulesOnly = model !is ModelState.Unsupported && model !is ModelState.Ready, ::answer,
                    onAsk = {
                        when (people.size) {
                            0 -> leaveFor(Intent(this@CheckActivity, MainActivity::class.java).putExtra(MainActivity.EXTRA_ASK, true))
                            1 -> leaveFor(TrustedContact.request(people.first().number))
                            else -> page = Page.Ask
                        }
                    },
                    onApp = { leaveFor(inTheApp(now)) }, onDone = { page = null },
                )
                Page.Ask -> AskSheetContent(people) { person -> leaveFor(TrustedContact.request(person.number)) }
            }
        }
    }

    private fun leaveFor(next: Intent) {
        if (open(next)) finish()
    }

    private suspend fun answer(what: Given, direction: Direction): CheckResult? = when (what) {
        is Given.Words -> {
            val pipeline = SafetyPipeline.ready(this)
            val verdict = pipeline.check(what.text, direction)
            CheckResult(verdict, what.text, emptyList(), shortOfMemory = graph.model.status.value is ModelState.Ready && pipeline.shortOfMemory)
        }
        is Given.Picture -> graph.vision.analyze(what.uri, contentResolver).let {
            CheckResult(it.verdict, it.extractedText, it.marks, qrPayload = it.qrPayload, visualCue = it.visualCue, fromScreenshot = true, visionUsed = it.visionUsed)
        }
        is Given.Nothing -> null
    }

    companion object {
        /** The page for a longer look, with the same thing in it. */
        internal fun Context.inTheApp(what: Given): Intent {
            val page = Intent(this, MainActivity::class.java)
            return when (what) {
                is Given.Words -> page.setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, what.text)
                is Given.Picture -> page.setAction(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, what.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                is Given.Nothing -> page.putExtra(MainActivity.EXTRA_CHECK, true)
            }
        }
    }
}

/**
 * The same sheet, for what was copied last. Not open to other apps: only our own tile, shortcut and widget lead here, so
 * the clipboard is never read unless the person asked for it.
 */
class CheckCopiedActivity : CheckActivity() {
    override fun first(): Given? = null

    /** Android only shows the clipboard to the app that is in front, and we are that from this moment on. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && waiting) check(Given.copied(this))
    }
}
