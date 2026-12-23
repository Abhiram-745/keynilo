package app.safetykeyboard.model

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.NativeLlama
import app.safetykeyboard.detect.SafetyPipeline
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Where the model is on its way to the phone. The rules do the checking in every state except [Ready]. */
sealed interface ModelState {
    /** This phone or this build cannot run it, so there is nothing to offer. */
    data object Unsupported : ModelState
    data object NotDownloaded : ModelState
    data class Waiting(val done: Long, val forWifi: Boolean) : ModelState
    data class Downloading(val done: Long) : ModelState
    data class Paused(val done: Long) : ModelState
    data class Verifying(val done: Long) : ModelState
    data class Failed(val why: Failure, val done: Long) : ModelState
    data object Ready : ModelState

    val busy: Boolean get() = this is Waiting || this is Downloading || this is Verifying
}

/**
 * Starts, stops and reports the download. The work itself runs in [ModelDownloadJob], so Android keeps it going
 * when the person leaves the app, and starts it again when the network comes back.
 */
class ModelManager internal constructor(
    private val context: Context,
    private val settings: Settings,
    private val io: CoroutineScope,
    private val possible: Boolean = offered,
    source: ModelDownloader? = null,
) {
    val spec = ModelSpec(BuildConfig.MODEL_URL, BuildConfig.MODEL_SHA256, BuildConfig.MODEL_BYTES)
    private val target = SafetyPipeline.modelFile(context)
    private val downloader = source ?: ModelDownloader(spec, target)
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

    private fun waiting() = ModelState.Waiting(downloader.saved, forWifi = !settings.mobileDataAllowed && !onWifi())

    init {
        // A model from an older version of the app is of no use any more, and it takes up 800 MB.
        io.launch {
            context.filesDir.listFiles { f -> f.name.startsWith("model") && ".gguf" in f.name && f != target && f != downloader.part }?.forEach { it.delete() }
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
                again -> waiting()
                else -> ModelState.Paused(downloader.saved)
            }
        } catch (e: DownloadException) {
            // A lost connection mends itself, so Android tries again. Anything else needs the person.
            again = e.failure == Failure.NETWORK && !stop.get()
            state.value = when {
                stop.get() -> ModelState.Paused(downloader.saved)
                again -> waiting()
                else -> ModelState.Failed(e.failure, downloader.saved)
            }
        } finally {
            running.set(false)
        }
        return again
    }

    fun onWifi(): Boolean {
        val network = context.getSystemService(ConnectivityManager::class.java)
        return network.getNetworkCapabilities(network.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }

    private val scheduler get() = context.getSystemService(JobScheduler::class.java)

    companion object {
        const val JOB_ID = 1

        /**
         * Only offer 800 MB that will be used. A phone without the needed CPU instructions cannot run the model, and
         * a release built with the untuned test model would not listen to it. Debug builds offer it either way, so
         * that the download and the engine can be tested.
         */
        val offered: Boolean by lazy { NativeLlama.available && (BuildConfig.MODEL_TUNED || BuildConfig.DEBUG) }
    }
}
