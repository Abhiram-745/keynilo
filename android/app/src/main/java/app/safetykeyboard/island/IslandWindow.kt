package app.safetykeyboard.island

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Path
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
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
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Holds the island over the other apps. The window is there only while there is something to show, and it is never much
 * bigger than what is drawn in it, because the app below gets no touches from under a window.
 */
internal class IslandWindow(
    app: Context,
    private val settings: Settings,
    private val face: StateFlow<Face>,
    private val rests: StateFlow<Boolean>,
    scope: CoroutineScope,
    private val actions: IslandActions,
) {
    // A context that knows about the screen. From Android 11 on, a service has to ask for one.
    private val context = app.overScreen()
    private val manager = context.getSystemService(WindowManager::class.java)
    private var shown: Shown? = null

    private class Shown(val view: ComposeView, val owner: Owner, val params: LayoutParams)

    /** Without the person's own correction. */
    val place: Place get() = manager.place(context)

    init {
        scope.launch {
            combine(face, rests) { now, stays -> now to stays }.collect { (it, stays) ->
                if (it != Face.Hidden || stays) {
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
                val stays by rests.collectAsState()
                val choices by settings.snapshot.collectAsState()
                val nudge = choices.islandNudge
                // Right after a turn or a fold, Android may not know yet where the camera is now. So it looks once more.
                var camera by remember(phone) { mutableStateOf(manager.place(context)) }
                LaunchedEffect(phone) {
                    delay(700)
                    camera = manager.place(context)
                }
                val place = remember(camera, nudge) { camera.nudged(nudge.x, nudge.y, nudge.size) }
                SafetyTheme(choices.largerText, dark = true) {
                    CompositionLocalProvider(LocalReducedMotion provides remember { context.animationsOff() }) {
                        IslandBody(now, place, actions, rests = stays, onRoom = { resize(it, place) }, onGone = ::remove)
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

    @SuppressLint("RtlHardcoded")   // the camera is where it is in every language
    private fun resize(room: DpSize, place: Place) {
        val shown = shown ?: return
        val density = context.resources.displayMetrics.density
        with(shown.params) {
            val before = listOf(width, height, gravity, x)
            // A window without any size would be as big as the screen.
            width = (room.width.value * density).roundToInt().coerceAtLeast(1)
            height = (room.height.value * density).roundToInt().coerceAtLeast(1)
            // It hangs from the camera and never moves sideways, or the island would shake while it grows.
            gravity = Gravity.TOP or if (place.fit != Fit.Corner) Gravity.CENTER_HORIZONTAL else if (place.left) Gravity.LEFT else Gravity.RIGHT
            x = if (place.fit == Fit.Corner) 0 else ((place.axis - place.width / 2).value * density).roundToInt()
            if (before == listOf(width, height, gravity, x)) return
        }
        if (shown.view.isAttachedToWindow) manager.updateViewLayout(shown.view, shown.params)
    }

    private fun remove() {
        val gone = shown ?: return
        if (face.value != Face.Hidden || rests.value) return   // something new came up while it was on its way out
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

private fun Context.overScreen(): Context = if (Build.VERSION.SDK_INT < 30) this else
    createDisplayContext(getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)).createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)

/** What this phone says about the top of its screen. */
@Suppress("DEPRECATION")   // the old way, for Android 10
internal fun WindowManager.place(context: Context): Place {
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
    val hole = cutout?.hole() ?: RectF()
    fun dp(px: Float) = (px / density).dp
    return placeOf(dp(wide.toFloat()), dp(bar.toFloat()), dp(hole.left), dp(hole.top), dp(hole.right), dp(hole.bottom))
}

/** The hole in the top edge. Android 12 and later know its real outline, and earlier ones only a box around it. */
private fun DisplayCutout.hole(): RectF {
    val box = RectF(boundingRectTop)
    if (Build.VERSION.SDK_INT < 31 || box.isEmpty) return box
    // The outline has the cutouts of the other edges in it as well.
    val top = Path().apply { addRect(box, Path.Direction.CW) }
    val outline = cutoutPath ?: return box
    return RectF().also { if (top.op(outline, Path.Op.INTERSECT)) top.computeBounds(it, true) }.takeIf { !it.isEmpty } ?: box
}
