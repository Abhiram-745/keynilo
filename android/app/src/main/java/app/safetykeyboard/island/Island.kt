package app.safetykeyboard.island

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings.canDrawOverlays
import android.view.accessibility.AccessibilityManager
import app.safetykeyboard.MainActivity
import app.safetykeyboard.advice.open
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.Audience
import app.safetykeyboard.data.Settings
import app.safetykeyboard.listen.ChatApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The island at the top of the screen. The listener tells it about checks, and it shows them over whatever app is open.
 * It knows only what the listener has already read, keeps nothing, and sends nothing.
 *
 * It is a window over other apps, which Android lets a person allow for each app. It is not an accessibility service, so it
 * cannot see the screen. That has a price: Android keeps taps on the clock and the battery for itself, so whatever
 * can be tapped hangs below them.
 */
class Island(private val context: Context, private val settings: Settings) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val script = IslandScript(scope, ::patience, SystemClock::uptimeMillis)
    private val rests = MutableStateFlow(false)
    private val window by lazy { IslandWindow(context, settings, script.face, rests, scope, IslandActions(::openNote, script::dismiss, script::recall)) }

    /** The one that this phone may already have. */
    val phone by lazy { PhoneIsland(context) }
    private val phoneSpeaks get() = settings.islandOfPhone && phone.state == PhoneIsland.State.Open

    /** The top of this phone's screen, with the person's own correction. For the island's page. */
    val place: Place get() = settings.islandNudge.let { window.place.nudged(it.x, it.y, it.size) }

    init {
        scope.launch { settings.snapshot.collect { wake() } }
    }

    /** Lies down around the camera, if the person wants that. Called when the app or the listener starts, and when Android's switch may have changed. */
    fun wake() {
        scope.launch {
            if (phone.state != PhoneIsland.State.None) withContext(Dispatchers.IO) { phone.look() }
            // Two islands around one camera would be in each other's way.
            val now = settings.island && settings.islandRests && settings.checkIncoming && drawsOver && phone.state == PhoneIsland.State.None
            if (now) window
            rests.value = now
        }
    }

    /** Android's own switch, "Display over other apps". */
    private val drawsOver: Boolean get() = canDrawOverlays(context)

    /** Can it show anything at all? The phone's own island needs no switch for drawing over apps. */
    val allowed: Boolean get() = phoneSpeaks || drawsOver

    /** False when nobody would see it: Android puts the lock screen on top of it. */
    private val inSight: Boolean
        get() = settings.island && allowed && context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** Returns false when it shows nothing, and then [fine] need not be called. */
    fun checking(kind: Kind): Boolean {
        // Somebody who holds the phone sideways is watching or playing something. Only a warning is worth a look then.
        val sideways = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (!settings.islandChecks || sideways || !inSight || phoneSpeaks) return false
        onStage { checking(kind) }
        return true
    }

    fun fine() = onStage { fine() }

    /** Returns false when the usual notification has to do the talking. */
    fun warn(alert: Alert, hold: Long): Boolean {
        if (!inSight) return false
        val note = Note.of(alert, ChatApps.displayName(alert.app, context))
        say(note, hold)
        return true
    }

    private fun say(note: Note, hold: Long) {
        if (!phoneSpeaks) return onStage { warn(note, hold) }
        scope.launch {
            delay(hold)   // the banner of the message itself comes first
            // Meanwhile somebody may have locked the phone, or dealt with it.
            if (inSight) withContext(Dispatchers.IO) { phone.show(note) }
            if (!inSight) phone.hide()   // or while it was on its way
        }
    }

    /** "Try it" on the island's page. */
    fun example() {
        if (!inSight) return
        if (phoneSpeaks) return say(EXAMPLE, hold = 0)
        onStage {
            checking(Kind.Mail)
            warn(EXAMPLE, hold = 1_200)
        }
    }

    fun hide() {
        phone.hide()
        onStage { dismiss() }
    }

    private fun onStage(act: IslandScript.() -> Unit) {
        scope.launch {
            window
            script.act()
        }
    }

    private fun openNote(note: Note) {
        script.dismiss()
        val alert = note.alert ?: return
        context.open(
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, alert.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    /** As long as Android was asked for, and longer still for somebody who told us that they are older. */
    private fun patience(ms: Long): Long = context.getSystemService(AccessibilityManager::class.java)
        .getRecommendedTimeoutMillis((if (settings.audience == Audience.OLDER) ms * 2 else ms).toInt(), AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS).toLong()

    companion object {
        val EXAMPLE = Note("Take a moment", "This is only an example", "Keynilo", calm = false)
    }
}
