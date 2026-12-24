package app.safetykeyboard.island

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.DisplayCutout
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.safetykeyboard.data.Settings
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.animationsOff
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Holds the island over the other apps. The window is there only while there is something to show, and it is never much
 * bigger than what is drawn in it, because the app below gets no touches from under a window.
 */
internal class IslandWindow(
    app: Context,
    private val settings: Settings,
    private val face: StateFlow<Face>,
    scope: CoroutineScope,
    private val actions: IslandActions,
) {
    // A context that knows about the screen. From Android 11 on, a service has to ask for one.
    private val context: Context = if (Build.VERSION.SDK_INT >= 30) {
        app.createDisplayContext(app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
            .createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    } else app
    private val manager = context.getSystemService(WindowManager::class.java)
    private var shown: Shown? = null

    private class Shown(val view: ComposeView, val owner: Owner, val params: LayoutParams)

    init {
        scope.launch {
            face.collect {
                if (it != Face.Hidden) {
                    val view = (shown ?: add())?.view
                    if (it is Face.Noticed) view?.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
        }
    }

    private fun add(): Shown? {
        val owner = Owner()
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val now by face.collectAsState()
                val phone = LocalConfiguration.current   // turned, folded, or a new text size
                val place = remember(phone) { manager.place(context) }
                SafetyTheme(settings.largerText, dark = true) {
                    CompositionLocalProvider(LocalReducedMotion provides remember { context.animationsOff() }) {
                        IslandBody(now, place, actions, onRoom = ::resize, onGone = ::remove)
                    }
                }
            }
        }
        val params = LayoutParams(
            1, 1, LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Never takes the keyboard away from the app below, and lets every touch beside it through.
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            title = "Keynilo island"
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
        }
        return try {
            manager.addView(view, params)
            owner.move(Lifecycle.State.RESUMED)
            Shown(view, owner, params).also { shown = it }
        } catch (_: WindowManager.BadTokenException) {   // the permission went away a moment ago
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun resize(room: DpSize) {
        val shown = shown ?: return
        val density = context.resources.displayMetrics.density
        val wide = (room.width.value * density).roundToInt()
        val high = (room.height.value * density).roundToInt()
        if (shown.params.width == wide && shown.params.height == high) return
        shown.params.width = wide
        shown.params.height = high
        if (shown.view.isAttachedToWindow) manager.updateViewLayout(shown.view, shown.params)
    }

    private fun remove() {
        val gone = shown ?: return
        if (face.value != Face.Hidden) return   // something new came up while it was on its way out
        shown = null
        // Not from inside the drawing that asked for it.
        gone.view.post {
            gone.owner.move(Lifecycle.State.DESTROYED)
            if (gone.view.isAttachedToWindow) manager.removeViewImmediate(gone.view)
        }
    }

    /** The few things that Compose looks for in an activity. */
    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        fun move(to: Lifecycle.State) { registry.currentState = to }
    }
}

/** How wide the screen is, how high the strip with the clock is, and where the camera sits. */
@Suppress("DEPRECATION")   // the old way, for Android 10
private fun WindowManager.place(context: Context): Place {
    val density = context.resources.displayMetrics.density
    val wide: Int
    val bar: Int
    val cutout: DisplayCutout?
    if (Build.VERSION.SDK_INT >= 30) {
        val screen = maximumWindowMetrics
        wide = screen.bounds.width()
        bar = screen.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        cutout = screen.windowInsets.displayCutout
    } else {
        wide = context.resources.displayMetrics.widthPixels
        cutout = defaultDisplay.cutout
        bar = maxOf(cutout?.safeInsetTop ?: 0, (24 * density).roundToInt())
    }
    return Place((wide / density).dp, (bar / density).dp, cutout?.camera(wide)?.let { Camera((it.centerY() / density).dp, (minOf(it.width(), it.height()) / density).dp) })
}

/** A camera in the middle of the top edge, which the island grows out of. One in a corner is of no use to it. */
private fun DisplayCutout.camera(wide: Int): RectF? {
    val hole = RectF(boundingRectTop)
    if (Build.VERSION.SDK_INT >= 31) cutoutPath?.computeBounds(hole, true)   // the box above can be larger than the hole
    return hole.takeIf { !it.isEmpty && abs(it.centerX() - wide / 2f) < wide * .05f && it.width() < wide * .4f }
}
