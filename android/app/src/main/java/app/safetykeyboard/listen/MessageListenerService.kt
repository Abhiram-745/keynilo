package app.safetykeyboard.listen

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import app.safetykeyboard.connect.SafetyWidget
import app.safetykeyboard.data.Alert
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Popups
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.graph
import app.safetykeyboard.island.Kind
import app.safetykeyboard.keep.Keep
import app.safetykeyboard.web.Browsers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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

    /** When the notifications arrived that are being checked at this moment. */
    private val underWay = mutableListOf<Long>()

    /** The newest one that arrived. It only counts as looked at once nothing older is [underWay]. */
    private var newest = 0L

    // Apps repost a notification whenever it changes. Hashes let us skip repeats without keeping any text.
    private val seen = ArrayDeque<Int>()

    /** After a restart, look at what arrived while nobody was listening. Never at anything from before the switch was turned on. */
    override fun onListenerConnected() {
        connected.value = true
        Keep.follow(this)
        graph.island.wake()
        val since = settings.listenedUntil
        if (!settings.checkIncoming || since == 0L) return
        val missed = try {
            activeNotifications.orEmpty()
        } catch (_: RuntimeException) {   // Android may have disconnected us again already
            return
        }
        val open = missed.filter { it.postTime > since }.sortedBy { it.postTime }
        // Once more, and that is it. A message that closes the app each time must not keep it from ever starting.
        open.lastOrNull()?.let { settings.listenedUntil = maxOf(since, it.postTime) }
        open.forEach(::onNotificationPosted)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!settings.checkIncoming) return
        val n = sbn.notification
        if (settings.checkPages && sbn.packageName in Browsers.ids) return websiteAlert(sbn)
        val chat = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val allowed = NotificationFilter.shouldCheck(
            pkg = sbn.packageName,
            ownPkg = packageName,
            flags = n.flags,
            category = n.category,
            hasMessagingStyle = chat != null,
            knownApp = sbn.packageName in ChatApps.knownIds,
            watched = settings.watches(sbn.packageName),
            checkAll = settings.checkAllMessages,
            everything = settings.checkEverything,
        )
        if (!allowed) return
        val byPhone = chat == null && n.category !in NotificationFilter.MESSAGE_CATEGORIES
        val fresh = messages(n, chat, sbn.postTime).filter { isNew(sbn.packageName, it) }
            .filterNot { byPhone && PhoneItself.says(this, sbn.packageName, sbn.uid, "${it.from}\n${it.text}") }
        begin(sbn.postTime)
        if (fresh.isEmpty()) return end(sbn.postTime)
        val kind = when {
            n.category == Notification.CATEGORY_EMAIL || ChatApps.mail.any { it.id == sbn.packageName } -> Kind.Mail
            chat != null || n.category == Notification.CATEGORY_MESSAGE || sbn.packageName in ChatApps.knownIds -> Kind.Chat
            else -> Kind.Other
        }
        val bannerUntil = if (hasBanner(sbn)) sbn.postTime + BANNER_MS else 0
        scope.launch {
            fresh.forEach { check(sbn.packageName, it, kind, bannerUntil) }
            end(sbn.postTime)   // not in a finally: a check that was cut short is one to do again
        }
    }

    private fun begin(at: Long) = synchronized(underWay) {
        underWay += at
        newest = maxOf(newest, at)
    }

    /** A check can take the better part of a minute, and phones close apps. What was not finished then is looked at again after the restart. */
    private fun end(at: Long) = synchronized(underWay) {
        underWay -= at
        settings.listenedUntil = maxOf(settings.listenedUntil, minOf(newest, (underWay.minOrNull() ?: Long.MAX_VALUE) - 1))
    }

    /**
     * Websites can send alerts through the browser, and scam sites do little else: "3 viruses found". Those go out of the list, so that nobody
     * taps one, and our own note says why. All others are left alone.
     */
    private fun websiteAlert(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        val danger = Popups.judge("$title\n$text") ?: return
        cancelNotification(sbn.key)
        val alert = Alert(sbn.packageName, title, text, Popups.verdict(danger), System.currentTimeMillis())
        graph.alerts.add(alert)
        Warnings.show(this, alert)
    }

    /** Android drops a banner over the top of the screen for this one, and the island would open behind it. */
    private fun hasBanner(sbn: StatusBarNotification): Boolean = try {
        val ranking = Ranking()
        currentRanking.getRanking(sbn.key, ranking) && ranking.importance >= NotificationManager.IMPORTANCE_HIGH
    } catch (_: RuntimeException) {   // not connected any more
        false
    }

    /** The person has not asked Android for quiet. */
    private fun mayInterrupt(): Boolean = try {
        currentInterruptionFilter.let { it == INTERRUPTION_FILTER_ALL || it == INTERRUPTION_FILTER_UNKNOWN }
    } catch (_: RuntimeException) {
        false
    }

    private fun isNew(app: String, message: Message): Boolean = synchronized(seen) {
        val hash = listOf(app, message.from, message.text, message.time).hashCode()
        if (hash in seen) return@synchronized false
        seen.addLast(hash)
        if (seen.size > 300) seen.removeFirst()
        true
    }

    private suspend fun check(app: String, message: Message, kind: Kind, bannerUntil: Long) {
        if (graph.alerts.has(app, message.from, message.text, message.sent)) return
        val free = mayInterrupt()
        val watching = free && graph.island.checking(kind)
        var flagged = false
        val verdict = try {
            awake { SafetyPipeline.ready(this).check(message.text, Direction.INCOMING, message.from) }.also { flagged = it.action != Action.ALLOW }
        } finally {
            if (watching && !flagged) graph.island.fine()
        }
        if (!settings.checkIncoming || !settings.watches(app)) return   // switched off in the meantime, and that counts for this one too
        graph.stats.addChecked()
        SafetyWidget.refresh(this)
        if (!flagged) return   // a safe message is forgotten here
        val now = System.currentTimeMillis()
        val alert = Alert(app, message.from, message.text, verdict, now)
        graph.alerts.add(alert)
        RiskStore.put(app, RiskStore.Risk(verdict, message.from, alert.id, now))
        val onIsland = free && graph.island.warn(alert, hold = bannerUntil - now)
        Warnings.show(this, alert, quiet = onIsland)
        graph.guardianAlerts.about(verdict)   // nothing, unless this person is in a family and said yes. Look at what goes in: not the message
    }

    /** A phone in a pocket goes back to sleep at once, and the check would stand still until somebody picks it up. */
    private suspend fun <T> awake(work: suspend () -> T): T {
        val lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Keynilo:check")
        lock.acquire(60_000)   // longer than any check may take
        return try {
            work()
        } finally {
            if (lock.isHeld) lock.release()
        }
    }

    /** [time] tells two equal messages in one chat apart. It is 0 when the app does not say. */
    private class Message(val text: String, val from: String, val time: Long, val sent: Long)

    /**
     * The newest messages from other people. Chat apps use MessagingStyle; email apps often use BigText or InboxStyle.
     * More than one, because two quick messages can arrive in a single update, and scams are often split up.
     */
    private fun messages(n: Notification, chat: NotificationCompat.MessagingStyle?, postTime: Long): List<Message> {
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val sent = if (n.`when` > 0) n.`when` else postTime
        if (chat != null) {
            // The person is missing from messages that the user sent themselves.
            return chat.messages
                .filter { it.person != null && !it.text.isNullOrBlank() }
                .takeLast(3)
                .map { Message(it.text.toString(), it.person?.name?.toString() ?: title, it.timestamp, it.timestamp) }
        }
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()
        if (lines.isNotEmpty()) {
            return lines.takeLast(3).map { Message(it, title, 0, sent) }
        }
        val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val sub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        // For email previews where the subject sits in sub-text, include it only when it adds new wording.
        val combined = when {
            body.isEmpty() -> ""
            n.category == Notification.CATEGORY_EMAIL && sub.isNotEmpty() && !sub.equals(title, ignoreCase = true) && sub !in body && '@' !in sub -> "$sub\n$body"
            else -> body
        }
        return if (combined.isBlank()) emptyList() else listOf(Message(combined, title, 0, sent))
    }

    override fun onListenerDisconnected() {
        connected.value = false
        // Android sometimes unbinds listeners to save memory. Ask to be connected again.
        requestRebind(ComponentName(this, MessageListenerService::class.java))
    }

    override fun onDestroy() {
        connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Android hands us new notifications at this moment. */
        val connected = MutableStateFlow(false)

        /** Android's banners stay for five seconds, and need a moment to leave. */
        private const val BANNER_MS = 5_600L
    }
}

