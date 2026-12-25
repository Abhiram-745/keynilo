package app.safetykeyboard

import android.app.Notification
import android.app.NotificationManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.Process
import android.provider.Settings.canDrawOverlays
import android.service.notification.StatusBarNotification
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.data.Settings.Nudge
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.island.Face
import app.safetykeyboard.island.Fit
import app.safetykeyboard.island.Hole
import app.safetykeyboard.island.IslandActions
import app.safetykeyboard.island.IslandBody
import app.safetykeyboard.island.IslandScript
import app.safetykeyboard.island.Kind
import app.safetykeyboard.island.Note
import app.safetykeyboard.island.PhoneIsland
import app.safetykeyboard.island.Place
import app.safetykeyboard.island.placeOf
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.listen.NotificationFilter
import app.safetykeyboard.listen.Warnings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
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
import org.robolectric.shadows.ShadowSystemProperties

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
    fun onlyTheSwitchLetsOtherAppsIn() {
        fun checked(everything: Boolean, category: String? = null, watched: Boolean = true) =
            NotificationFilter.shouldCheck("org.example.shop", "us", 0, category, hasMessagingStyle = false, knownApp = false, watched, checkAll = true, everything)
        assertFalse(checked(false))
        assertTrue(checked(true))
        assertFalse("still no music", checked(true, Notification.CATEGORY_TRANSPORT))
        assertFalse("a skipped app stays skipped", checked(true, watched = false))
    }
}

/** The cameras of real phones, as Android describes them: the box around the cutout, in dp. */
internal val PHONES = mapOf(
    "Hole in the middle" to placeOf(412.dp, 52.dp, 193.dp, 13.dp, 219.dp, 39.dp),
    "Small hole" to placeOf(384.dp, 34.dp, 184.dp, 9.dp, 200.dp, 25.dp),
    "Hole high up" to placeOf(360.dp, 28.dp, 171.dp, 4.dp, 189.dp, 22.dp),
    "Two cameras" to placeOf(412.dp, 52.dp, 178.dp, 14.dp, 234.dp, 38.dp),
    "Hole on the left" to placeOf(412.dp, 52.dp, 15.dp, 14.dp, 49.dp, 48.dp),
    "Hole on the right" to placeOf(412.dp, 40.dp, 370.dp, 9.dp, 394.dp, 33.dp),
    "Teardrop" to placeOf(393.dp, 32.dp, 182.dp, 0.dp, 211.dp, 28.dp),
    "Notch" to placeOf(393.dp, 32.dp, 124.dp, 0.dp, 268.dp, 32.dp),
    "Wide notch" to placeOf(393.dp, 34.dp, 82.dp, 0.dp, 311.dp, 32.dp),
    "No camera" to placeOf(360.dp, 24.dp, 0.dp, 0.dp, 0.dp, 0.dp),
)

/** How it goes with the camera. No Android needed. */
class IslandPlaceTest {
    private val faces = listOf(Face.Hidden, Face.Checking(Kind.Mail), Face.Fine(Kind.Mail), Face.Noticed(NOTE), Face.Speaking(NOTE), Face.Waiting(NOTE))

    @Test
    fun everyKindOfCameraIsKnown() = assertEquals(
        listOf(Fit.Around, Fit.Around, Fit.Around, Fit.Around, Fit.Corner, Fit.Corner, Fit.Notch, Fit.Notch, Fit.WideNotch, Fit.Free),
        PHONES.values.map { it.fit },
    )

    @Test
    fun theCameraIsAlwaysInsideTheIsland() {
        for ((phone, place) in PHONES) for (face in faces) {
            val hole = place.hole ?: continue
            if (place.notch && (face == Face.Hidden || face is Face.Waiting && place.hasDrop)) continue   // it hides behind the notch
            val form = place.form(face, rests = true, words = 220.dp)
            val name = "$phone, $face, $form"
            assertTrue(name, form.x - form.width / 2 <= hole.x - hole.width / 2 && form.x + form.width / 2 >= hole.x + hole.width / 2)
            assertTrue(name, form.top <= hole.y - hole.height / 2 && form.bottom >= hole.y + hole.height / 2)
            assertTrue("$name on the screen", form.top >= 0.dp && form.x - form.width / 2 >= 0.dp && form.x + form.width / 2 <= place.width)
        }
    }

    @Test
    fun aSmallIslandHasTheCameraExactlyInItsMiddle() {
        for ((phone, place) in PHONES) if (place.fit == Fit.Around) for (face in faces - Face.Speaking(NOTE)) {
            val form = place.form(face, rests = true, words = 0.dp)
            val hole = place.hole!!
            assertEquals(phone, hole.x.value, form.x.value, .01f)
            assertEquals(phone, hole.y.value, (form.top + form.height / 2).value, .01f)
            assertEquals("$phone stays as high as it was", place.form(Face.Hidden, true, 0.dp).height, form.height)
        }
    }

    @Test
    fun withoutRestingItGoesBackIntoTheCamera() {
        for ((phone, place) in PHONES) {
            val form = place.form(Face.Hidden, rests = false, words = 0.dp)
            val hole = place.hole ?: Hole(0.dp, 0.dp, 0.dp, 0.dp)
            assertTrue(phone, form.width <= hole.width && form.height <= hole.height)
        }
    }

    @Test
    fun whatCanBeTappedHangsBelowTheClock() {
        for ((phone, place) in PHONES) {
            if (place.hasDrop) assertTrue(phone, place.dropTop >= place.bar)
            else assertTrue(phone, place.form(Face.Waiting(NOTE), true, 0.dp).bottom >= place.bar + 44.dp)
            assertTrue("$phone leaves the clock and the battery alone", place.form(Face.Noticed(NOTE), true, 0.dp).width <= max(place.width * .56f, (place.hole?.width ?: 0.dp) + 20.dp))
            assertTrue(phone, place.wordsFrom >= place.bar - 6.dp)
        }
    }

    @Test
    fun aBoxFromTheEdgeIsARoundHoleAtItsEnd() =
        assertEquals(Hole(206.dp, 27.dp, 24.dp, 24.dp), placeOf(412.dp, 52.dp, 194.dp, 0.dp, 218.dp, 39.dp).hole)

    @Test
    fun aCameraAtTheVerySideIsCoveredToTheEdge() {
        for (right in listOf(true, false)) {
            val place = placeOf(392.dp, 49.dp, if (right) 344.dp else 0.dp, 0.dp, if (right) 392.dp else 48.dp, 48.dp)
            assertEquals(Fit.Corner, place.fit)
            for (face in listOf(Face.Hidden, Face.Checking(Kind.Mail), Face.Waiting(NOTE))) {
                val form = place.form(face, rests = true, words = 0.dp)
                assertEquals("$face, $form", if (right) 392f else 0f, (if (right) form.x + form.width / 2 else form.x - form.width / 2).value, .01f)
                assertTrue("$face, $form", form.bottom > 48.dp && form.width > 48.dp && form.corner <= 24.dp)
            }
        }
    }

    @Test
    fun aPersonCanLineItUp() {
        val place = PHONES.getValue("Hole in the middle").nudged(2, -1, 4)
        assertEquals(Hole(208.dp, 25.dp, 30.dp, 30.dp), place.hole)
        assertEquals(208.dp, place.form(Face.Hidden, true, 0.dp).x)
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

    private fun show(still: Boolean = false, place: Place = Place(390.dp, 44.dp), rests: Boolean = false) {
        rule.setContent {
            Frame(still = still) {
                IslandBody(face, place, IslandActions({ done += "open" }, { done += "dismiss" }, { done += "recall" }), rests = rests, onRoom = { room = it }, onGone = { gone = true })
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun itsButtonsWork() {
        show()
        rule.onNodeWithText("See why").performClick()
        rule.onNodeWithContentDescription("Not now").performClick()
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
        assertTrue("$room", room.height > 180.dp && room.height < 320.dp)
        face = Face.Waiting(NOTE)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals("a drop, and a little air", 74.dp, room.width)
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
        rule.onNodeWithText("WhatsApp").assertExists()
        face = Face.Hidden
        rule.waitForIdle()
        assertTrue(gone)
    }

    @Test
    fun aRestingIslandStaysAndTakesNoMoreRoomThanItself() {
        face = Face.Checking(Kind.Mail)
        val place = PHONES.getValue("Hole in the middle")
        show(place = place, rests = true)
        face = Face.Hidden
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        assertFalse(gone)
        val form = place.form(Face.Hidden, true, 0.dp)
        assertEquals(DpSize(form.width, form.bottom), room)
    }

    @Test
    fun withoutACameraItGoesAwayAsSoonAsItMayNotRest() {
        // Its window asks again each time, and says no for as long as the island is supposed to rest.
        var rests by mutableStateOf(true)
        var asked = 0
        rule.setContent { Frame(still = false) { IslandBody(Face.Hidden, PHONES.getValue("No camera"), IslandActions(), rests = rests, onGone = { asked++ }) } }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        val before = asked
        rests = false
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("$before, $asked", asked > before)
    }

    @Test
    @Config(qualifiers = "w412dp-h400dp-mdpi")
    fun nothingShinesThroughWhileTheDropFallsAndComesBack() {
        val place = PHONES.getValue("Hole in the middle")
        rule.setContent { Frame(still = false) { Box(Modifier.fillMaxSize().background(Color.Red)) { IslandBody(face, place, IslandActions(), rests = true, onScreen = true) } } }
        rule.mainClock.advanceTimeBy(2_000)
        rule.mainClock.autoAdvance = false
        for (next in listOf(Face.Waiting(NOTE), Face.Hidden)) {
            face = next
            repeat(40) {
                rule.mainClock.advanceTimeByFrame()
                val picture = rule.onRoot().picture()
                for (y in 14..38 step 4) assertTrue("frame $it to $next, at $y", android.graphics.Color.red(picture.getPixel(206, y)) < 120)
            }
            rule.mainClock.advanceTimeBy(1_500)
        }
    }

    @Test
    fun withACameraInTheCornerTheWholeIslandIsTheDrop() {
        face = Face.Waiting(NOTE)
        show(place = PHONES.getValue("Hole on the left"))
        rule.onNodeWithContentDescription("A message looked off").performClick()
        assertEquals(listOf("recall"), done)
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

    /** That the window closes again is up to DeviceTest: Compose only moves in one window per run here. */
    @Test
    fun itLiesAroundTheCameraOnlyWhenEverySwitchIsOn() {
        ShadowSettings.setCanDrawOverlays(true)
        settings.checkIncoming = true
        settings.islandRests = false
        settings.island = true
        context.graph.island.wake()   // as the listener does when Android starts it
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(windows().isEmpty())
        settings.islandRests = true
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, windows().size)
    }

    @Test
    fun itDoesNotRestWithoutAndroidsSwitchOrWithoutChecks() {
        settings.island = true
        settings.checkIncoming = true
        ShadowSettings.setCanDrawOverlays(false)
        context.graph.island.wake()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(windows().isEmpty())
        ShadowSettings.setCanDrawOverlays(true)
        settings.checkIncoming = false
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(windows().isEmpty())
    }

    @Test
    fun aCorrectionStaysWithinReason() {
        settings.islandNudge = Nudge(500, -500, 3)
        assertEquals(Nudge(40, -30, 3), settings.islandNudge)
    }
}

/** A phone with an island of its own, as Xiaomi describes it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35, 36])
class PhoneIslandTest {
    private val context = ApplicationProvider.getApplicationContext<TestApp>()
    private val settings get() = context.graph.settings
    private val island get() = context.graph.island
    private val notes get() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    /** Answers like the phone does when an app asks if it may use the island. */
    class Phone : ContentProvider() {
        override fun call(method: String, arg: String?, extras: Bundle?) = Bundle().apply {
            putBoolean("canShowFocus", method == "canShowFocus" && extras?.getString("package") == context!!.packageName && letsIn)
        }
        override fun onCreate() = true
        override fun query(uri: Uri, a: Array<out String>?, b: String?, c: Array<out String>?, d: String?) = null
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, a: String?, b: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, a: String?, b: Array<out String>?) = 0
    }

    private fun xiaomi(allows: Boolean) {
        letsIn = allows
        ShadowSystemProperties.override("persist.sys.feature.island", "true")
        Robolectric.buildContentProvider(Phone::class.java).create("miui.statusbar.notification.public")
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        settings.island = true
        island.phone.look()
    }

    private fun warn(): Boolean = island.warn(Sample.bank, 0).also {
        val end = System.currentTimeMillis() + 3_000
        while (notes.isEmpty() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun otherPhonesHaveNone() {
        assertEquals(PhoneIsland.State.None, island.phone.look())
    }

    @Test
    fun aWarningOpensInThePhonesOwnIsland() {
        ShadowSettings.setCanDrawOverlays(false)
        xiaomi(allows = true)
        assertEquals(PhoneIsland.State.Open, island.phone.state)
        assertTrue("without the switch for drawing over apps", island.allowed)
        assertTrue(warn())
        val note = notes.single()
        val said = JSONObject(note.extras.getString("miui.focus.param")!!).getJSONObject("param_v2")
        assertEquals("Take a moment", said.getJSONObject("chatInfo").getString("title"))
        // Every picture and button that it names has to be there.
        val names = Regex("miui\\.focus\\.(pic|action)_\\w+").findAll(said.toString()).map { it.value }.toSet()
        assertEquals(note.extras.getBundle("miui.focus.pics")!!.keySet() + note.extras.getBundle("miui.focus.actions")!!.keySet(), names)
        val alert = Sample.bank
        assertFalse("never the message or its sender", alert.text in said.toString() || alert.from in said.toString() || alert.text in note.extras.toString())
    }

    @Test
    fun itLeavesWhenTheScreenGoesOff() {
        xiaomi(allows = true)
        warn()
        assertEquals(1, notes.size)
        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(notes.isEmpty())
    }

    @Test
    fun itLeavesWhenTheNoteIsDealtWith() {
        xiaomi(allows = true)
        warn()
        island.phone.hide("another one")
        assertEquals(1, notes.size)
        Warnings.dismiss(context, Sample.bank)
        assertTrue(notes.isEmpty())
    }

    @Test
    fun whenThePhoneSaysNoOrThePersonDoesItIsNotUsed() {
        ShadowSettings.setCanDrawOverlays(false)
        xiaomi(allows = false)
        assertEquals(PhoneIsland.State.Closed, island.phone.state)
        assertFalse(island.allowed)
        letsIn = true
        island.phone.look()
        assertTrue(island.allowed)
        settings.islandOfPhone = false
        assertFalse(island.allowed)
    }

    private companion object {
        var letsIn = false
    }
}
