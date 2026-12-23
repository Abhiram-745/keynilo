package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.safetykeyboard.keyboard.SafetyKeyboardService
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
