package app.safetykeyboard

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.NativeLlama
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.vision.ImageCheckResult
import app.safetykeyboard.vision.VisionManager
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/**
 * The real screenshot reader on sample screenshots, on a computer. This is the app's own path from the picture to the
 * verdict: shrinking, the prompt, the engine, and the rules. It needs two files of 546 MB together, so it only runs when asked.
 * GitHub Actions does that in the job "Screenshot reader":
 *
 *     ./gradlew testDebugUnitTest --tests '*VisionEngineTest' -Dsafety.engine.lib=/path/libsafety_llama.so \
 *         -Dsafety.engine.vision=/path/model.gguf -Dsafety.engine.mmproj=/path/mmproj.gguf
 *
 * The main model is not here, so the rules alone judge what was read. How fast it is, and how much memory it takes on a
 * phone, only a phone can tell.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisionEngineTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var vision: VisionManager

    @Before
    fun setUp() {
        val model = System.getProperty("safety.engine.vision")
        val mmproj = System.getProperty("safety.engine.mmproj")
        assumeTrue("no screenshot reader given", System.getProperty("safety.engine.lib") != null && model != null && mmproj != null)
        assertTrue("the engine does not load", NativeLlama.available)
        // The phone of the test says that it has no memory at all, and then the app would not start the reader.
        shadowOf(context.getSystemService(ActivityManager::class.java)).setMemoryInfo(
            ActivityManager.MemoryInfo().apply { totalMem = 8_000_000_000; availMem = 5_000_000_000 },
        )
        fun manager() = VisionManager(context, Settings.get(context), CoroutineScope(Dispatchers.IO), possible = true)
        val names = manager()
        Files.createSymbolicLink(names.modelFile.toPath(), File(model!!).toPath())
        Files.createSymbolicLink(names.mmprojFile.toPath(), File(mmproj!!).toPath())
        vision = manager()
        assertEquals(ModelState.Ready, vision.status.value)
    }

    private fun read(name: String): ImageCheckResult = runBlocking {
        val start = System.nanoTime()
        val result = vision.analyze(Uri.fromFile(File("src/test/resources/vision/$name.png").absoluteFile), context.contentResolver)
        println("== $name, ${(System.nanoTime() - start) / 1_000_000_000} s: ${result.verdict.action} ${result.verdict.reasons}\ncue: ${result.visualCue}\n${result.extractedText}\n")
        result
    }

    /** Examples of what matters most, not a measure of accuracy. The scam_ pictures should get a warning, and the safe_ ones not. */
    @Test
    fun theSamplesAreReadAndJudged() {
        val names = File("src/test/resources/vision").list()!!.map { it.removeSuffix(".png") }.sorted()
        val results = names.associateWith(::read)
        for ((name, result) in results) assertTrue("$name was not read", result.visionUsed)
        for ((name, words) in MUST_READ) {
            assertTrue("$name should say \"$words\"", results.getValue(name).extractedText.contains(words, ignoreCase = true))
        }
        val (missed, alarms) = results.filter { (name, result) -> name.startsWith("scam") != (result.verdict.action != Action.ALLOW) }
            .keys.partition { it.startsWith("scam") }
        println("missed: $missed, false alarms: $alarms")
        assertEquals("harmless pictures got a warning", emptyList<String>(), alarms - KNOWN_ALARMS)
        assertEquals("scams without a warning", emptyList<String>(), missed)
    }

    private companion object {
        /** So that a warning comes from what the reader read, and not from luck. */
        val MUST_READ = mapOf(
            "scam_new_number" to "this is my new number",
            "scam_bank_popup" to "6-digit code",
            "scam_tax_email" to "card number and password",
            "safe_family_chat" to "coming for tea",
            "scam_parcel_text" to "parcel-fee.example/pay",
            "scam_gift_card_dark" to "gift cards",
            "scam_long_chat" to "to my landlord",
        )

        /** A receipt from the bank. The rules alone warn about it, and the main model knows better. */
        val KNOWN_ALARMS = setOf("safe_bank_receipt")
    }
}
