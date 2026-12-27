package app.safetykeyboard.detect

import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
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

    /** True while somebody has the keyboard open in a box that is checked. */
    fun inUse(yes: Boolean) {}

    /** Android is short of memory. */
    fun giveBack() {}

    /** The last question got no answer because there was no room for the model. */
    val shortOfMemory: Boolean get() = false

    /** The model could not be started a moment ago. */
    val broken: Boolean get() = false
}

/** What the classifier needs from the native code. Tests put a pretend engine in its place. */
interface Engine {
    val available: Boolean
    fun load(path: ByteArray, system: ByteArray, grammar: ByteArray, contextSize: Int, threads: Int, lean: Boolean): Long
    fun classify(handle: Long, userTurn: ByteArray, maxTokens: Int): ByteArray?
    fun cancel(handle: Long)
    fun free(handle: Long)
}

/** The C++ functions in safety_llama.cpp. Text is passed as UTF-8 bytes, because JNI strings break emoji. */
object NativeLlama : Engine {
    /** False on phones without the needed CPU instructions, or when the app was built without llama.cpp. */
    override val available: Boolean by lazy {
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

    external override fun load(path: ByteArray, system: ByteArray, grammar: ByteArray, contextSize: Int, threads: Int, lean: Boolean): Long
    external override fun classify(handle: Long, userTurn: ByteArray, maxTokens: Int): ByteArray?
    external override fun cancel(handle: Long)
    external override fun free(handle: Long)
}

/**
 * Runs the fine-tuned GGUF model on the phone's CPU.
 *
 * One message at a time on one background thread. The model loads on first use, if [room] says that there is space for it.
 * It is dropped after a few quiet minutes, after one minute when the keyboard is closed, and at once when Android runs
 * short of memory: 1 GB is too much to hold for nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LlamaCppClassifier(
    private val modelFile: File,
    private val grammar: String,
    private val systemPrompt: String = SafetyContract.SYSTEM_PROMPT,
    private val timeoutMs: Long = 30_000,
    private val draftTimeoutMs: Long = 5_000,
    private val arrivedTimeoutMs: Long = 45_000,
    private val idleUnloadMs: Long = 5 * 60_000,
    private val closedUnloadMs: Long = 60_000,
    private val room: () -> Room = { Room.Plenty },
    private val native: Engine = NativeLlama,
    background: CoroutineDispatcher = Dispatchers.Default,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) : SafetyClassifier {

    private val worker = background.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + background)
    private val engine = Mutex()   // [worker] is free for a moment while a check ends, and nobody may unload then
    @Volatile private var handle = 0L
    @Volatile private var closed = false
    @Volatile private var failedUntil = Long.MIN_VALUE
    override val broken: Boolean get() = closed || clock() < failedUntil
    @Volatile private var keyboardOpen = false
    @Volatile private var tiredUntil = Long.MIN_VALUE
    @Volatile override var shortOfMemory = false
        private set
    private var unload: Job? = null

    override suspend fun classify(clean: String, direction: Direction): Verdict? {
        if (readingImage || broken || !modelFile.exists() || !native.available) return null
        // Loading and waiting for an earlier question count too: a warning about a scam must not come minutes later.
        if (direction == Direction.INCOMING) return ask(clean, direction).await(arrivedTimeoutMs)
        // Somebody is about to press Send. Loading takes too long for that, so the rules answer this time.
        if (handle == 0L) {
            warmUp()
            return null
        }
        return ask(clean, direction).await(draftTimeoutMs)
    }

    /** Leaves at once when time is up or nobody waits any more. The native code follows a moment later. */
    private suspend fun Deferred<Verdict?>.await(limitMs: Long): Verdict? = try {
        withTimeoutOrNull(limitMs) { await() }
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
                    native.cancel(current)
                    delay(50)
                }
            }
            val turn = SafetyContract.userTurn(clean, direction).encodeToByteArray()
            val answer = native.classify(current, turn, MAX_ANSWER_TOKENS)
            // Wait until the watchdog has really gone, so it cannot stop the next message by mistake.
            withContext(NonCancellable) { watchdog.cancelAndJoin() }
            unloadLater()
            answer?.let { SafetyContract.parse(it.decodeToString()) }
        }
    }

    override fun warmUp() {
        if (readingImage || broken || handle != 0L || !modelFile.exists() || !native.available) return
        scope.launch(worker) { engine.withLock { if (load()) unloadLater() } }
    }

    /** Runs on [worker]. The timer to unload is off until [unloadLater]. */
    private fun load(): Boolean {
        unload?.cancel()
        if (handle != 0L) return true
        if (broken) return false
        val space = if (clock() < tiredUntil) Room.None else room()
        shortOfMemory = space == Room.None
        if (shortOfMemory) return false   // only for now: the next message asks again
        val threads = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 4)
        handle = native.load(
            modelFile.path.encodeToByteArray(), systemPrompt.encodeToByteArray(), grammar.encodeToByteArray(),
            CONTEXT_TOKENS, threads, lean = space == Room.Lean,
        )
        // Not again at every message. But the phone may just have been short of something, so not never either.
        if (handle == 0L) failedUntil = clock() + FAILED_MS
        return handle != 0L
    }

    private fun unloadLater() {
        unload?.cancel()
        unload = scope.launch {
            delay(if (keyboardOpen) idleUnloadMs else closedUnloadMs)
            withContext(worker) { engine.withLock { release() } }
        }
    }

    override fun inUse(yes: Boolean) {
        if (keyboardOpen == yes) return
        keyboardOpen = yes
        // The timer that is running was set for the other case.
        scope.launch(worker) { engine.withLock { if (handle != 0L) unloadLater() } }
    }

    // Keep draft and notification checks on the rules while the screenshot reader owns memory.
    @Volatile private var readingImage = false

    internal suspend fun <T> withTextModelUnloaded(read: () -> T): T = engine.withLock {
        readingImage = true
        try {
            unload?.cancel()
            release()
            read()
        } finally {
            readingImage = false
        }
    }

    /**
     * Something else than a check: the same model answers [question] in its own words, within [grammar]. Null when there is no model,
     * no room or no time. A message that comes in meanwhile waits for its turn, and a draft gets the rules.
     */
    internal suspend fun write(system: String, grammar: String, question: String, maxTokens: Int, limitMs: Long): String? {
        if (readingImage || broken || !modelFile.exists() || !native.available) return null
        val answer = scope.async {
            engine.withLock {
                unload?.cancel()
                release()   // it was set up for checks, and there is no room for two
                if (readingImage || broken || clock() < tiredUntil || room() == Room.None) return@withLock null
                val threads = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 4)
                val current = native.load(modelFile.path.encodeToByteArray(), system.encodeToByteArray(), grammar.encodeToByteArray(), CONTEXT_TOKENS, threads, lean = true)
                if (current == 0L) return@withLock null
                val caller = currentCoroutineContext().job
                val watchdog = scope.launch {
                    while (caller.isActive && clock() >= tiredUntil) delay(50)
                    while (true) {
                        native.cancel(current)
                        delay(50)
                    }
                }
                try {
                    if (caller.isActive) native.classify(current, question.encodeToByteArray(), maxTokens)?.decodeToString() else null
                } finally {
                    withContext(NonCancellable) { watchdog.cancelAndJoin() }
                    native.free(current)
                }
            }
        }
        return try {
            withTimeoutOrNull(limitMs) { answer.await() }
        } finally {
            answer.cancel()
        }
    }

    /** Lets go of the model, and leaves the phone alone for a while instead of loading it again at the next letter. */
    override fun giveBack() {
        tiredUntil = clock() + REST_MS
        // Also when nothing is loaded yet: it may be loading at this moment.
        scope.launch(worker) {
            engine.withLock {
                unload?.cancel()
                release()
            }
        }
    }

    /** Give the memory back now, for example because the model file is about to be deleted. */
    fun close() {
        scope.launch {
            withContext(worker) {
                closed = true   // a message that is already waiting must not open the file again
                engine.withLock {
                    unload?.cancel()
                    release()
                }
            }
        }
    }

    private fun release() {
        if (handle != 0L) native.free(handle)
        handle = 0L
    }

    private companion object {
        const val CONTEXT_TOKENS = 1024
        const val MAX_ANSWER_TOKENS = 96
        const val REST_MS = 60_000L
        const val FAILED_MS = 5 * 60_000L
    }
}
