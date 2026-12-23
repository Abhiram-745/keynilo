package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.KeyboardSurface
import app.safetykeyboard.keyboard.Keys
import app.safetykeyboard.keyboard.SafetyKeyboardService
import app.safetykeyboard.ui.theme.SafetyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The view that the service hands to Android, drawn for real. KeyboardServiceTest covers what the keys do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29, 35])
class KeyboardWindowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** Two-thumb typing: the next key goes down before the last one comes up. */
    @Test
    fun keysActInTheOrderInWhichTheyArePressed() {
        val typed = StringBuilder()
        var picker = 0
        rule.setContent {
            SafetyTheme {
                KeyboardSurface(
                    remember { KeyboardState() },
                    object : Keys {
                        override fun type(text: String) { typed.append(text) }
                        override fun delete() { typed.deleteAt(typed.lastIndex) }
                        override fun deleteWord() = Unit
                        override fun enter() = Unit
                        override fun shield() = Unit
                        override fun switchKeyboard() { picker++ }
                    },
                )
            }
        }
        val space = rule.onNodeWithContentDescription("Space")
        rule.onNodeWithContentDescription("o").performTouchInput { down(center) }
        space.performTouchInput { down(1, center) }
        rule.onNodeWithContentDescription("o").performTouchInput { up() }
        rule.onNodeWithContentDescription("w").performTouchInput { down(2, center) }
        space.performTouchInput { up(1) }
        rule.onNodeWithContentDescription("w").performTouchInput { up(2) }
        assertEquals("o w", typed.toString())
        space.performTouchInput { longClick(durationMillis = 700) }
        assertEquals("holding it opens the list, and types nothing", "o w", typed.toString())
        assertEquals(1, picker)
    }

    /** Android 12 hides the window after it has destroyed the service. */
    @Test
    fun lateCallsAfterTheEndAreHarmless() {
        val service = Robolectric.buildService(SafetyKeyboardService::class.java).create().destroy().get()
        service.onWindowHidden()
        service.onWindowShown()
        assertEquals(Lifecycle.State.DESTROYED, service.lifecycle.currentState)
    }

    @Test
    fun theServiceDrawsTheKeyboard() {
        val service = Robolectric.buildService(SafetyKeyboardService::class.java).create().get()
        rule.runOnUiThread { rule.activity.setContentView(service.onCreateInputView()) }
        for (key in listOf("q", "Shift", "Delete", "Space", "Safety Keyboard", "return")) rule.onNodeWithContentDescription(key).assertExists()
        rule.onNodeWithContentDescription("Safety Keyboard").performClick()
        rule.onNodeWithText("Switch keyboard").assertExists()
        assertEquals("the card is the service's own", "Safety Keyboard", service.state.card?.nudge?.title)
    }
}
