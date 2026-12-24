package app.safetykeyboard

import android.app.Notification
import android.app.NotificationManager
import android.os.Looper
import android.os.Process
import android.provider.Settings.canDrawOverlays
import android.service.notification.StatusBarNotification
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.island.Camera
import app.safetykeyboard.island.Face
import app.safetykeyboard.island.IslandActions
import app.safetykeyboard.island.IslandBody
import app.safetykeyboard.island.IslandScript
import app.safetykeyboard.island.Kind
import app.safetykeyboard.island.Note
import app.safetykeyboard.island.Place
import app.safetykeyboard.island.form
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.listen.NotificationFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings

private val NOTE = Note.of(Sample.bank, "WhatsApp")

/** What it shows, and when. No Android needed. */
@OptIn(ExperimentalCoroutinesApi::class)
class IslandScriptTest {
    private fun TestScope.script() = IslandScript(backgroundScope) { currentTime }
    private fun TestScope.wait(ms: Long) = advanceTimeBy(ms + 1)

    @Test
    fun aQuickCheckIsStillSeen() = runTest {
        val s = script()
        s.checking(Kind.Mail)
        s.fine()
        assertEquals(Face.Checking(Kind.Mail), s.face.value)
        wait(IslandScript.LOOK)
        assertEquals(Face.Fine(Kind.Mail), s.face.value)
        wait(IslandScript.NOD)
        assertEquals(Face.Hidden, s.face.value)
    }

    @Test
    fun itNodsOnceAfterTheLastOfSeveralChecks() = runTest {
        val s = script()
        s.checking(Kind.Chat)
        s.checking(Kind.Chat)
        s.fine()
        wait(5_000)
        assertEquals("one is still going", Face.Checking(Kind.Chat), s.face.value)
        s.fine()
        wait(0)
        assertEquals(Face.Fine(Kind.Chat), s.face.value)
    }

    @Test
    fun aWarningWaitsForAndroidsBannerThenSpeaksThenRests() = runTest {
        val s = script()
        s.warn(NOTE, hold = 5_000)
        wait(0)
        assertEquals(Face.Noticed(NOTE), s.face.value)
        wait(4_000)
        assertEquals(Face.Noticed(NOTE), s.face.value)
        wait(1_000)
        assertEquals(Face.Speaking(NOTE), s.face.value)
        wait(IslandScript.READ)
        assertEquals(Face.Waiting(NOTE), s.face.value)
        s.recall()
        wait(0)
        assertEquals(Face.Speaking(NOTE), s.face.value)
        wait(IslandScript.READ + IslandScript.WAIT)
        assertEquals(Face.Hidden, s.face.value)
    }

    @Test
    fun anOrdinaryMessageNeverPushesAWarningAway() = runTest {
        val s = script()
        s.warn(NOTE)
        wait(1_000)
        s.checking(Kind.Chat)
        s.fine()
        wait(1_000)
        assertEquals(Face.Speaking(NOTE), s.face.value)
    }

    @Test
    fun awayIsAway() = runTest {
        val s = script()
        s.warn(NOTE)
        wait(1_000)
        s.dismiss()
        wait(60_000)
        assertEquals(Face.Hidden, s.face.value)
        s.recall()
        assertEquals(Face.Hidden, s.face.value)
    }

    @Test
    fun whatCanBeTappedHangsBelowTheClock() {
        for (place in listOf(Place(390.dp, 44.dp, Camera(24.dp, 14.dp)), Place(320.dp, 24.dp, null), Place(412.dp, 52.dp, Camera(26.dp, 30.dp)))) {
            assertTrue(place.form(Face.Waiting(NOTE), 0.dp).top >= place.bar)
            val open = place.form(Face.Speaking(NOTE), 200.dp)
            assertTrue(open.width <= place.width && open.width <= 400.dp)
            val pill = place.form(Face.Noticed(NOTE), 0.dp)
            assertTrue("leaves the clock and the battery alone", pill.width <= place.width / 2)
        }
    }

    @Test
    fun onlyTheSwitchLetsOtherAppsIn() {
        fun checked(everything: Boolean, category: String? = null, watched: Boolean = true) =
            NotificationFilter.shouldCheck("org.example.shop", "us", 0, category, hasMessagingStyle = false, knownApp = false, watched, checkAll = true, everything)
        assertFalse(checked(false))
        assertTrue(checked(true))
        assertFalse("still no music", checked(true, Notification.CATEGORY_TRANSPORT))
        assertFalse("a skipped app stays skipped", checked(true, watched = false))
    }
}

/** What a finger can do with it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IslandBodyTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private var face by mutableStateOf<Face>(Face.Speaking(NOTE))
    private val done = mutableListOf<String>()
    private var room = DpSize.Zero
    private var gone = false

    private fun show(still: Boolean = false) {
        rule.setContent {
            Frame(still = still) {
                IslandBody(face, Place(390.dp, 44.dp, null), IslandActions({ done += "open" }, { done += "dismiss" }, { done += "recall" }), onRoom = { room = it }, onGone = { gone = true })
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun itsButtonsWork() {
        show()
        rule.onNodeWithText("See why").performClick()
        rule.onNodeWithText("Not now").performClick()
        assertEquals(listOf("open", "dismiss"), done)
    }

    @Test
    fun aFlickUpSendsItAway() {
        show()
        rule.onNodeWithText("Take a moment").performTouchInput { swipeUp(durationMillis = 80) }
        rule.waitForIdle()
        assertEquals(listOf("dismiss"), done)
    }

    @Test
    fun itsWindowIsNoBiggerThanItself() {
        show()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("$room", room.height > 180.dp && room.height < 300.dp)
        face = Face.Waiting(NOTE)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals("a drop, and a little air", 68.dp, room.width)
        rule.onNodeWithContentDescription("A message looked off").performClick()
        assertEquals(listOf("recall"), done)
        face = Face.Hidden
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(gone)
    }

    @Test
    fun withoutMotionItIsSimplyThere() {
        show(still = true)
        rule.onNodeWithText("Money or password ask, in WhatsApp").assertExists()
        face = Face.Hidden
        rule.waitForIdle()
        assertTrue(gone)
    }
}

/** From a notification to the island. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class IslandListenerTest {
    private val context = ApplicationProvider.getApplicationContext<TestApp>()
    private val settings get() = context.graph.settings
    private val service = Robolectric.setupService(MessageListenerService::class.java)
    private val channels get() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.map { it.channelId }

    private fun scam() {
        RiskStore.clearAll()
        settings.checkIncoming = true
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val n = Notification.Builder(context, "x").setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("07700 900482").setContentText("Hi mum new number, send £300 today please").build()
        @Suppress("DEPRECATION")
        service.onNotificationPosted(StatusBarNotification("com.whatsapp", "com.whatsapp", 1, null, 10_000, 0, 0, n, Process.myUserHandle(), 0))
        val end = System.currentTimeMillis() + 5_000
        while (channels.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(10)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun windows(): List<View> {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val it = global.getMethod("getInstance").invoke(null)
        @Suppress("UNCHECKED_CAST")
        return (global.getDeclaredField("mViews").apply { isAccessible = true }.get(it) as List<View>).toList()
    }

    @Test
    fun withoutItTheUsualNoteSpeaksUp() {
        ShadowSettings.setCanDrawOverlays(true)
        scam()
        assertEquals("off until somebody turns it on", listOf("warnings"), channels)
        assertTrue(windows().isEmpty())
    }

    @Test
    fun itNeedsAndroidsSwitchToo() {
        ShadowSettings.setCanDrawOverlays(false)
        settings.island = true
        scam()
        assertFalse(canDrawOverlays(context))
        assertEquals(listOf("warnings"), channels)
        assertTrue(windows().isEmpty())
    }

    @Test
    fun theIslandSpeaksAndTheNoteWaitsQuietly() {
        ShadowSettings.setCanDrawOverlays(true)
        settings.island = true
        scam()
        assertEquals(listOf("warnings_quiet"), channels)
        assertEquals(1, windows().size)
    }
}
