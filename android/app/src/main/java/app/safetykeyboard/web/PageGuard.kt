package app.safetykeyboard.web

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import app.safetykeyboard.detect.Danger
import app.safetykeyboard.detect.LinkInspector
import app.safetykeyboard.detect.Popups
import app.safetykeyboard.graph
import java.lang.ref.WeakReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Notices a dangerous page that is open in a browser: one on the list, one that pretends to be somebody else, a fake virus warning, or a
 * prize that nobody entered for. Then [StopActivity] comes up over it.
 *
 * Android has one permission for apps that read the screen, and it is a big one. So this asks Android for as little of it as there is:
 * res/xml/page_guard.xml names the browsers, and Android passes on nothing from any other app. No boxes that people type in are read,
 * the words are looked at in memory and forgotten, and the only thing it ever does by itself is to go back, after a tap on "Leave this page".
 */
class PageGuard : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var looking: Job? = null
    @Volatile private var again = false
    private var last = 0

    override fun onServiceConnected() {
        connected = WeakReference(this)
    }

    /** Pages change all the time while they load. So look at most about twice a second, and once more when it has calmed down. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!graph.settings.checkPages || event.packageName?.toString() !in Browsers.ids) return
        again = true
        if (looking?.isActive == true) return
        looking = scope.launch {
            while (again) {
                again = false
                look()
                delay(PAUSE_MS)
            }
        }
    }

    private fun look() {
        val page = read() ?: return
        val now = page.hashCode()
        if (now == last) return
        last = now
        val danger = page.danger() ?: return
        startActivity(StopActivity.about(this, danger, page.host))
    }

    private fun read(): Page? = try {
        rootInActiveWindow?.takeIf { it.packageName?.toString() in Browsers.ids }?.let(Page::of)
    } catch (_: RuntimeException) {   // the page went away while we were reading it
        null
    }

    /** Back is polite, and usually enough. Some of these pages push themselves in again, and then the home screen is the way out. */
    private fun leave(host: String) {
        scope.launch {
            delay(CLOSED_MS)   // our own sheet has to be gone, or it would get the Back
            if (read() == null) return@launch
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(LEFT_MS)
            val still = read() ?: return@launch
            if (still.host == host && still.danger() != null) performGlobalAction(GLOBAL_ACTION_HOME)
            last = 0
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        connected = null
        scope.cancel()
        super.onDestroy()
    }

    /** What matters of a page. [host] is empty when the browser has tucked the address away. */
    internal data class Page(val host: String, val words: String) {
        fun danger(): Danger? = when {
            host in Trusted -> null
            else -> LinkInspector.danger("https" + "://$host/") ?: Popups.judge(words)
        }

        companion object {
            private const val MOST_NODES = 600

            fun of(root: AccessibilityNodeInfo): Page {
                var host = ""
                val words = StringBuilder()
                val open = ArrayDeque(listOf(root))
                var seen = 0
                while (open.isNotEmpty() && seen++ < MOST_NODES && words.length <= Popups.MOST) {
                    val node = open.removeFirst()
                    if (node.viewIdResourceName?.substringAfter(":id/", "") in Browsers.address) {
                        // Somebody who is typing an address has not gone there yet.
                        if (!node.isFocused) host = LinkInspector.hostOf(node.text?.toString().orEmpty().trim().let { if ("://" in it) it else "https" + "://$it" }).orEmpty().takeIf { '.' in it && ' ' !in it }.orEmpty()
                        continue
                    }
                    if (node.isPassword || node.isEditable || !node.isVisibleToUser) continue
                    (node.text ?: node.contentDescription)?.let { if (it.isNotBlank()) words.append(it).append('\n') }
                    for (i in 0 until node.childCount) node.getChild(i)?.let(open::addLast)
                }
                return Page(host, words.toString())
            }
        }
    }

    companion object {
        private const val PAUSE_MS = 600L
        private const val CLOSED_MS = 400L
        private const val LEFT_MS = 900L
        private var connected: WeakReference<PageGuard>? = null

        /** The page that somebody was warned about, and does not want to see. */
        fun leave(host: String) {
            connected?.get()?.leave(host)
        }

        /** Android's own switch for it is on. */
        fun allowed(context: Context): Boolean = context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.let { s -> s.packageName == context.packageName && s.name == PageGuard::class.java.name } }

        val switch get() = Intent(ACTION_ACCESSIBILITY_SETTINGS)
    }
}
