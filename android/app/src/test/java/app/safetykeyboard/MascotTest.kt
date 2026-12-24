package app.safetykeyboard

import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.core.graphics.PathParser
import app.safetykeyboard.ui.art.GuardianPart
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The mascot and the icons are drawn by numbers, so their balance can be measured. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MascotTest {
    private fun points(data: String): List<Pair<Float, Float>> =
        PathParser.createPathFromPathData(data).approximate(.01f).toList().chunked(3).map { it[1] to it[2] }

    private fun box(data: String) = points(data).let { p -> RectF(p.minOf { it.first }, p.minOf { it.second }, p.maxOf { it.first }, p.maxOf { it.second }) }

    private val guardian = Regex("const SHIELD = '([^']+)'").find(File("../../landing/art/scenery.html").readText())!!.groupValues[1]

    @Test
    fun theGuardianIsMirrored() {
        assertEquals(160f, box(guardian).centerX(), .01f)
        val p = points(guardian)
        assertTrue("the outline has two equal halves", p.all { (x, y) -> p.any { (x2, y2) -> abs(320 - x - x2) < 1f && abs(y - y2) < 1f } })
    }

    @Test
    fun thePartsFitTheirBoxes() {
        for (part in GuardianPart.entries) {
            val image = BitmapFactory.decodeResource(RuntimeEnvironment.getApplication().resources, part.image)
            assertEquals("$part", part.box.width * 2 to part.box.height * 2, image.width.toFloat() to image.height.toFloat())
        }
    }

    @Test
    fun theIconsUseTheSameDrawing() {
        assertTrue("ic_splash", guardian in File("src/main/res/drawable/ic_splash.xml").readText())

        fun normalize(s: String) = s.replace(Regex("""\s+"""), " ").trim()
        val mark = Regex("""d="([^"]+)"""").findAll(File("../../design/keynilo.svg").readText()).map { normalize(it.groupValues[1]) }.toList()
        assertEquals("expected Keynilo shield and sparkle paths", 2, mark.size)
        for (name in listOf("ic_launcher_foreground", "ic_launcher_monochrome")) {
            val icon = normalize(File("src/main/res/drawable/$name.xml").readText())
            for (part in mark) assertTrue("$name missing $part", part in icon)
        }
    }

    @Test
    fun theCheckIconsAreCentred() {
        for (tick in listOf("M8.7 11.6L11 13.9L15.3 9.6", "M4.9 12L9.7 16.8L19.1 7.2", "M9.5 11.9L11.3 13.7L14.5 10.3")) {
            assertTrue(tick in File("src/main/java/app/safetykeyboard/ui/art/SafetyIcons.kt").readText())
            assertEquals(12f, box(tick).centerX(), .01f)
        }
    }
}
