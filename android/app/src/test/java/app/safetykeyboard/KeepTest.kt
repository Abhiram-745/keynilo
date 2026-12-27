package app.safetykeyboard

import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.keep.Keep
import app.safetykeyboard.keep.StartReceiver
import app.safetykeyboard.keep.WatchService
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.ui.screens.KeepStatus
import app.safetykeyboard.ui.screens.Keeping
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Checking goes on without the app being open, and only for somebody who asked for it. tools/test_stays_on.py does this on a real Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class KeepTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val jobs get() = app.getSystemService(JobScheduler::class.java).allPendingJobs
    private val started: Intent? get() = shadowOf(app).nextStartedService

    private fun turnOn(ours: Boolean = true, androids: Boolean = true) {
        app.graph.settings.checkIncoming = ours
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationListenerAccessGranted(ComponentName(app, MessageListenerService::class.java), androids)
    }

    private val service = Robolectric.buildService(WatchService::class.java)

    @After
    fun stop() {
        if (WatchService.running) service.destroy()
    }

    @Test
    fun aRestartOfThePhoneAndAnUpdateBringItBack() {
        turnOn()
        for (what in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) {
            StartReceiver().onReceive(app, Intent(what))
            assertEquals(WatchService::class.java.name, started?.component?.className)
        }
        assertEquals("each planned once: the look, and the list of websites", listOf(3, 5), jobs.map { it.id }.sorted())
        assertTrue("also after a restart", jobs.all { it.isPersisted && it.isPeriodic })
    }

    @Test
    fun nothingRunsWithoutConsent() {
        for ((ours, androids) in listOf(false to true, true to false)) {
            turnOn(ours, androids)
            StartReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
            assertNull(started)
            assertTrue(jobs.isEmpty())
        }
    }

    @Test
    fun switchingItOffStopsEverything() {
        turnOn()
        Keep.follow(app)
        service.create().startCommand(0, 1)
        assertTrue(WatchService.running)
        assertNotNull(shadowOf(service.get()).lastForegroundNotification)
        turnOn(ours = false)
        Keep.follow(app)
        assertTrue(jobs.isEmpty())
        assertEquals(WatchService::class.java.name, shadowOf(app).nextStoppedService?.component?.className)
    }

    /** Android closes an app that asks for such a service and does not show its notification. */
    @Test
    fun itShowsItsNoteEvenWhenItIsNoLongerNeeded() {
        turnOn(ours = false)
        service.create().startCommand(0, 1)
        assertNotNull(shadowOf(service.get()).lastForegroundNotification)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun swipingTheAppAwayPlansAnotherLook() {
        turnOn()
        service.create().startCommand(0, 1).get().onTaskRemoved(null)
        assertTrue(jobs.any { !it.isPeriodic && it.minLatencyMillis in 1..5_000 })
    }

    @Test
    fun onlyXiaomiNeedsItsOwnSwitches() {
        assertEquals(listOf(Keeping.Unlimited), KeepStatus(unlimited = false, autostart = false).steps)
        assertNull(KeepStatus(unlimited = true, autostart = false).next)
        assertEquals(Keeping.Autostart, KeepStatus(unlimited = true, xiaomi = true, autostart = false).next)
        assertFalse(KeepStatus.read(app, app.graph.settings).xiaomi)
    }
}
