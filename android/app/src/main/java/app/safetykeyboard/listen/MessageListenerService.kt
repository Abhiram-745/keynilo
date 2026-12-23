package app.safetykeyboard.listen

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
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

    /** After a restart, look at what arrived while nobody was listening. Never at anything from before the switch was turned on. */
    override fun onListenerConnected() {
        val since = settings.listenedUntil
        if (!settings.checkIncoming || since == 0L) return
        val missed = try {
            activeNotifications.orEmpty()
        } catch (_: RuntimeException) {   // Android may have disconnected us again already
            return
        }
        missed.filter { it.postTime > since }.sortedBy { it.postTime }.forEach(::onNotificationPosted)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!settings.checkIncoming || sbn.packageName !in settings.watchedApps || sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        settings.listenedUntil = maxOf(settings.listenedUntil, sbn.postTime)
        val fresh = messages(n, sbn.postTime).filter { isNew(sbn.packageName, it) }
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
        if (graph.alerts.has(app, message.from, message.text, message.sent)) return
        val verdict = SafetyPipeline.ready(this).check(message.text, Direction.INCOMING)
        graph.stats.addChecked()
        if (verdict.action == Action.ALLOW) return   // a safe message is forgotten here
        val now = System.currentTimeMillis()
        val alert = Alert(app, message.from, message.text, verdict, now)
        graph.alerts.add(alert)
        RiskStore.put(app, RiskStore.Risk(verdict, message.from, alert.id, now))
        Warnings.show(this, alert)
        graph.guardianAlerts.about(verdict)   // nothing, unless this person is in a family and said yes. Look at what goes in: not the message
    }

    /** [time] tells two equal messages in one chat apart. It is 0 when the app does not say. */
    private class Message(val text: String, val from: String, val time: Long, val sent: Long)

    /**
     * The newest messages from other people. Chat apps use MessagingStyle; others only give plain text.
     * More than one, because two quick messages can arrive in a single update, and scams are often split up.
     */
    private fun messages(n: Notification, postTime: Long): List<Message> {
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val chat = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        if (chat != null) {
            // The person is missing from messages that the user sent themselves.
            return chat.messages
                .filter { it.person != null && !it.text.isNullOrBlank() }
                .takeLast(3)
                .map { Message(it.text.toString(), it.person?.name?.toString() ?: title, it.timestamp, it.timestamp) }
        }
        val text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: n.extras.getCharSequence(Notification.EXTRA_TEXT)
        return if (text.isNullOrBlank()) emptyList() else listOf(Message(text.toString(), title, 0, if (n.`when` > 0) n.`when` else postTime))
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

