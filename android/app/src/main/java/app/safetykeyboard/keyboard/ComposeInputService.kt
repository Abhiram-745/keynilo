package app.safetykeyboard.keyboard

import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.CallSuper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import kotlin.math.roundToInt

/**
 * Compose expects to live in an activity. This gives a keyboard window the few things that Compose looks for.
 *
 * The window is as tall as the screen and never changes, with the keyboard at the bottom of it. A window that grows when
 * a warning opens moves under the finger: a tap that is on its way lands on something else, or gets lost.
 * [onComputeInsets] tells Android which part is really keyboard. The rest is see-through, and touches there go to the app.
 */
abstract class ComposeInputService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private var view: ComposeView? = null

    /** Where the keyboard starts, from the top of our view. */
    private var top = 0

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
            setContent {
                Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
                    Box(Modifier.onGloballyPositioned { startsAt(it.positionInRoot().y.roundToInt()) }) { Keyboard() }
                }
            }
        }
    }

    private fun startsAt(y: Int) {
        if (y == top) return
        top = y
        view?.let { it.post { it.requestLayout() } }   // Android only asks for the insets again after a layout
    }

    override fun setInputView(view: View) {
        super.setInputView(view)
        fillTheScreen()
    }

    override fun updateFullscreenMode() {
        super.updateFullscreenMode()   // sets the sizes back
        fillTheScreen()
    }

    private fun fillTheScreen() {
        val window = window?.window ?: return
        window.setLayout(MATCH_PARENT, MATCH_PARENT)
        val area = window.findViewById<View>(android.R.id.inputArea) ?: return
        for (v in listOfNotNull(area, view)) v.layoutParams = (v.layoutParams ?: continue).apply {
            height = MATCH_PARENT
            when (this) {
                is LinearLayout.LayoutParams -> gravity = Gravity.BOTTOM
                is FrameLayout.LayoutParams -> gravity = Gravity.BOTTOM
            }
        }
    }

    override fun onComputeInsets(out: Insets) {
        super.onComputeInsets(out)
        val view = view ?: return
        val decor = view.rootView
        if (!view.isShown) {
            out.contentTopInsets = decor.height
            out.visibleTopInsets = decor.height
            return
        }
        val y = IntArray(2).also(view::getLocationInWindow)[1] + top
        out.contentTopInsets = y
        out.visibleTopInsets = y
        out.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        out.touchableRegion.set(0, y, decor.width, decor.height)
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
