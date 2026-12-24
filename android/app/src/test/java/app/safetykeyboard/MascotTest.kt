package app.safetykeyboard

import android.graphics.RectF
import androidx.core.graphics.PathParser
import app.safetykeyboard.ui.art.MascotShape
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The mascot is drawn by numbers, so its balance can be measured. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MascotTest {
    private fun points(data: String): List<Pair<Float, Float>> =
        PathParser.createPathFromPathData(data).approximate(.01f).toList().chunked(3).map { it[1] to it[2] }

    private fun box(data: String) = points(data).let { p -> RectF(p.minOf { it.first }, p.minOf { it.second }, p.maxOf { it.first }, p.maxOf { it.second }) }

    /** The middle of a shape's area, which is where the eye puts its centre. */
    private fun centre(data: String): Pair<Float, Float> {
        val p = points(data)
        var area = 0.0
        var x = 0.0
        var y = 0.0
        for ((a, b) in p.zip(p.drop(1) + p.first())) {
            val k = a.first.toDouble() * b.second - b.first.toDouble() * a.second
            area += k
            x += (a.first + b.first) * k
            y += (a.second + b.second) * k
        }
        return (x / (3 * area)).toFloat() to (y / (3 * area)).toFloat()
    }

    @Test
    fun everythingSharesOneAxis() {
        for (part in listOf(MascotShape.SHIELD, MascotShape.SMILE, MascotShape.TICK)) assertEquals(part, 60f, box(part).centerX(), .01f)
        assertEquals(60f, centre(MascotShape.SHIELD).first, .01f)
        assertTrue("the outline has two equal halves", points(MascotShape.SHIELD).let { p ->
            p.all { (x, y) -> p.any { (x2, y2) -> kotlin.math.abs(120 - x - x2) < .6f && kotlin.math.abs(y - y2) < .6f } }
        })
    }

    @Test
    fun theFaceSitsOnTheVisualCentre() {
        val top = MascotShape.EYES - 6.5f
        val bottom = box(MascotShape.TICK).bottom + MascotShape.STROKE / 2
        assertEquals(centre(MascotShape.SHIELD).second, (top + bottom) / 2, .1f)
    }

    @Test
    fun theIconsUseTheSameDrawing() {
        val splash = File("src/main/res/drawable/ic_splash.xml").readText()
        for (part in listOf(MascotShape.SHIELD, MascotShape.SMILE, MascotShape.TICK)) assertTrue("ic_splash $part", part in splash)
        assertEquals(2, Regex("""${MascotShape.EYES}A5 6\.5 0 1 1 \d+ ${MascotShape.EYES}A5""").findAll(splash).count())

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
