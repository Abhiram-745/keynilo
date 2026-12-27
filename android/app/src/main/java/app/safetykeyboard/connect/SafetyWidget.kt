package app.safetykeyboard.connect

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import android.graphics.text.LineBreaker
import android.os.Build
import android.os.Bundle
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import androidx.core.os.BundleCompat
import app.safetykeyboard.R
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What our widgets on the home screen share. Each is drawn for the exact sizes that the home screen gives it, so that its
 * picture always fits. Anybody can see a home screen, so none of them ever says that something was flagged, or names anybody.
 */
abstract class SafetyWidget : AppWidgetProvider() {
    /** The widget as it is now, [size] in dp. */
    protected abstract fun views(context: Context, size: SizeF): RemoteViews

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { draw(context, manager, it) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = draw(context, manager, id)

    /** Costs next to nothing when nobody has this widget. */
    protected fun redraw(context: Context) {
        val manager = context.getSystemService(AppWidgetManager::class.java) ?: return   // some tablets and TVs have none
        for (id in manager.getAppWidgetIds(ComponentName(context, javaClass))) draw(context, manager, id)
    }

    private fun draw(context: Context, manager: AppWidgetManager, id: Int) {
        val options = manager.getAppWidgetOptions(id)
        fun side(key: String, other: Float) = options.getInt(key).takeIf { it > 0 }?.toFloat() ?: other
        val upright = SizeF(side(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320f), side(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150f))
        val sideways = SizeF(side(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320f), side(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 150f))
        manager.updateAppWidget(
            id,
            if (Build.VERSION.SDK_INT >= 31) {
                val given = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
                val sizes = given.orEmpty().ifEmpty { listOf(upright, sideways) }.distinct().take(4)   // a folding phone has four
                RemoteViews(sizes.associateWith { views(context, it) })
            } else if (upright == sideways) views(context, upright)
            else RemoteViews(views(context, sideways), views(context, upright)),
        )
    }

    companion object {
        /** After a check, and when the person leaves the app. */
        fun refresh(context: Context) {
            HomeWidget().redraw(context)
            WeekWidget().redraw(context)
        }

        /** Android asks the person where to put it. False on home screens that cannot do that. */
        fun offer(context: Context, widget: Class<out SafetyWidget>): Boolean {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
            return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(ComponentName(context, widget), null, null)
        }

        internal fun checkCopied(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0, Intent(context, CheckCopiedActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

internal val Context.density get() = resources.displayMetrics.density
internal fun Context.px(dp: Float) = (dp * density).roundToInt()

/**
 * Words in our own headline type. Android ignores an app's fonts in a widget, so this is a picture of them, which the layout
 * tints for light and dark, and TalkBack reads [words]. They get smaller until they fit [width] x [height] (dp).
 * Returns how high they are, in dp.
 */
internal fun RemoteViews.setHeadline(context: Context, @IdRes id: Int, words: String, size: Float, width: Float, height: Float, lines: Int = 2): Float {
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, R.font.bricolage_grotesque_extrabold)
        color = Color.WHITE
        letterSpacing = -.02f
    }
    val room = context.px(width).coerceAtLeast(1)
    val scale = context.resources.configuration.fontScale
    fun set(at: Float): StaticLayout {
        paint.textSize = at * context.density
        return StaticLayout.Builder.obtain(words, 0, words.length, paint, room)
            .setIncludePad(false).setLineSpacing(0f, .94f).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY).build()
    }
    fun StaticLayout.fits() = getEllipsisCount(lineCount - 1) == 0 && this.height <= context.px(height) && words.split(' ', '\n').all { paint.measureText(it) <= room }
    var at = size * scale
    var set = set(at)
    while (!set.fits() && at > MIN_SIZE) {
        at -= 1f
        set = set(at)
    }
    val wide = (0 until set.lineCount).maxOf { ceil(set.getLineWidth(it)).toInt() }.coerceIn(1, room)
    setImageViewBitmap(id, createBitmap(wide, set.height.coerceAtLeast(1), Bitmap.Config.ALPHA_8).also { set.draw(Canvas(it)) })
    setContentDescription(id, words.replace('\n', ' '))
    return set.height / context.density
}

/** The line under a headline. With large text it may get a little smaller to fit [width] x [height] (dp), and otherwise it goes: half a sentence helps nobody. */
internal fun RemoteViews.setHelp(context: Context, words: String, width: Float, height: Float) {
    val paint = TextPaint()
    val room = context.px(width * .95f).coerceAtLeast(1)   // other phones have other letters
    val largest = 14f * context.resources.configuration.fontScale
    val size = generateSequence(largest) { it - 1 }.takeWhile { it == largest || it >= 13f }.firstOrNull { at ->
        paint.textSize = at * context.density
        val set = StaticLayout.Builder.obtain(words, 0, words.length, paint, room).build()
        set.height <= context.px(height) && set.lineCount <= 3 && words.split(' ').all { paint.measureText(it) <= room }
    }
    setViewVisibility(R.id.widget_help, if (size == null) View.GONE else View.VISIBLE)
    setTextViewText(R.id.widget_help, words)
    setTextViewTextSize(R.id.widget_help, TypedValue.COMPLEX_UNIT_DIP, size ?: 14f)
    setInt(R.id.widget_help, "setMaxWidth", context.px(width))
}

/** Pixels for each dp in a picture as large as the widget. Android refuses a widget whose pictures fill one and a half screens, and there can be four sizes. */
internal fun sharpness(context: Context, size: SizeF): Float {
    val screen = context.resources.displayMetrics
    val most = screen.widthPixels.toFloat() * screen.heightPixels * .3f
    return minOf(screen.density, 3f, sqrt(most / (size.width * size.height).coerceAtLeast(1f)))
}

private const val MIN_SIZE = 13f

/** A picture that stands at the bottom right, [height] dp high, as long as the widget is wide enough for it. */
internal fun RemoteViews.setStanding(context: Context, @IdRes id: Int, size: SizeF, height: Float, end: Float, bottom: Float) =
    setViewPadding(id, 0, context.px((size.height - height - bottom).coerceAtLeast(0f)), context.px(end), context.px(bottom))

/**
 * The sky and the hills. Before Android 12 a widget has to round its own corners, so there they are drawn into one picture.
 * [faint] is for when protection is off.
 */
internal fun RemoteViews.setScenery(context: Context, size: SizeF, faint: Boolean = false) {
    val layers = listOf(R.id.widget_sky to R.drawable.widget_sky, R.id.widget_hills to R.drawable.widget_hills, R.id.widget_ground to R.drawable.widget_ground)
    val alpha = if (faint) 105 else 255
    if (Build.VERSION.SDK_INT >= 31) {
        for ((id, _) in layers) setInt(id, "setImageAlpha", alpha)
        return
    }
    val dp = sharpness(context, size)
    val w = (size.width * dp).roundToInt().coerceAtLeast(1)
    val h = (size.height * dp).roundToInt().coerceAtLeast(1)
    val high = listOf(size.height, HILLS, GROUND)
    val whole = createBitmap(w, h)
    val corner = context.resources.getDimension(R.dimen.widget_corner) / context.density * dp
    Canvas(whole).withClip(Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, Path.Direction.CW) }) {
        layers.forEachIndexed { i, (_, image) -> cover(context, image, w, (high[i] * dp).roundToInt(), h) }
    }
    setImageViewBitmap(R.id.widget_sky, whole)
    setInt(R.id.widget_sky, "setImageAlpha", alpha)
    setViewVisibility(R.id.widget_hills, View.GONE)
    setViewVisibility(R.id.widget_ground, View.GONE)
}

/** Fills the lowest [high] pixels, and cuts off what is too much, as "centerCrop" does. */
private fun Canvas.cover(context: Context, @DrawableRes image: Int, wide: Int, high: Int, bottom: Int) {
    val picture = ResourcesCompat.getDrawable(context.resources, image, context.theme) ?: return
    val scale = maxOf(wide / picture.intrinsicWidth.toFloat(), high / picture.intrinsicHeight.toFloat())
    val w = (picture.intrinsicWidth * scale).roundToInt()
    val h = (picture.intrinsicHeight * scale).roundToInt()
    withClip(0, bottom - high, wide, bottom) {
        withTranslation((wide - w) / 2f, bottom - high + (high - h) / 2f) {
            picture.setBounds(0, 0, w, h)
            picture.draw(this)
        }
    }
}

/** As in widget_scenery.xml. */
private const val HILLS = 104f
private const val GROUND = 46f

/** From this many dp on there is room for words and a picture side by side, or for a large picture under the words. */
internal val SizeF.wide get() = width >= 240
internal val SizeF.tall get() = height >= 230
