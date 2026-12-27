package app.safetykeyboard.web

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safetykeyboard.MainActivity
import app.safetykeyboard.advice.TrustedContact
import app.safetykeyboard.advice.open
import app.safetykeyboard.detect.Danger
import app.safetykeyboard.detect.LinkInspector
import app.safetykeyboard.family.Invite
import app.safetykeyboard.graph
import app.safetykeyboard.ui.components.SheetHost
import app.safetykeyboard.ui.screens.AskSheetContent
import app.safetykeyboard.ui.screens.SureContent
import app.safetykeyboard.ui.screens.WarningContent
import app.safetykeyboard.ui.screens.title
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.animationsOff
import app.safetykeyboard.ui.theme.isDark

/** A sheet over the app that the person is in, about a website. Every way out of it is the safe one, except for "anyway", which asks once more. */
abstract class WarningActivity : ComponentActivity() {
    private enum class Page { Warning, Sure, Ask }

    /** The person wants to see it all the same. */
    protected abstract fun anyway()

    /** The sheet has gone, and they do not. */
    protected open fun safe() = Unit

    protected fun warn(danger: Danger, host: String, onPage: Boolean) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        setContent {
            val choices by graph.settings.snapshot.collectAsStateWithLifecycle()
            val people by graph.people.items.collectAsStateWithLifecycle()
            var page by remember { mutableStateOf<Page?>(Page.Warning) }
            val leave = { page = null }
            SafetyTheme(choices.largerText, choices.appearance.isDark()) {
                CompositionLocalProvider(LocalReducedMotion provides remember { animationsOff() }) {
                    SheetHost(page, {
                        when (it) {
                            Page.Warning -> danger.title
                            Page.Sure -> if (onPage) "Stay on this page?" else "Open it anyway?"
                            Page.Ask -> "Who would you like to ask?"
                        }
                    }, onClose = leave, onGone = {
                        safe()
                        finish()
                    }) {
                        when (it) {
                            Page.Warning -> WarningContent(danger, host, choices.audience, people.singleOrNull()?.name, onPage, onLeave = leave, onAsk = {
                                when (people.size) {
                                    0 -> leaveFor(Intent(this@WarningActivity, MainActivity::class.java).putExtra(MainActivity.EXTRA_ASK, true))
                                    1 -> leaveFor(TrustedContact.request(people.first().number))
                                    else -> page = Page.Ask
                                }
                            }, onAnyway = { page = Page.Sure })
                            Page.Sure -> SureContent(onPage, onLeave = leave) {
                                Trusted += host
                                anyway()
                                finish()
                            }
                            Page.Ask -> AskSheetContent(people) { person -> leaveFor(TrustedContact.request(person.number)) }
                        }
                    }
                }
            }
        }
    }

    private fun leaveFor(next: Intent) {
        if (open(next)) finish()
    }
}

/**
 * Where a tapped link arrives while [LinkGuard] is on. Nearly always it goes on to the browser at once and nobody sees anything.
 * The address is looked at on the phone, and not kept.
 */
class LinkActivity : WarningActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent.dataString.orEmpty()
        if (Invite.codeIn(link) != null) {
            startActivity(Intent(Intent.ACTION_VIEW, intent.data, this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        val host = LinkInspector.hostOf(link).orEmpty()
        val danger = if (graph.settings.checkLinks && host !in Trusted) LinkInspector.danger(link) else null
        if (danger == null) {
            anyway()
            finish()
        } else warn(danger, host, onPage = false)
    }

    override fun anyway() {
        if (!LinkGuard.pass(this, intent)) Toast.makeText(this, "There’s no browser on this phone", Toast.LENGTH_LONG).show()
    }
}

/** Over a page that [PageGuard] has noticed. Closed to other apps. */
class StopActivity : WarningActivity() {
    private val host get() = intent.getStringExtra(HOST).orEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val danger = Danger.entries.firstOrNull { it.name == intent.getStringExtra(DANGER) } ?: return finish()
        warn(danger, host, onPage = true)
    }

    override fun anyway() = Unit
    override fun safe() = PageGuard.leave(host)

    companion object {
        private const val HOST = "host"
        private const val DANGER = "danger"

        fun about(context: Context, danger: Danger, host: String): Intent = Intent(context, StopActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(DANGER, danger.name).putExtra(HOST, host)
    }
}
