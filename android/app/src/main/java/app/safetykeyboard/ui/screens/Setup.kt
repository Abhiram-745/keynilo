package app.safetykeyboard.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.NotificationManager
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.safetykeyboard.advice.open
import app.safetykeyboard.listen.MessageListenerService
import kotlinx.coroutines.delay

/** The three switches that live in Android's own settings. */
data class SetupStatus(val keyboardOn: Boolean, val keyboardChosen: Boolean, val notifications: Boolean) {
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
            return SetupStatus(on, on && current == context.packageName, allowed)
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

object SetupIntents {
    fun keyboardList(context: Context) = context.open(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))

    fun keyboardPicker(context: Context) = context.getSystemService(InputMethodManager::class.java).showInputMethodPicker()

    /** Straight to our own switch where Android allows it, or else to the list of apps. */
    fun notificationAccess(context: Context) {
        val all = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        if (Build.VERSION.SDK_INT < 30) {
            context.open(all)
            return
        }
        val ours = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(context, MessageListenerService::class.java).flattenToString(),
        )
        if (!context.open(ours)) context.open(all)
    }

    /** Where Android keeps "Allow restricted settings". */
    fun appInfo(context: Context) =
        context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null)))

    /** Android 13 and later grey out notification access for apps that did not come from a store. */
    @RequiresApi(33)
    fun fromStore(context: Context): Boolean =
        context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName == "com.android.vending"
}
