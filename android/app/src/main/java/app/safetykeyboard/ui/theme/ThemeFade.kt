package app.safetykeyboard.ui.theme

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.graphics.createBitmap
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * From light to dark without a flash: a picture of the old colours lies on top and fades away. [content] gets the theme to
 * draw in, a moment after [dark] has asked for it, and [onChange] is called at that same moment.
 */
@Composable
fun FadeBetweenThemes(dark: Boolean, still: Boolean, onChange: (Boolean) -> Unit, content: @Composable (dark: Boolean) -> Unit) {
    val activity = LocalActivity.current
    var shown by remember { mutableStateOf(dark) }
    var before by remember { mutableStateOf<ImageBitmap?>(null) }
    val left = remember { Animatable(0f) }
    LaunchedEffect(dark) {
        if (shown != dark) {
            before = if (still) null else activity?.picture()
            left.snapTo(1f)
            shown = dark
            onChange(dark)
            withFrameNanos {}
            left.animateTo(0f, tween(320))
        }
        before = null
    }
    Box(Modifier.fillMaxSize()) {
        content(shown)
        before?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = left.value }) }
    }
}

/** What is on the screen now, or nothing if that takes too long. */
private suspend fun Activity.picture(): ImageBitmap? = withTimeoutOrNull(250) {
    val view = window.decorView
    if (view.width == 0 || view.height == 0) return@withTimeoutOrNull null
    val picture = createBitmap(view.width, view.height)
    suspendCancellableCoroutine { next ->
        // The window can be gone by now, and then this throws.
        runCatching { PixelCopy.request(window, picture, { next.resume(picture.asImageBitmap().takeIf { _ -> it == PixelCopy.SUCCESS }) }, Handler(Looper.getMainLooper())) }
            .onFailure { next.resume(null) }
    }
}
