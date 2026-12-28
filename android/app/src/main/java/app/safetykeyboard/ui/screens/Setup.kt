package app.safetykeyboard.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.NotificationManager
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.safetykeyboard.advice.open
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.listen.Warnings
import app.safetykeyboard.web.LinkGuard
import app.safetykeyboard.web.PageGuard
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The switches that live in Android's own settings. The first three are for messages, and [links] and [pages] for websites. */
/** [heard] is false while Android hides our warnings, which no step of the set-up is about: Android asks for it by itself. */
data class SetupStatus(val keyboardOn: Boolean, val keyboardChosen: Boolean, val notifications: Boolean, val links: Boolean = false, val pages: Boolean = false, val heard: Boolean = true) {
    val done get() = keyboardOn && keyboardChosen && notifications

    /** 0, 1 or 2: the first step that still needs doing. 3 when everything is on. */
    val next: Int get() = when {
        !keyboardOn -> 0
        !keyboardChosen -> 1
        !notifications -> 2
        else -> 3
    }

    fun isDone(step: Int) = listOf(keyboardOn, keyboardChosen, notifications)[step]

    companion object {
        fun read(context: Context): SetupStatus {
            val input = context.getSystemService(InputMethodManager::class.java)
            val on = input.enabledInputMethodList.any { it.packageName == context.packageName }
            val current = if (Build.VERSION.SDK_INT >= 34) {
                input.currentInputMethodInfo?.packageName
            } else {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
            }
            val listener = ComponentName(context, MessageListenerService::class.java)
            val allowed = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)
            return SetupStatus(on, on && current == context.packageName, allowed, LinkGuard.chosen(context), PageGuard.allowed(context), Warnings.heard(context))
        }
    }
}

/** Android does not tell apps when these change, so look again twice a second while the screen is open. */
@Composable
fun rememberSetupStatus(): SetupStatus {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val status by produceState(SetupStatus.read(context), context, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = SetupStatus.read(context)
                delay(500)
            }
        }
    }
    return status
}

/**
 * Brings the person back to our page once a switch in Android's settings is on, so that nobody has to find the way.
 * It gives up when they come back by themselves, or after a few minutes.
 */
object ComeBack {
    private const val LOOK_MS = 300L
    private const val SEEN_MS = 700L   // long enough to see the switch turn on
    private const val PATIENCE_MS = 5 * 60_000L
    private var waiting: Job? = null

    fun once(activity: ComponentActivity, step: Int) = once(activity) { SetupStatus.read(activity).isDone(step) }

    fun once(activity: ComponentActivity, isDone: () -> Boolean) {
        waiting?.cancel()
        if (isDone()) return   // they only want to look at it, or to switch it off
        waiting = activity.lifecycleScope.launch {
            var away = false
            repeat((PATIENCE_MS / LOOK_MS).toInt()) {
                delay(LOOK_MS)
                val here = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                if (here && away) return@launch
                away = !here
                if (away && isDone()) {
                    delay(SEEN_MS)
                    if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        activity.startActivity(Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    }
                    return@launch
                }
            }
        }
    }
}

/**
 * Android's pages open on top of ours, in the same task: only then may [ComeBack] return from them. Without an activity
 * they get a task of their own.
 */
internal fun Context.openOnTop(intent: Intent): Boolean {
    val activity = this as? Activity ?: return open(intent)
    return try {
        activity.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

object SetupIntents {
    fun keyboardList(context: Context) = context.openOnTop(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))

    fun keyboardPicker(context: Context) = context.getSystemService(InputMethodManager::class.java).showInputMethodPicker()

    /** Straight to our own switch where Android allows it, or else to the list of apps. */
    fun notificationAccess(context: Context) {
        val all = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        if (Build.VERSION.SDK_INT < 30) {
            context.openOnTop(all)
            return
        }
        val ours = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(context, MessageListenerService::class.java).flattenToString(),
        )
        if (!context.openOnTop(ours)) context.openOnTop(all)
    }

    /** Where Android keeps "Allow restricted settings". */
    fun appInfo(context: Context) =
        context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null)))

    /** Android 13 and later grey out notification access for apps that did not come from a store. */
    @RequiresApi(33)
    fun fromStore(context: Context): Boolean =
        context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName == "com.android.vending"
}
