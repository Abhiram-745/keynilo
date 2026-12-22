package app.safetykeyboard

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safetykeyboard.ui.AppRoot
import app.safetykeyboard.ui.Request
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.animationsOff

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<Request?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val clear = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(clear, clear)
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        // Flagged messages should not be readable in the list of recent apps. Screenshots still work, to show someone.
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) request = read(intent)
        setContent {
            val choices by graph.settings.snapshot.collectAsStateWithLifecycle()
            val still = remember { animationsOff() }
            SafetyTheme(largerText = choices.largerText) {
                CompositionLocalProvider(LocalReducedMotion provides still) { AppRoot(request) { request = null } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request = read(intent)
    }

    /** Other apps can start this screen too, so take nothing for granted. The worst they can do is open a page. */
    private fun read(intent: Intent): Request? {
        if (intent.action == Intent.ACTION_SEND) return intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { Request.CheckText(it.toString().take(2_000)) }
        intent.getStringExtra(EXTRA_ALERT)?.let { return Request.OpenAlert(it.take(64)) }
        return Tab.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_TAB) }?.let { Request.OpenTab(it) }
    }

    companion object {
        const val EXTRA_ALERT = "alert"
        const val EXTRA_TAB = "tab"
    }
}
