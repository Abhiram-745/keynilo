package org.example.safetykeyboard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Reads incoming messages from notifications, with the user's consent.
 *
 * Three things must all be true before a message is looked at: the user turned on notification access
 * in Android settings, switched on "check incoming" in this app, and picked the app it came from.
 *
 * What it cannot see: chats that are open on screen (no notification appears), muted chats, messages
 * hidden by the sending app, and one-time codes, which Android 15 and later hides from apps like this.
 */
class MessageListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val settings by lazy { Settings(this) }

    // Apps repost a notification whenever it changes. Hashes let us skip repeats without keeping any text.
    private val seen = ArrayDeque<Int>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!settings.checkIncoming || sbn.packageName !in settings.watchedApps) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val message = latestMessage(n) ?: return

        val hash = listOf(sbn.packageName, message.from, message.text, message.time).hashCode()
        synchronized(seen) {
            if (hash in seen) return
            seen.addLast(hash)
            if (seen.size > 200) seen.removeFirst()
        }
        scope.launch {
            val verdict = SafetyPipeline.get(this@MessageListenerService).check(message.text, Direction.INCOMING)
            if (verdict.action == Action.ALLOW) return@launch
            val risk = RiskStore.Risk(verdict, message.from, TextNormaliser.firstLink(message.text), System.currentTimeMillis())
            RiskStore.put(sbn.packageName, risk)
            Warnings.show(this@MessageListenerService, sbn.packageName, verdict)
        }
    }

    private class Message(val text: String, val from: String, val time: Long)

    /** The newest message from someone else. Chat apps use MessagingStyle; others only give plain text. */
    private fun latestMessage(n: Notification): Message? {
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bundles = if (Build.VERSION.SDK_INT >= 33) {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES, android.os.Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION")
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        if (bundles != null) {
            // senderPerson is null for messages the user sent themselves.
            val last = Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)
                .lastOrNull { it.senderPerson != null && !it.text.isNullOrBlank() } ?: return null
            return Message(last.text.toString(), last.senderPerson?.name?.toString() ?: title, last.timestamp)
        }
        val text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: n.extras.getCharSequence(Notification.EXTRA_TEXT)
        return if (text.isNullOrBlank()) null else Message(text.toString(), title, 0)
    }

    override fun onListenerDisconnected() {
        // Android sometimes unbinds listeners to save memory. Ask to be connected again.
        requestRebind(ComponentName(this, MessageListenerService::class.java))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/** Our own "pause before you reply" notification. It never repeats the message text. */
object Warnings {
    private const val CHANNEL = "warnings"

    fun show(context: Context, app: String, verdict: Verdict) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Safety warnings", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shown when a message looks risky"
            },
        )
        // Android does not let a background service open a screen by itself, so the user taps to see why.
        val open = PendingIntent.getActivity(
            context, app.hashCode(),
            Intent(context, PauseActivity::class.java).putExtra(PauseActivity.EXTRA_APP, app),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val hidden = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Safety check")
            .build()
        val advice = Advice.forIncoming(verdict)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(advice.title)
            .setContentText(advice.summary)
            .setStyle(Notification.BigTextStyle().bigText(advice.summary))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)   // the lock screen only says "Safety check"
            .setPublicVersion(hidden)
            .build()
        manager.notify(app.hashCode(), notification)   // does nothing if the user has not allowed notifications
    }
}
