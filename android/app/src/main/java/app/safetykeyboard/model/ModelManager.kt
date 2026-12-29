package app.safetykeyboard.model

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.storage.StorageManager
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.NativeLlama
import app.safetykeyboard.detect.Room
import app.safetykeyboard.detect.SafetyPipeline
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Where the model is on its way to the phone. The rules do the checking in every state except [Ready]. */
sealed interface ModelState {
    /** This phone or this build cannot run it, so there is nothing to offer. */
    data object Unsupported : ModelState
    data object NotDownloaded : ModelState
    /** [again] is true after a try that did not work out, so that the person can hurry the next one along. */
    data class Waiting(override val done: Long, val wifiOnly: Boolean, val again: Boolean = false) : ModelState
    data class Downloading(override val done: Long) : ModelState
    data class Paused(override val done: Long) : ModelState
    data class Verifying(override val done: Long) : ModelState
    data class Failed(val why: Failure, override val done: Long) : ModelState
    data object Ready : ModelState

    /** How many bytes are on the phone already. */
    val done: Long get() = 0
    val busy: Boolean get() = this is Waiting || this is Downloading || this is Verifying

    fun percent(total: Long): Int = (done * 100 / total).toInt().coerceIn(0, 100)
}

/** What a download would use right now. A network without working internet, such as a hotel login page, is [OFFLINE]. */
enum class Connection { OFFLINE, MOBILE, WIFI }

/**
 * Starts, stops and reports the download. The work itself runs in [ModelDownloadJob], so Android keeps it going
 * when the person leaves the app, and starts it again when the network comes back.
 */
class ModelManager internal constructor(
    private val context: Context,
    private val settings: Settings,
    private val io: CoroutineScope,
    private val possible: Boolean = offered(context),
    source: ModelDownloader? = null,
) {
    val spec = PhoneModel.of(context)
    private val target = SafetyPipeline.modelFile(context)
    private val downloader = source ?: ModelDownloader(
        spec, target,
        freeSpace = { storage.getAllocatableBytes(storage.getUuidForPath(context.filesDir)) },
        makeRoom = { storage.allocateBytes(storage.getUuidForPath(context.filesDir), it) },
    )
    private val running = AtomicBoolean(false)
    private val stop = AtomicBoolean(false)
    private val state = MutableStateFlow(atRest())
    val status: StateFlow<ModelState> = state

    private fun atRest(): ModelState = when {
        !possible -> ModelState.Unsupported
        target.exists() -> ModelState.Ready
        scheduler.getPendingJob(JOB_ID) != null -> waiting()   // Android will start it again by itself
        downloader.part.length() > 0 -> ModelState.Paused(downloader.part.length())
        else -> ModelState.NotDownloaded
    }

    private fun waiting(again: Boolean = false) = ModelState.Waiting(downloader.saved, !settings.mobileDataAllowed, again)

    init {
        // A model from an older version of the app is of no use any more, and it takes up as much as 2 GB.
        io.launch {
            context.filesDir.listFiles { f -> f.name.startsWith("model") && ".gguf" in f.name && f != downloader.part && !f.name.startsWith(target.name) }?.forEach { it.delete() }
        }
    }

    /** The person pressed Download, Resume or Try again. */
    fun start(allowMobileData: Boolean = settings.mobileDataAllowed) {
        if (!possible || state.value is ModelState.Ready) return
        settings.mobileDataAllowed = allowMobileData
        stop.set(false)
        state.value = waiting()
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, ModelDownloadJob::class.java))
            .setRequiredNetwork(
                NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    .apply { if (!allowMobileData) addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) }
                    .build(),
            )
            .apply {
                // Android 14 has a job type made for this: started by a tap, with its own notification and no time limit.
                // Before that, an ordinary job runs for up to ten minutes at a time and then picks up where it stopped.
                // Do not tell those versions the size: they never start a job that will not finish within its time.
                if (Build.VERSION.SDK_INT >= 34) {
                    setUserInitiated(true)
                    setEstimatedNetworkBytes((spec.bytes - downloader.saved).coerceAtLeast(1), JobInfo.NETWORK_BYTES_UNKNOWN.toLong())
                } else {
                    setBackoffCriteria(10_000, JobInfo.BACKOFF_POLICY_LINEAR)
                }
            }
            .build()
        scheduler.schedule(job)
    }

    /** True once the person has stopped the download, until they start it again. */
    val paused: Boolean get() = stop.get()

    fun pause() {
        stop.set(true)
        scheduler.cancel(JOB_ID)
        if (!running.get()) state.value = atRest()
    }

    /** Remove the model, or a half-finished download, and go back to the rules. */
    fun delete() {
        pause()
        SafetyPipeline.reset()
        io.launch {
            while (running.get()) kotlinx.coroutines.delay(50)
            downloader.delete()
            context.filesDir.listFiles { f -> f.name.startsWith(target.name) }?.forEach { it.delete() }   // what the engine keeps next to it
            state.value = atRest()
        }
    }

    /** Called by the job, on a worker thread. True means "run me again later". */
    internal fun work(stopped: () -> Boolean): Boolean {
        if (!running.compareAndSet(false, true)) return true   // the last run is still letting go of a dead connection
        var again = false
        try {
            val finished = downloader.run(
                keepGoing = { !stop.get() && !stopped() },
                onProgress = { state.value = ModelState.Downloading(it) },
                onVerify = { state.value = ModelState.Verifying(it) },
            )
            again = !finished && !stop.get()   // Android stopped us, not the person
            state.value = when {
                finished -> ModelState.Ready.also { SafetyPipeline.reset() }
                again -> waiting(again = true)
                else -> ModelState.Paused(downloader.saved)
            }
        } catch (e: DownloadException) {
            // A lost connection mends itself, so Android tries again. Anything else needs the person.
            again = e.failure == Failure.NETWORK && !stop.get()
            state.value = when {
                stop.get() -> ModelState.Paused(downloader.saved)
                again -> waiting(again = true)
                else -> ModelState.Failed(e.failure, downloader.saved)
            }
        } finally {
            running.set(false)
        }
        return again
    }

    /** Follows the phone on and off the network for as long as somebody looks at it. */
    val connection: Flow<Connection> = callbackFlow {
        val watcher = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, now: NetworkCapabilities) { trySend(kind(now)) }
            override fun onLost(network: Network) { trySend(Connection.OFFLINE) }
        }
        networks.registerDefaultNetworkCallback(watcher)
        awaitClose { networks.unregisterNetworkCallback(watcher) }
    }.distinctUntilChanged()

    fun connectionNow(): Connection = kind(networks.getNetworkCapabilities(networks.activeNetwork))

    private fun kind(now: NetworkCapabilities?): Connection = when {
        now == null || !now.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) || !now.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> Connection.OFFLINE
        now.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) -> Connection.WIFI
        else -> Connection.MOBILE
    }

    private val storage get() = context.getSystemService(StorageManager::class.java)
    private val networks get() = context.getSystemService(ConnectivityManager::class.java)
    private val scheduler get() = context.getSystemService(JobScheduler::class.java)

    companion object {
        const val JOB_ID = 1

        /**
         * Only offer 1 GB that will be used. A phone without the needed CPU instructions or with too little memory cannot
         * run the model, and a release built with the untuned test model would not listen to it. Debug builds offer it either way, so
         * that the download and the engine can be tested.
         */
        fun offered(context: Context): Boolean = NativeLlama.available && (BuildConfig.MODEL_TUNED || BuildConfig.DEBUG) && Room.possible(context)
    }
}
