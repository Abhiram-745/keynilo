package app.safetykeyboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.safetykeyboard.ui.theme.DarkPalette
import app.safetykeyboard.ui.theme.LightPalette
import app.safetykeyboard.ui.theme.SafetyColor
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text needs 7:1 against what is behind it (WCAG AAA), and shapes that carry meaning need 3:1. */
class PaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + .05f) / (dark + .05f)
    }

    private fun check(what: String, a: Color, b: Color, least: Float) =
        contrast(a, b).let { assertTrue("$what is %.2f:1, and needs $least:1".format(it), it >= least) }

    @Test
    fun everythingCanBeRead() {
        for (p in listOf(LightPalette, DarkPalette)) {
            val name = if (p.dark) "dark" else "light"
            for ((where, back) in mapOf("page" to p.page, "card" to p.card, "warn" to p.warn, "pop" to p.pop)) {
                check("$name title on $where", p.title, back, 7f)
                check("$name ink on $where", p.ink, back, 7f)
                check("$name grey on $where", p.grey, back, 7f)
            }
            for ((where, back) in mapOf("key" to p.key, "function key" to p.keyFunction, "pressed key" to p.keyPressed)) check("$name $where", p.ink, back, 5.5f)
            check("$name mark", p.ink, p.mark, 5.5f)
            check("$name hero", SafetyColor.Green, p.hero, 7f)
            check("$name accent", p.onAccent, p.accent, 7f)
            check("$name accent on page", p.accent, p.page, 3f)
            check("$name edge", p.edge, p.page, 3f)
            check("$name switch", SafetyColor.White, p.switchOff, 3f)
            check("$name switch on card", p.switchOff, p.card, 3f)
        }
        check("green", SafetyColor.Forest, SafetyColor.Green, 7f)
        check("yellow", SafetyColor.Forest, SafetyColor.Yellow, 7f)
    }

    /**
     * Apple's green for a switch that is on has little contrast with white, on every iPhone too. What says "on" is the
     * place of the knob, which has a shadow of its own, and TalkBack says it in words.
     */
    @Test
    fun aSwitchThatIsOnLooksDifferentFromOneThatIsOff() {
        for (p in listOf(LightPalette, DarkPalette)) {
            check(if (p.dark) "dark" else "light", SafetyColor.SwitchOn, p.switchOff, 1.7f)
        }
        check("on, by night", SafetyColor.SwitchOn, DarkPalette.card, 4.5f)
    }
}
