package app.safetykeyboard

import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Engine
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.LlamaCppClassifier
import app.safetykeyboard.detect.Room
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** When the model is in memory and when it is not, with a pretend engine and a clock that can be moved. */
@OptIn(ExperimentalCoroutinesApi::class)
class EngineLifeTest {
    @get:Rule val folder = TemporaryFolder()

    private class Pretend : Engine {
        val loads = mutableListOf<Boolean>()
        @Volatile var inMemory = false
        @Volatile var stuck = false
        var fails = false
        override val available = true
        override fun load(path: ByteArray, system: ByteArray, grammar: ByteArray, contextSize: Int, threads: Int, lean: Boolean): Long {
            loads += lean
            if (fails) return 0
            inMemory = true
            return 7
        }

        override fun classify(handle: Long, userTurn: ByteArray, maxTokens: Int): ByteArray {
            check(inMemory)
            while (stuck) Thread.sleep(5)
            return """{"label":"safe","confidence":0.95,"reasons":["everyday chat"],"action":"allow"}""".encodeToByteArray()
        }

        override fun cancel(handle: Long) {
            stuck = false
        }

        override fun free(handle: Long) {
            inMemory = false
        }
    }

    private val engine = Pretend()
    private var room = Room.Plenty

    private fun TestScope.model() = LlamaCppClassifier(
        folder.newFile("model.gguf"), "", room = { room }, native = engine, background = StandardTestDispatcher(testScheduler), clock = { currentTime },
    )

    private fun TestScope.wait(d: kotlin.time.Duration) {
        testScheduler.advanceTimeBy(d)
        testScheduler.runCurrent()
    }

    @Test
    fun screenshotReleasesTextWeightsAndAllowsImmediateRecheck() = runTest {
        val model = model()
        model.warmUp()
        testScheduler.runCurrent()
        assertTrue(engine.inMemory)
        model.withTextModelUnloaded {
            assertFalse(engine.inMemory)
            model.warmUp()
            testScheduler.runCurrent()
            assertFalse(engine.inMemory)
        }
        assertEquals(Label.SAFE, model.classify("hello", Direction.INCOMING)?.label)
        assertEquals(2, engine.loads.size)
        model.close()
    }

    @Test
    fun aClosedKeyboardLetsGoAfterAMinute() = runTest {
        val model = model()
        model.inUse(true)
        model.warmUp()
        wait(4.minutes)
        assertTrue("somebody is still thinking about what to write", engine.inMemory)
        model.inUse(false)
        wait(50.seconds)
        assertTrue("and may come back at once", engine.inMemory)
        wait(11.seconds)
        assertFalse(engine.inMemory)
    }

    @Test
    fun anOpenKeyboardLetsGoAfterFiveQuietMinutes() = runTest {
        val model = model()
        model.inUse(true)
        model.warmUp()
        wait(3.minutes)
        assertEquals(Label.SAFE, model.classify("hello", Direction.OUTGOING)?.label)
        wait(4.minutes)
        assertTrue("the last question starts the clock again", engine.inMemory)
        wait(2.minutes)
        assertFalse(engine.inMemory)
    }

    @Test
    fun aMessageThatArrivesDoesNotKeepItForLong() = runTest {
        val model = model()
        assertEquals(Label.SAFE, model.classify("hello", Direction.INCOMING)?.label)
        assertTrue(engine.inMemory)
        wait(61.seconds)
        assertFalse(engine.inMemory)
    }

    @Test
    fun withoutRoomTheRulesAnswerAndLaterItTriesAgain() = runTest {
        val model = model()
        room = Room.None
        assertNull(model.classify("hello", Direction.INCOMING))
        assertTrue(model.shortOfMemory)
        assertEquals("nothing was loaded", emptyList<Boolean>(), engine.loads)
        room = Room.Lean
        assertEquals(Label.SAFE, model.classify("hello", Direction.INCOMING)?.label)
        assertFalse(model.shortOfMemory)
        assertEquals("without the second copy", listOf(true), engine.loads)
    }

    @Test
    fun whenAndroidAsksForMemoryItIsGivenAndNotTakenBackAtOnce() = runTest {
        val model = model()
        model.inUse(true)
        model.warmUp()
        wait(1.seconds)
        model.giveBack()
        wait(1.seconds)
        assertFalse(engine.inMemory)
        repeat(5) { model.warmUp(); wait(5.seconds) }
        assertEquals("typing on does not load it again", 1, engine.loads.size)
        wait(40.seconds)
        model.warmUp()
        wait(1.seconds)
        assertTrue(engine.inMemory)
    }

    @Test
    fun aRequestForMemoryCountsWhileItIsStillLoading() = runTest {
        val model = model()
        model.warmUp()
        model.giveBack()
        wait(1.seconds)
        assertFalse(engine.inMemory)
    }

    @Test
    fun aMessageDoesNotWaitForeverForItsAnswer() = runBlocking {
        val model = LlamaCppClassifier(folder.newFile("model.gguf"), "", timeoutMs = 60_000, arrivedTimeoutMs = 200, native = engine)
        engine.stuck = true
        assertNull("the rules answer instead", withTimeout(10.seconds) { model.classify("hello", Direction.INCOMING) })
        withTimeout(10.seconds) { while (engine.stuck) delay(10) }   // and the engine was told to stop
        assertEquals(Label.SAFE, LlamaCppClassifier(folder.newFile("other.gguf"), "", native = engine).classify("hello", Direction.INCOMING)?.label)
    }

    @Test
    fun theRoomFitsWhatWasMeasured() {
        val model = 986_054_688L
        assertEquals(Room.None, Room.of(1_100_000_000, low = false, model))
        assertEquals(Room.Lean, Room.of(1_200_000_000, low = false, model))
        assertEquals(Room.Plenty, Room.of(1_800_000_000, low = false, model))
        assertEquals("the small one fits where the large one does not", Room.Lean, Room.of(600_000_000, low = false, 396_710_464L))
        assertEquals("Android says that it is short", Room.None, Room.of(4_000_000_000, low = true, model))
    }

    @Test
    fun writingTakesTheModelForAMomentAndGivesItBack() = runTest {
        val model = model()
        assertEquals(Label.SAFE, model.classify("hello", Direction.INCOMING)?.label)
        assertTrue(model.write("system", "root ::= [a-z]+", "question", 20, 60_000).orEmpty().isNotEmpty())
        assertFalse("nothing stays behind", engine.inMemory)
        assertEquals("never the second copy", listOf(false, true), engine.loads)
        assertEquals("checks go on as before", Label.SAFE, model.classify("hello", Direction.INCOMING)?.label)
        room = Room.None
        assertNull(model.write("system", "root ::= [a-z]+", "question", 20, 60_000))
        assertEquals(3, engine.loads.size)
    }

    /** One bad moment must not switch the AI off until the phone is started again. */
    @Test
    fun aModelThatDidNotStartGetsAnotherChanceLater() = runTest {
        val model = model()
        engine.fails = true
        repeat(3) { assertNull(model.classify("hello", Direction.INCOMING)) }
        assertEquals("but not at every message", 1, engine.loads.size)
        assertTrue(model.broken)
        engine.fails = false
        wait(5.minutes + 1.seconds)
        assertEquals(Label.SAFE, model.classify("hello", Direction.INCOMING)?.label)
        assertFalse(model.broken)
    }
}
