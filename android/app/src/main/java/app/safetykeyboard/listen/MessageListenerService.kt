package app.safetykeyboard.listen

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.safetykeyboard.data.Alert
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.graph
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
    private val settings by lazy { graph.settings }

    // Apps repost a notification whenever it changes. Hashes let us skip repeats without keeping any text.
    private val seen = ArrayDeque<Int>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!settings.checkIncoming || sbn.packageName !in settings.watchedApps) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val fresh = messages(n).filter { isNew(sbn.packageName, it) }
        if (fresh.isEmpty()) return
        scope.launch { fresh.forEach { check(sbn.packageName, it) } }
    }

    private fun isNew(app: String, message: Message): Boolean = synchronized(seen) {
        val hash = listOf(app, message.from, message.text, message.time).hashCode()
        if (hash in seen) return@synchronized false
        seen.addLast(hash)
        if (seen.size > 300) seen.removeFirst()
        true
    }

    private suspend fun check(app: String, message: Message) {
        val verdict = SafetyPipeline.get(this).check(message.text, Direction.INCOMING)
        graph.stats.addChecked()
        if (verdict.action == Action.ALLOW) return   // a safe message is forgotten here
        val now = System.currentTimeMillis()
        val alert = Alert(app, message.from, message.text, verdict, now)
        graph.alerts.add(alert)
        RiskStore.put(app, RiskStore.Risk(verdict, message.from, alert.id, now))
        Warnings.show(this, alert)
    }

    private class Message(val text: String, val from: String, val time: Long)

    /**
     * The newest messages from other people. Chat apps use MessagingStyle; others only give plain text.
     * More than one, because two quick messages can arrive in a single update, and scams are often split up.
     */
    private fun messages(n: Notification): List<Message> {
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bundles = if (Build.VERSION.SDK_INT >= 33) {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES, android.os.Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION")
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        if (bundles != null) {
            // senderPerson is null for messages the user sent themselves.
            return Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)
                .filter { it.senderPerson != null && !it.text.isNullOrBlank() }
                .takeLast(3)
                .map { Message(it.text.toString(), it.senderPerson?.name?.toString() ?: title, it.timestamp) }
        }
        val text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: n.extras.getCharSequence(Notification.EXTRA_TEXT)
        return if (text.isNullOrBlank()) emptyList() else listOf(Message(text.toString(), title, 0))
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

