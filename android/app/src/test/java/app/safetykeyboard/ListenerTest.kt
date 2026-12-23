package app.safetykeyboard

import android.app.Notification
import android.app.NotificationManager
import android.app.Person
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.listen.MessageListenerService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

/** Notifications in, alerts out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])   // the oldest that we support, and a recent one
class ListenerTest {
    private val context = ApplicationProvider.getApplicationContext<TestApp>()
    private var service = Robolectric.setupService(MessageListenerService::class.java)
    private val settings get() = context.graph.settings
    private val shown get() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
    private val scam = "Hi mum new number, send £300 today please"

    @Before
    fun consent() {
        RiskStore.clearAll()
        settings.checkIncoming = true
        settings.watchedApps = setOf(CHAT)
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun post(n: Notification, app: String = CHAT) {
        @Suppress("DEPRECATION")
        service.onNotificationPosted(StatusBarNotification(app, app, 1, null, 10_000, 0, 0, n, Process.myUserHandle(), 0))
    }

    private fun plain(text: String, from: String = "07700 900482") = Notification.Builder(context, "x").setContentTitle(from).setContentText(text).build()

    private fun chat(vararg messages: Pair<String?, String>) = Notification.Builder(context, "x").setStyle(
        Notification.MessagingStyle(Person.Builder().setName("Me").build()).also { style ->
            messages.forEachIndexed { i, (from, text) -> style.addMessage(text, i.toLong(), from?.let { Person.Builder().setName(it).build() }) }
        },
    ).build()

    /** The check runs in the background, so give it a moment. */
    private fun checked(count: Int) {
        val end = System.currentTimeMillis() + 5_000
        while (context.graph.stats.week.value.last().checked < count && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals(count, context.graph.stats.week.value.last().checked)
        Thread.sleep(150)
    }

    private fun alerts() = runBlocking { context.graph.alerts.loaded() }

    @Test
    fun aScamBecomesAnAlertAndAHeadsUp() {
        post(plain(scam))
        checked(1)
        val alert = alerts().single()
        assertEquals(scam, alert.text)
        assertEquals("07700 900482", alert.from)
        assertEquals(alert.id, RiskStore.get(CHAT)?.alertId)
        val note = shown.single()
        val words = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT).joinToString { note.extras.getCharSequence(it).toString() }
        assertFalse("the heads-up repeats the message", "300" in words || "07700" in words)
        assertNotNull(note.publicVersion)
        assertEquals(alert.id, shadowOf(note.contentIntent).savedIntent.getStringExtra(MainActivity.EXTRA_ALERT))
    }

    @Test
    fun aSafeMessageIsCountedAndForgotten() {
        post(plain("see you at four, bring snacks"))
        checked(1)
        assertTrue(alerts().isEmpty())
        assertTrue(shown.isEmpty())
        assertNull(RiskStore.get(CHAT))
    }

    @Test
    fun nothingIsReadWithoutConsent() {
        settings.checkIncoming = false
        post(plain(scam))
        settings.checkIncoming = true
        post(plain(scam), app = "com.other.app")
        Thread.sleep(300)
        assertEquals(0, context.graph.stats.week.value.last().checked)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun theSameNotificationTwiceIsCheckedOnce() {
        post(chat("Mum" to "hello love"))
        post(chat("Mum" to "hello love"))
        post(chat("Mum" to "hello love", "Mum" to "dinner at six"))
        checked(2)
    }

    @Test
    fun ourOwnMessagesAreLeftAlone() {
        post(chat(null to scam))
        post(chat("Dan" to "ok see you", null to scam))
        checked(1)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun aRestartDoesNotFlagTheSameMessageAgain() {
        post(chat("Dan" to scam))
        checked(1)
        context.graph.alerts.mark(alerts().single().id, AlertState.FINE)
        service = Robolectric.setupService(MessageListenerService::class.java)
        post(chat("Dan" to scam, "Dan" to "are you there?"))
        checked(2)
        assertEquals(AlertState.FINE, alerts().single().state)
    }

    @Test
    fun aGroupSummaryIsSkipped() {
        post(Notification.Builder(context, "x").setContentText(scam).setGroup("g").setGroupSummary(true).build())
        Thread.sleep(300)
        assertEquals(0, context.graph.stats.week.value.last().checked)
    }

    private companion object {
        const val CHAT = "com.whatsapp"
    }
}
