package app.safetykeyboard.detect

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Swap in another engine here, such as LiteRT-LM, without touching the rest of the app. */
interface SafetyClassifier {
    /** Returns null when there is no usable answer. The pipeline then falls back to the regex rules. */
    suspend fun classify(clean: String, direction: Direction): Verdict?

    /** Loading takes seconds, so do it before the first question if one is likely. */
    fun warmUp() {}
}

/** The C++ functions in safety_llama.cpp. Text is passed as UTF-8 bytes, because JNI strings break emoji. */
object NativeLlama {
    /** False on phones without the needed CPU instructions, or when the app was built without llama.cpp. */
    val available: Boolean by lazy {
        hasNeededInstructions() && try {
            System.loadLibrary("safety_llama")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    // The engine is built for these instructions (see CMakeLists.txt). Without this check the app would
    // crash on older phones instead of falling back to the rules.
    private fun hasNeededInstructions(): Boolean = try {
        System.getProperty("os.arch").orEmpty().let { it != "aarch64" && it != "arm64" } ||
            File("/proc/cpuinfo").useLines { lines -> lines.any { "asimddp" in it && "asimdhp" in it } }
    } catch (_: java.io.IOException) {
        false
    }

    external fun load(path: ByteArray, system: ByteArray, grammar: ByteArray, contextSize: Int, threads: Int): Long
    external fun classify(handle: Long, userTurn: ByteArray, maxTokens: Int): ByteArray?
    external fun cancel(handle: Long)
    external fun free(handle: Long)
}

/**
 * Runs the fine-tuned GGUF model on the phone's CPU.
 *
 * One message at a time on one background thread. The model loads on first use and is dropped after
 * a few quiet minutes, because 1 GB of memory is too much to hold for nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LlamaCppClassifier(
    private val modelFile: File,
    private val grammar: String,
    private val systemPrompt: String = SafetyContract.SYSTEM_PROMPT,
    private val timeoutMs: Long = 12_000,
    private val draftTimeoutMs: Long = 5_000,
    private val idleUnloadMs: Long = 5 * 60_000,
) : SafetyClassifier {

    private val worker = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val engine = Mutex()   // [worker] is free for a moment while a check ends, and nobody may unload then
    @Volatile private var handle = 0L
    @Volatile private var broken = false
    private var unload: Job? = null

    override suspend fun classify(clean: String, direction: Direction): Verdict? {
        if (broken || !modelFile.exists() || !NativeLlama.available) return null
        if (direction == Direction.INCOMING) return ask(clean, direction).await(null)
        // Somebody is about to press Send. Loading takes too long for that, so the rules answer this time.
        if (handle == 0L) {
            warmUp()
            return null
        }
        return ask(clean, direction).await(draftTimeoutMs)
    }

    /** Leaves at once when time is up or nobody waits any more. The native code follows a moment later. */
    private suspend fun Deferred<Verdict?>.await(limitMs: Long?): Verdict? = try {
        if (limitMs == null) await() else withTimeoutOrNull(limitMs) { await() }
    } finally {
        cancel()
    }

    private fun ask(clean: String, direction: Direction): Deferred<Verdict?> = scope.async(worker) {
        engine.withLock {
            if (!load()) return@withLock null
            // Coroutines cannot interrupt native code, so a watchdog asks it to stop when time is up, or
            // when nobody is waiting any more because the user typed another letter.
            val current = handle
            val caller = currentCoroutineContext().job
            val watchdog = scope.launch {
                withTimeoutOrNull(timeoutMs) { while (caller.isActive) delay(50) }
                while (true) {
                    NativeLlama.cancel(current)
                    delay(50)
                }
            }
            val turn = SafetyContract.userTurn(clean, direction).encodeToByteArray()
            val answer = NativeLlama.classify(current, turn, MAX_ANSWER_TOKENS)
            // Wait until the watchdog has really gone, so it cannot stop the next message by mistake.
            withContext(NonCancellable) { watchdog.cancelAndJoin() }
            unloadLater()
            answer?.let { SafetyContract.parse(it.decodeToString()) }
        }
    }

    override fun warmUp() {
        if (broken || handle != 0L || !modelFile.exists() || !NativeLlama.available) return
        scope.launch(worker) { engine.withLock { if (load()) unloadLater() } }
    }

    /** Runs on [worker]. The timer to unload is off until [unloadLater]. */
    private fun load(): Boolean {
        unload?.cancel()
        if (handle != 0L) return true
        if (broken) return false
        val threads = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 4)
        handle = NativeLlama.load(
            modelFile.path.encodeToByteArray(), systemPrompt.encodeToByteArray(), grammar.encodeToByteArray(),
            CONTEXT_TOKENS, threads,
        )
        broken = handle == 0L   // a damaged file will not fix itself, so do not retry on every message
        return !broken
    }

    private fun unloadLater() {
        unload = scope.launch {
            delay(idleUnloadMs)
            withContext(worker) { engine.withLock { release() } }
        }
    }

    /** Give the memory back now, for example because the model file is about to be deleted. */
    fun close() {
        scope.launch {
            withContext(worker) {
                broken = true   // a message that is already waiting must not open the file again
                engine.withLock {
                    unload?.cancel()
                    release()
                }
            }
        }
    }

    private fun release() {
        if (handle != 0L) NativeLlama.free(handle)
        handle = 0L
    }

    private companion object {
        const val CONTEXT_TOKENS = 1024
        const val MAX_ANSWER_TOKENS = 96
    }
}
