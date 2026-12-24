package app.safetykeyboard

import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.ui.AppRoot
import app.safetykeyboard.ui.Request
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.theme.DarkPalette
import app.safetykeyboard.ui.theme.FadeBetweenThemes
import app.safetykeyboard.ui.theme.LightPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.animationsOff
import app.safetykeyboard.ui.theme.isDark

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<Request?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Flagged messages should not be readable in the list of recent apps. Screenshots still work, to show someone.
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) request = read(intent)
        colourTheWindow(graph.settings.appearance.isDark(resources.configuration))
        setContent {
            val choices by graph.settings.snapshot.collectAsStateWithLifecycle()
            var still by remember { mutableStateOf(animationsOff()) }
            LifecycleResumeEffect(Unit) {
                still = animationsOff()
                onPauseOrDispose {}
            }
            LaunchedEffect(choices.appearance) { tellAndroid(choices.appearance) }
            FadeBetweenThemes(choices.appearance.isDark(), still, onChange = ::colourTheWindow) { dark ->
                SafetyTheme(choices.largerText, dark) {
                    CompositionLocalProvider(LocalReducedMotion provides still) { AppRoot(request) { request = null } }
                }
            }
        }
    }

    /** The clock and the battery have to stay readable on our page, whatever the rest of the phone looks like. */
    private fun colourTheWindow(dark: Boolean) {
        val clear = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(clear, clear)
        window.isNavigationBarContrastEnforced = false
        window.setBackgroundDrawable((if (dark) DarkPalette else LightPalette).page.toArgb().toDrawable())
    }

    /** From Android 12 on, the first picture of the app, before it has started, can follow the choice as well. */
    private fun tellAndroid(appearance: Appearance) {
        if (Build.VERSION.SDK_INT >= 31) getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (appearance) {
                Appearance.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                Appearance.LIGHT -> UiModeManager.MODE_NIGHT_NO
                Appearance.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request = read(intent)
    }

    /** Other apps can start this screen too, so take nothing for granted. The worst they can do is open a page. */
    @Suppress("DEPRECATION")
    private fun read(intent: Intent): Request? {
        // Opened again from the list of recent apps. Android hands over the old intent, with an alert or a text from hours ago.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        if (intent.action == Intent.ACTION_PROCESS_TEXT) {
            return intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.let { Request.CheckText(it.toString().take(2_000)) }
        }
        if (intent.action == Intent.ACTION_SEND) {
            if (intent.type?.startsWith("image/") == true) {
                val uri = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null && uri.scheme == "content") return Request.CheckImage(uri)
            }
            return intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { Request.CheckText(it.toString().take(2_000)) }
        }
        intent.getStringExtra(EXTRA_ALERT)?.let { return Request.OpenAlert(it.take(64)) }
        if (intent.getBooleanExtra(EXTRA_FAMILY, false)) return Request.OpenFamily
        return Tab.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_TAB) }?.let { Request.OpenTab(it) }
    }

    companion object {
        const val EXTRA_ALERT = "alert"
        const val EXTRA_TAB = "tab"
        const val EXTRA_FAMILY = "family"
    }
}
