package app.safetykeyboard

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import app.safetykeyboard.ui.MainTabs
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.theme.DarkPalette
import app.safetykeyboard.ui.theme.LightPalette
import app.safetykeyboard.ui.theme.Palette
import app.safetykeyboard.ui.theme.SafetyColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * PaletteTest checks the colours that we chose. This looks at what is really on the screen: it draws every page by day
 * and by night, finds every word in the picture, and measures it against whatever lies behind it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h2640dp-xhdpi")
class ContrastTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + .05f) / (dark + .05f)
    }

    /** The colour that most of the box has is behind the word. Whatever stands out most from that is the ink. */
    private fun Bitmap.contrastOf(node: SemanticsNode): Float? {
        val box = node.boundsInRoot
        val (left, top) = box.left.toInt().coerceAtLeast(0) to box.top.toInt().coerceAtLeast(0)
        val (wide, high) = box.right.toInt().coerceAtMost(width) - left to box.bottom.toInt().coerceAtMost(height) - top
        if (wide < 8 || high < 8) return null   // scrolled away
        val pixels = IntArray(wide * high).also { getPixels(it, 0, wide, left, top, wide, high) }
        val behind = Color(pixels.toList().groupingBy { it }.eachCount().maxBy { it.value }.key)
        return pixels.distinct().maxOf { contrast(Color(it), behind) }
    }

    private fun look(): List<Pair<String, Float>> {
        val picture = rule.onRoot().picture()
        return rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
            val result = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(result)
            val words = result.firstOrNull()?.layoutInput?.text?.text?.ifBlank { null } ?: return@mapNotNull null
            picture.contrastOf(node)?.let { words to it }
        }
    }

    private fun everyScreen() {
        var name by mutableStateOf(AllScreens.all.keys.first())
        rule.setContent { Frame { key(name) { AllScreens.all.getValue(name)() } } }
        val problems = mutableListOf<String>()
        var words = 0
        for (screen in AllScreens.all.keys) {
            name = screen
            rule.waitForIdle()
            // The end of a longer page would lie under the tab bar, where nobody is meant to read it.
            for (page in rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes()) {
                if (page.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() > 0f) problems += "$screen is longer than the window of this test"
            }
            for ((text, contrast) in look()) {
                words++
                val least = if (text in tabs) APPLES_BLUE else 4.5f
                if (contrast < least) problems += "$screen: \"${text.take(40)}\" is %.2f:1".format(contrast)
            }
        }
        assertEquals(emptyList<String>(), problems)
        assertTrue("it found $words pieces of text", words > 300)
    }

    private val tabs = Tab.entries.map { it.label }

    /** Whatever scrolls under the glass. */
    private fun everyTab(p: Palette, larger: Boolean, open: Float) {
        var behind by mutableStateOf(p.page)
        rule.setContent { Frame(larger) { MainTabs(Tab.Help, {}) { Box(Modifier.fillMaxSize().background(behind)) } } }
        for ((what, colour) in mapOf("page" to p.page, "card" to p.card, "green card" to p.hero, "button" to SafetyColor.Green, "yellow" to SafetyColor.Yellow)) {
            behind = colour
            rule.waitForIdle()
            val seen = look().filter { it.first in tabs }
            assertEquals(tabs.size, seen.size)
            for ((tab, contrast) in seen) {
                val least = if (tab == Tab.Help.label) open else 4.5f
                assertTrue("$tab over $what is %.2f:1".format(contrast), contrast >= least)
            }
        }
    }

    @Test fun everyWordCanBeReadByDay() = everyScreen()
    @Test @Config(qualifiers = "+night") fun everyWordCanBeReadByNight() = everyScreen()
    @Test fun theTabsCanBeReadByDay() = everyTab(LightPalette, larger = false, open = APPLES_BLUE)
    @Test @Config(qualifiers = "+night") fun theTabsCanBeReadByNight() = everyTab(DarkPalette, larger = false, open = APPLES_BLUE)
    @Test fun withLargerTextTheOpenTabIsEasierToRead() = everyTab(LightPalette, larger = true, open = 4.5f)
    @Test @Config(qualifiers = "+night") fun alsoByNight() = everyTab(DarkPalette, larger = true, open = 4.5f)

    private companion object {
        /**
         * The open tab has the blue of Apple's kit, because the design asks for exactly that one. It is fine for a shape
         * and a little pale for a word, which should have 4.5:1. "Larger text" turns it into the blue that Apple itself
         * uses for increased contrast.
         */
        const val APPLES_BLUE = 3f
    }
}
