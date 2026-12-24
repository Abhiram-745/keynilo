package app.safetykeyboard.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shape of the drop on the tab bar, one frame at a time. */
class WaterTest {
    private fun Water.run(seconds: Float, speed: Float = 0f, held: Boolean = false) =
        repeat((seconds * 60).toInt()) { step(1 / 60f, speed, held) }

    @Test
    fun itStretchesOnTheWayAndSquashesWhenItStops() {
        val water = Water()
        water.run(.5f, speed = 5f, held = true)
        assertTrue("long while it moves", water.stretch > .12f)
        var least = 0f
        repeat(30) {
            water.step(1 / 60f, 0f, true)
            least = minOf(least, water.stretch)
        }
        assertTrue("then short and tall for a moment", least < -.03f)
    }

    @Test
    fun itsSizeKeepsChangingWhileHeld() {
        val water = Water()
        val sizes = List(90) { water.step(1 / 60f, 0f, true); water.breath }
        assertTrue(sizes.max() - sizes.min() > .04f)
    }

    @Test
    fun itLiesFlatAgainAfterItIsLetGo() {
        val water = Water()
        water.splash()
        water.run(1f, speed = -6f, held = true)
        assertFalse(water.calm)
        water.run(3f)
        assertTrue(water.calm)
        water.still()
        assertEquals(0f, water.breath, 0f)
    }

    @Test
    fun aLateFrameDoesNotBlowItUp() {
        val water = Water()
        repeat(100) { water.step(2f, if (it % 2 == 0) 20f else -20f, true) }
        assertTrue(water.stretch in -.2f..(.42f))
    }
}
