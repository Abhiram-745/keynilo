package app.safetykeyboard.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import androidx.annotation.CallSuper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** Compose expects to live in an activity. This gives a keyboard window the few things that Compose looks for. */
abstract class ComposeInputService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private var view: ComposeView? = null

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    /** Some versions of Android still show or hide the window after onDestroy. The end is the end. */
    private fun move(to: Lifecycle.State) {
        if (registry.currentState != Lifecycle.State.DESTROYED) registry.currentState = to
    }

    /** What is in the window. Not called Content, because ComposeView has a Content of its own that would win below. */
    @Composable
    protected abstract fun Keyboard()

    @CallSuper
    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        move(Lifecycle.State.CREATED)
    }

    /** The strip with Android's own buttons, below the keys, gets the colour of the keyboard. */
    @Suppress("DEPRECATION")   // Android 15 and later draw it see-through, and ignore this
    @Composable
    protected fun ColourTheBar(colour: Color) {
        val window = window?.window ?: return
        SideEffect {
            window.navigationBarColor = colour.toArgb()
            window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = colour.luminance() > .5f
        }
    }

    override fun onCreateInputView(): View {
        // Compose starts from the root of the window, so the owners have to be there and not on our own view.
        window?.window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        view?.disposeComposition()   // Android asks for a new view after every rotation, and never says so to the old one
        return ComposeView(this).also { view = it }.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { Keyboard() }
        }
    }

    @CallSuper
    override fun onWindowShown() {
        super.onWindowShown()
        move(Lifecycle.State.RESUMED)
    }

    /** Animations stop while the keyboard is hidden, so it costs no battery. */
    @CallSuper
    override fun onWindowHidden() {
        move(Lifecycle.State.CREATED)
        super.onWindowHidden()
    }

    @CallSuper
    override fun onDestroy() {
        move(Lifecycle.State.DESTROYED)
        super.onDestroy()
    }

    /** Never cover the chat with a full-screen text box in landscape. The person needs to see what they answer. */
    override fun onEvaluateFullscreenMode() = false
}
