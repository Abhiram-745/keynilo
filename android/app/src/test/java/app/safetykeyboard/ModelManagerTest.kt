package app.safetykeyboard

import android.app.job.JobScheduler
import android.net.ConnectivityManager
import android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
import android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED
import android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.model.Connection
import app.safetykeyboard.model.Failure
import app.safetykeyboard.model.ModelDownloader
import app.safetykeyboard.model.ModelManager
import app.safetykeyboard.model.ModelSpec
import app.safetykeyboard.model.ModelState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities

/** When the download starts, waits, and gives up. ModelDownloaderTest covers the bytes. */
@RunWith(RobolectricTestRunner::class)
class ModelManagerTest {
    @get:Rule val folder = TemporaryFolder()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val scheduler = app.getSystemService(JobScheduler::class.java)

    private fun manager(port: Int = 1, free: Long = Long.MAX_VALUE) = ModelManager(
        app, app.graph.settings, CoroutineScope(Dispatchers.Unconfined), possible = true,
        source = ModelDownloader(ModelSpec("http://127.0.0.1:$port/model", "0", 1_000), File(folder.root, "model"), { free }, requireHttps = false),
    )

    @Test
    fun aLostConnectionIsTriedAgain() {
        val model = manager()   // nobody listens on that port
        model.start()
        assertTrue("Android has to start it again", model.work { false })
        assertTrue("${model.status.value}", model.status.value is ModelState.Waiting)
    }

    @Test
    fun aServerInTroubleIsTriedAgainAndAMissingFileIsNot() {
        for ((code, again) in listOf(503 to true, 404 to false)) TinyServer { it.start(code, 0) }.use { server ->
            val model = manager(server.port)
            model.start()
            assertEquals("$code", again, model.work { false })
            assertEquals("$code", again, model.status.value is ModelState.Waiting)
        }
    }

    @Test
    fun aFullPhoneNeedsThePerson() {
        val model = manager(free = 10)
        model.start()
        assertFalse(model.work { false })
        assertEquals(Failure.NO_SPACE, (model.status.value as ModelState.Failed).why)
    }

    @Test
    fun aPauseStaysPaused() {
        val model = manager()
        model.start()
        model.pause()
        assertFalse(model.work { false })
        assertTrue("${model.status.value}", model.status.value is ModelState.Paused)
        assertTrue(scheduler.allPendingJobs.isEmpty())
    }

    @Test
    @Config(sdk = [29, 33])
    @Suppress("DEPRECATION")
    fun olderPhonesAreNotToldTheSize() {
        manager().start()
        assertEquals("they would refuse to start on a slow network", -1L, scheduler.getPendingJob(ModelManager.JOB_ID)!!.estimatedNetworkDownloadBytes)
    }

    @Test
    fun aWaitingDownloadSaysSoAfterARestart() {
        manager().start()
        assertTrue(manager().status.value is ModelState.Waiting)
    }

    @Test
    fun aDroppedConnectionCanBeHurriedAlong() {
        val model = manager()
        model.start(allowMobileData = false)
        assertFalse("nothing has gone wrong yet", (model.status.value as ModelState.Waiting).again)
        model.work { false }
        val dropped = model.status.value as ModelState.Waiting
        assertTrue(dropped.again && dropped.wifiOnly)
        model.start(allowMobileData = false)
        assertFalse((model.status.value as ModelState.Waiting).again)
        assertEquals("still one download", 1, scheduler.allPendingJobs.size)
    }

    @Test
    fun knowsOfflineFromMobileDataAndWifi() = runBlocking {
        val networks = app.getSystemService(ConnectivityManager::class.java)
        val seen = mutableListOf<Connection>()
        val watching = launch(Dispatchers.Unconfined) { manager().connection.collect { seen += it } }
        val callback = shadowOf(networks).networkCallbacks.single()
        fun now(vararg can: Int) = ShadowNetworkCapabilities.newInstance().also { shadowOf(it).run { can.forEach(::addCapability) } }
        val network = ShadowNetwork.newInstance(1)
        callback.onCapabilitiesChanged(network, now(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED))
        callback.onCapabilitiesChanged(network, now(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED, NET_CAPABILITY_NOT_METERED))
        callback.onCapabilitiesChanged(network, now(NET_CAPABILITY_INTERNET, NET_CAPABILITY_NOT_METERED))   // a login page
        callback.onCapabilitiesChanged(network, now(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED, NET_CAPABILITY_NOT_METERED))
        callback.onLost(network)
        assertEquals(listOf(Connection.MOBILE, Connection.WIFI, Connection.OFFLINE, Connection.WIFI, Connection.OFFLINE), seen)
        watching.cancelAndJoin()
        assertTrue("nobody looks any more", shadowOf(networks).networkCallbacks.isEmpty())
    }
}
