package app.safetykeyboard.vision

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import androidx.core.graphics.scale
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.LinkInspector
import app.safetykeyboard.detect.NativeLlama
import app.safetykeyboard.detect.Room
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.model.DownloadException
import app.safetykeyboard.model.Failure
import app.safetykeyboard.model.ModelDownloader
import app.safetykeyboard.model.ModelSpec
import app.safetykeyboard.model.ModelState
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Native JNI bridge to vision_llama.cpp (SmolVLM-500M-Instruct-Q8_0 via llama.cpp libmtmd). */
object NativeVision {
    external fun analyze(
        modelPath: ByteArray,
        mmprojPath: ByteArray,
        rgb24: ByteArray,
        width: Int,
        height: Int,
        prompt: ByteArray,
        threads: Int,
        maxTokens: Int,
    ): ByteArray?

    external fun cancel()
}

/** Parsed result of a screenshot check: extracted text, optional QR payload, visual note, and safety verdict. */
data class ImageCheckResult(
    val verdict: Verdict,
    val extractedText: String,
    val qrPayload: String?,
    val visualCue: String?,
    val visionUsed: Boolean,
    val marks: List<IntRange>,
)

/** Splits SmolVLM's transcription and optional VISUAL_RISK line cleanly. Pure Kotlin for unit testing. */
object VisionOutput {
    data class Parsed(val text: String, val visualCue: String?)

    fun parse(raw: String): Parsed {
        val marker = Regex("""(?im)^VISUAL_RISK\s*:\s*""")
        val match = marker.find(raw)
        if (match == null) return Parsed(raw.trim().take(2_000), null)
        val text = raw.substring(0, match.range.first).trim().take(2_000)
        val cueRaw = raw.substring(match.range.last + 1).lineSequence().firstOrNull().orEmpty().trim()
        val cue = cueRaw.takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) && !it.startsWith("none.", ignoreCase = true) }
        return Parsed(text, cue?.take(200))
    }

    private val VISUAL_SCAM_CUE = Regex("""(?i)\b(fake|phish\w*|scam\w*|spoof\w*|impersonat\w*|locked|suspend\w*|urgent|payment|demand|transfer|gift card|warning popup|virus|malware)\b""")

    fun mergeVerdict(base: Verdict, qrPayload: String?, qrVerdict: Verdict?, visualCue: String?): Verdict {
        if (base.isCrisis) return base
        var current = base
        if (qrVerdict != null && qrVerdict.action != Action.ALLOW) {
            val reasons = (current.reasons.filterNot { it == "everyday chat" } + "qr code link" + qrVerdict.reasons).distinct().take(3)
            current = if (current.action == Action.ALLOW) {
                qrVerdict.copy(reasons = reasons)
            } else {
                current.copy(action = maxOf(current.action, qrVerdict.action), confidence = maxOf(current.confidence, qrVerdict.confidence), reasons = reasons)
            }
        } else if (qrPayload != null && current.action == Action.ALLOW && LinkInspector.inspect(qrPayload, Direction.INCOMING).verdict != null) {
            current = Verdict(Label.FINANCIAL, 0.85, listOf("qr code link"), Action.WARN, Source.RULES)
        }
        if (current.action == Action.ALLOW && visualCue != null && VISUAL_SCAM_CUE.containsMatchIn(visualCue)) {
            current = Verdict(Label.URGENCY, 0.70, listOf("scare tactic"), Action.WARN, Source.MODEL)
        }
        return current
    }
}

/**
 * Manages the optional ~520 MiB screenshot vision helper (SmolVLM-500M-Instruct-Q8_0 + mmproj-Q8_0)
 * that fits alongside the main 808 MB Llama-3.2-1B model. Reuses [ModelDownloader] for HTTPS Range
 * resume and SHA-256 verification.
 */
class VisionManager(
    private val context: Context,
    private val settings: Settings,
    private val io: CoroutineScope,
    private val possible: Boolean = offered(context),
) {
    val modelSpec = ModelSpec(BuildConfig.VISION_MODEL_URL, BuildConfig.VISION_MODEL_SHA256, BuildConfig.VISION_MODEL_BYTES)
    val mmprojSpec = ModelSpec(BuildConfig.VISION_MMPROJ_URL, BuildConfig.VISION_MMPROJ_SHA256, BuildConfig.VISION_MMPROJ_BYTES)
    val totalBytes: Long = modelSpec.bytes + mmprojSpec.bytes

    val modelFile = File(context.filesDir, "vision-${BuildConfig.VISION_MODEL_SHA256.take(12)}.gguf")
    val mmprojFile = File(context.filesDir, "vision-mmproj-${BuildConfig.VISION_MMPROJ_SHA256.take(12)}.gguf")

    private val modelDownloader = downloader(modelSpec, modelFile)
    private val mmprojDownloader = downloader(mmprojSpec, mmprojFile)

    private val running = AtomicBoolean(false)
    private val stop = AtomicBoolean(false)
    private val state = MutableStateFlow(atRest())
    val status: StateFlow<ModelState> = state

    val paused: Boolean get() = stop.get()

    private fun downloader(spec: ModelSpec, target: File) = ModelDownloader(
        spec, target,
        freeSpace = { storage.getAllocatableBytes(storage.getUuidForPath(context.filesDir)) },
        makeRoom = { storage.allocateBytes(storage.getUuidForPath(context.filesDir), it) },
    )

    private fun savedBytes(): Long = modelDownloader.saved + mmprojDownloader.saved

    private fun atRest(): ModelState = when {
        !possible -> ModelState.Unsupported
        modelFile.exists() && mmprojFile.exists() -> ModelState.Ready
        scheduler.getPendingJob(JOB_ID) != null -> ModelState.Waiting(savedBytes(), !settings.mobileDataAllowed)
        savedBytes() > 0 -> ModelState.Paused(savedBytes())
        else -> ModelState.NotDownloaded
    }

    init {
        io.launch {
            context.filesDir.listFiles { f ->
                f.name.startsWith("vision") && ".gguf" in f.name &&
                    f != modelFile && f != modelDownloader.part &&
                    f != mmprojFile && f != mmprojDownloader.part
            }?.forEach { it.delete() }
        }
    }

    fun start(allowMobileData: Boolean = settings.mobileDataAllowed) {
        if (!possible || state.value is ModelState.Ready) return
        settings.mobileDataAllowed = allowMobileData
        stop.set(false)
        state.value = ModelState.Waiting(savedBytes(), !allowMobileData)
        val remaining = (totalBytes - savedBytes()).coerceAtLeast(1)
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, VisionDownloadJob::class.java))
            .setRequiredNetwork(
                NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    .apply { if (!allowMobileData) addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) }
                    .build(),
            )
            .apply {
                if (Build.VERSION.SDK_INT >= 34) {
                    setUserInitiated(true)
                    setEstimatedNetworkBytes(remaining, JobInfo.NETWORK_BYTES_UNKNOWN.toLong())
                } else {
                    setBackoffCriteria(10_000, JobInfo.BACKOFF_POLICY_LINEAR)
                }
            }
            .build()
        scheduler.schedule(job)
    }

    fun pause() {
        stop.set(true)
        scheduler.cancel(JOB_ID)
        if (!running.get()) state.value = atRest()
    }

    fun delete() {
        pause()
        io.launch {
            while (running.get()) kotlinx.coroutines.delay(50)
            modelDownloader.delete()
            mmprojDownloader.delete()
            state.value = atRest()
        }
    }

    internal fun work(stopped: () -> Boolean): Boolean {
        if (!running.compareAndSet(false, true)) return true
        var again = false
        try {
            val firstDone = modelDownloader.run(
                keepGoing = { !stop.get() && !stopped() },
                onProgress = { state.value = ModelState.Downloading(it + mmprojDownloader.saved) },
                onVerify = { state.value = ModelState.Verifying(it) },
            )
            if (!firstDone) {
                again = !stop.get()
                state.value = if (again) ModelState.Waiting(savedBytes(), !settings.mobileDataAllowed, again = true) else ModelState.Paused(savedBytes())
                return again
            }
            val secondDone = mmprojDownloader.run(
                keepGoing = { !stop.get() && !stopped() },
                onProgress = { state.value = ModelState.Downloading(modelSpec.bytes + it) },
                onVerify = { state.value = ModelState.Verifying(modelSpec.bytes + it) },
            )
            again = !secondDone && !stop.get()
            state.value = when {
                secondDone -> ModelState.Ready
                again -> ModelState.Waiting(savedBytes(), !settings.mobileDataAllowed, again = true)
                else -> ModelState.Paused(savedBytes())
            }
        } catch (e: DownloadException) {
            again = e.failure == Failure.NETWORK && !stop.get()
            state.value = when {
                stop.get() -> ModelState.Paused(savedBytes())
                again -> ModelState.Waiting(savedBytes(), !settings.mobileDataAllowed, again = true)
                else -> ModelState.Failed(e.failure, savedBytes())
            }
        } finally {
            running.set(false)
        }
        return again
    }

    private val scanLock = Mutex()

    /** Offline screenshot check: decodes any QR code immediately, plus runs SmolVLM-500M if downloaded. */
    suspend fun analyze(uri: Uri, resolver: ContentResolver): ImageCheckResult = scanLock.withLock {
        withContext(Dispatchers.Default) { scan(uri, resolver) }
    }

    private suspend fun scan(uri: Uri, resolver: ContentResolver): ImageCheckResult {
        val picture = decode(resolver, uri) ?: return ImageCheckResult(Verdict.SAFE, "", null, null, false, emptyList())
        val willUseVision = state.value is ModelState.Ready && NativeLlama.available
        val qrPayload = try {
            val small = scaleToMaxSide(picture, MAX_QR_SIDE)
            QrScanner.decode(small).also { if (small !== picture) small.recycle() }
        } finally {
            if (!willUseVision) picture.recycle()
        }

        var parsed = VisionOutput.Parsed("", null)
        var usedVision = false
        if (willUseVision) {
            // Release the keyboard model first so peak RAM stays comfortable on 4–6 GB phones.
            val content = ScreenshotTrim.trim(picture)
            if (content !== picture) picture.recycle()
            val pieces = ScreenshotTrim.halves(content).map { half -> scaleToMaxSide(half, MAX_VLM_SIDE).also { if (it !== half) half.recycle() } }
            try {
                val threads = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 4)
                val raw = SafetyPipeline.ready(context).withTextModelUnloaded {
                    pieces.map { piece ->
                        if (Room.now(context, totalBytes) == Room.None) return@map null
                        NativeVision.analyze(
                            modelFile.path.encodeToByteArray(),
                            mmprojFile.path.encodeToByteArray(),
                            toRgb24(piece),
                            piece.width,
                            piece.height,
                            PROMPT.encodeToByteArray(),
                            threads,
                            MAX_TOKENS,
                        )?.decodeToString()?.trim()
                    }
                }
                parsed = VisionOutput.parse(raw.filterNotNull().joinToString("\n"))
                usedVision = null !in raw && parsed.text.isNotBlank()   // half a screenshot is not a checked one
            } finally {
                pieces.forEach { it.recycle() }
            }
        }

        val combined = buildString {
            if (parsed.text.isNotBlank()) append(parsed.text)
            if (!qrPayload.isNullOrBlank()) {
                if (isNotEmpty()) append("\n")
                append(qrPayload)
            }
        }.trim()

        val pipeline = SafetyPipeline.ready(context)
        val baseVerdict = if (combined.isBlank()) Verdict.SAFE else checkText(pipeline, combined)
        val qrVerdict = qrPayload?.let { LinkInspector.inspect(it, Direction.INCOMING).verdict }
        val finalVerdict = VisionOutput.mergeVerdict(baseVerdict, qrPayload, qrVerdict, parsed.visualCue)
        val marks = if (combined.isBlank()) emptyList() else pipeline.highlights(combined, Direction.INCOMING)

        return ImageCheckResult(finalVerdict, combined, qrPayload, parsed.visualCue, usedVision, marks)
    }

    /**
     * The whole text first. A screenshot holds many messages, and a harmless one can hide another: "Is the bike still for sale?" makes
     * a code look like one for a bike lock. So when the whole seems fine, every line has to be fine by itself too.
     */
    private suspend fun checkText(pipeline: SafetyPipeline, text: String): Verdict {
        val whole = pipeline.check(text, Direction.INCOMING)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (whole.action != Action.ALLOW || lines.size < 2) return whole
        return lines.map { pipeline.check(it, Direction.INCOMING) }.firstOrNull { it.action != Action.ALLOW } ?: whole
    }

    /** At nearly full size: the reader gets a part of it, and that part must stay sharp. */
    private fun decode(resolver: ContentResolver, uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_PICTURE_SIDE) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleToMaxSide(src: Bitmap, maxSide: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxSide) return src
        val ratio = maxSide.toFloat() / longest
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return src.scale(w, h)
    }

    private fun toRgb24(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val rgb = ByteArray(w * h * 3)
        var j = 0
        for (px in pixels) {
            rgb[j++] = ((px shr 16) and 0xFF).toByte()
            rgb[j++] = ((px shr 8) and 0xFF).toByte()
            rgb[j++] = (px and 0xFF).toByte()
        }
        return rgb
    }

    private val storage get() = context.getSystemService(StorageManager::class.java)
    private val scheduler get() = context.getSystemService(JobScheduler::class.java)

    companion object {
        const val JOB_ID = 2
        private const val MAX_PICTURE_SIDE = 3_200   // the longest screens there are. Photos are bigger, and get halved
        private const val MAX_QR_SIDE = 1024
        private const val MAX_VLM_SIDE = 768
        private const val MAX_TOKENS = 220
        private const val PROMPT =
            "<|im_start|>User:<__media__>Transcribe ALL visible text in this screenshot accurately, word for word.<end_of_utterance>\nAssistant:"

        fun offered(context: Context): Boolean = NativeLlama.available && Room.possible(context)
    }
}
