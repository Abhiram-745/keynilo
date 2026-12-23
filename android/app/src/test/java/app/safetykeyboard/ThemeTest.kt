package app.safetykeyboard

import android.content.res.Configuration
import android.util.TypedValue
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.data.Settings
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.theme.FadeBetweenThemes
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.isDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Light or dark: as the phone, or as the person chose in Settings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29, 35], fontScale = 1.3f)
class ThemeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var appearance by mutableStateOf(Appearance.SYSTEM)
    private var dark = false
    private var picture = ""
    private var textSize = 0f

    private fun show() {
        rule.setContent {
            SafetyTheme(dark = appearance.isDark()) {
                var taps by remember { mutableStateOf(0) }
                dark = LocalPalette.current.dark
                picture = TypedValue().also { LocalResources.current.getValue(R.drawable.ill_turnon_hand, it, true) }.string.toString()
                textSize = LocalDensity.current.fontScale
                SafetyButton("tapped $taps") { taps++ }
            }
        }
        rule.waitForIdle()
    }

    private fun choose(what: Appearance) {
        appearance = what
        rule.waitForIdle()
    }

    private fun check(night: Boolean) {
        assertEquals("the colours", night, dark)
        assertEquals("the pictures, which are $picture", night, "night" in picture)
        assertEquals("the size of the text stays", 1.3f, textSize)
    }

    @Test
    fun byDayItIsLightUnlessThePersonSaysOtherwise() {
        show()
        check(night = false)
        choose(Appearance.DARK)
        check(night = true)
        choose(Appearance.LIGHT)
        check(night = false)
    }

    @Test
    @Config(qualifiers = "+night")
    fun atNightItIsDarkUnlessThePersonSaysOtherwise() {
        show()
        check(night = true)
        choose(Appearance.LIGHT)
        check(night = false)
        choose(Appearance.DARK)
        check(night = true)
    }

    /** Someone who changes it in Settings wants to go on where they were. */
    @Test
    fun aChangeKeepsThePageThatIsOpen() {
        show()
        rule.onNodeWithText("tapped 0").performClick()
        choose(Appearance.DARK)
        rule.onNodeWithText("tapped 1").assertExists()
        choose(Appearance.SYSTEM)
        rule.onNodeWithText("tapped 1").assertExists()
    }

    @Test
    fun theOldColoursFadeAwayAndNothingStaysBehind() {
        val told = mutableListOf<Boolean>()
        var night by mutableStateOf(false)
        rule.setContent { FadeBetweenThemes(night, still = false, onChange = { told += it }) { dark -> SafetyTheme(dark = dark) { Box { Text(if (dark) "night" else "day") } } } }
        rule.onNodeWithText("day").assertExists()
        assertEquals("nothing has changed yet", emptyList<Boolean>(), told)
        night = true
        rule.waitForIdle()
        rule.onNodeWithText("night").assertExists()
        assertEquals(listOf(true), told)
        // Back and forth before the first change is done.
        rule.mainClock.autoAdvance = false
        night = false
        rule.mainClock.advanceTimeBy(100)
        night = true
        rule.mainClock.advanceTimeBy(48)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("night").assertExists()
        assertTrue("the last word counts", told.last())
        assertEquals("the page alone, with no old picture on top", 1, rule.onRoot().fetchSemanticsNode().children.size)
    }

    @Test
    fun theChoiceIsKept() {
        val settings = Settings.get(rule.activity)
        assertEquals("the phone decides at first", Appearance.SYSTEM, settings.appearance)
        for (choice in Appearance.entries) {
            settings.appearance = choice
            Settings.forgetInstance()
            assertEquals(choice, Settings.get(rule.activity).snapshot.value.appearance)
        }
    }

    @Test
    fun onlySystemLooksAtThePhone() {
        val (day, night) = listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES).map { Configuration().apply { uiMode = it } }
        assertFalse(Appearance.SYSTEM.isDark(day))
        assertTrue(Appearance.SYSTEM.isDark(night))
        assertFalse(Appearance.LIGHT.isDark(night))
        assertTrue(Appearance.DARK.isDark(day))
    }
}
