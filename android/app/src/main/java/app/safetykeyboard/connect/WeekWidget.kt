package app.safetykeyboard.connect

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import androidx.core.graphics.withTranslation
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.graph
import java.time.format.TextStyle
import java.util.Locale

/** The week as a garden: a flower for each day, taller the more was checked, and a watering can next to today's. */
class WeekWidget : SafetyWidget() {
    override fun views(context: Context, size: SizeF): RemoteViews {
        context.graph.stats.refresh()
        return views(context, size, context.graph.stats.week.value)
    }

    companion object {
        internal fun views(context: Context, size: SizeF, week: List<StatsStore.Day>) = RemoteViews(context.packageName, R.layout.widget_week).apply {
            val checked = week.sumOf { it.checked }
            val can = if (!size.wide) 0f else if (size.tall) (size.height * .3f).coerceAtMost(size.width * .22f) else (size.height * .4f).coerceAtMost(size.width * .18f)
            setScenery(context, size)
            setViewVisibility(R.id.widget_art, if (size.wide) View.VISIBLE else View.GONE)
            setStanding(context, R.id.widget_art, size, can, end = 16f, bottom = 15f)
            val room = size.width - 2 * PAD
            val title = if (checked == 0) "Your garden" else if (checked == 1) "1 message checked" else "$checked checked"
            val high = setHeadline(context, R.id.widget_title, title, if (size.tall) 32f else if (size.wide) 24f else 20f, room, 40f + if (size.tall) 40 else 0, lines = if (size.tall) 2 else 1)
            setHelp(context, if (checked == 0) "It grows with every check" else "this week", room, size.height - 16 - high - 3 - (if (checked == 0) 48f else SOIL + bloom(size)))
            val garden = garden(context, size, week, right = if (size.wide) can * CAN + 16 else 0f)
            setImageViewBitmap(R.id.widget_garden, garden)
            setContentDescription(R.id.widget_garden, week.joinToString(", ") { "${it.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)} ${it.checked}" })
            setOnClickPendingIntent(android.R.id.background, open(context, 1, Intent(context, MainActivity::class.java)))
        }

        /** How high the tallest flower is: as high as the words above allow. */
        private fun bloom(size: SizeF) = (size.height - SOIL - if (size.tall) 128f else 74f).coerceIn(34f, 150f)

        private fun garden(context: Context, size: SizeF, week: List<StatsStore.Day>, right: Float): Bitmap {
            val dp = sharpness(context, size)
            val whole = createBitmap((size.width * dp).toInt().coerceAtLeast(1), (size.height * dp).toInt().coerceAtLeast(1))
            val canvas = Canvas(whole).apply { scale(dp, dp) }
            val left = 14f
            val step = (size.width - left - (if (right > 0) right + 4 else left)) / week.size
            val soil = size.height - SOIL
            val most = week.maxOf { it.checked }.coerceAtLeast(1)
            val high = bloom(size)
            val head = (step * .94f).coerceAtMost(if (size.tall) 40f else 30f)
            val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            val leaf = Paint(Paint.ANTI_ALIAS_FLAG)
            val letter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = ResourcesCompat.getFont(context, R.font.dm_sans_bold)
                textAlign = Paint.Align.CENTER
                textSize = 12f
            }
            week.forEachIndexed { i, day ->
                val x = left + step * (i + .5f)
                val today = i == week.lastIndex
                val sway = if (i % 2 == 0) 2.5f else -2.5f
                val tall = if (day.checked == 0) 14f else high * (.42f + .58f * day.checked / most) - head / 2
                stem.strokeWidth = if (day.checked == 0) 2.4f else 3.2f
                stem.color = if (day.checked == 0) LEAF else STEM
                val top = soil - tall
                canvas.drawPath(Path().apply {
                    moveTo(x, soil + 2)
                    cubicTo(x + sway, soil - tall * .4f, x - sway, soil - tall * .7f, x, top)
                }, stem)
                fun leaf(y: Float, side: Int, length: Float) = canvas.withRotation(-28f * side, x, y) {
                    leaf.color = if (side > 0 || day.checked == 0) LEAF else STEM
                    drawPath(Path().apply {
                        moveTo(x, y)
                        quadTo(x + side * length * .5f, y - length * .42f, x + side * length, y)
                        quadTo(x + side * length * .5f, y + length * .3f, x, y)
                    }, leaf)
                }
                if (day.checked == 0) {
                    leaf(top + 1, 1, 11f)
                    leaf(top + 1, -1, 11f)
                } else {
                    if (tall > 16) leaf(soil - tall * .3f, if (i % 2 == 0) 1 else -1, 11f)
                    if (tall > 34) leaf(soil - tall * .5f, if (i % 2 == 0) -1 else 1, 10f)
                    val r = head / 2 * (.8f + .2f * day.checked / most)
                    val flower = ResourcesCompat.getDrawable(context.resources, FLOWERS[day.date.dayOfWeek.value % FLOWERS.size], null)
                    canvas.withRotation(sway * 4, x, top) {
                        withTranslation(x - r, top - r) {
                            scale(2 * r / SHARP, 2 * r / SHARP)
                            flower?.setBounds(0, 0, SHARP, SHARP)
                            flower?.draw(this)
                        }
                    }
                }
                val name = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.UK)
                if (today) {
                    leaf.color = GREEN
                    canvas.drawRoundRect(RectF(x - 9, size.height - 22, x + 9, size.height - 5), 8.5f, 8.5f, leaf)
                }
                letter.color = if (today) FOREST else WHITE
                canvas.drawText(name, x, size.height - 9.3f, letter)
            }
            return whole
        }

        private const val PAD = 18f
        /** Where the stems begin, from the bottom. */
        private const val SOIL = 27f
        /** How much wider the picture of the can is than high. */
        private const val CAN = 1.45f
        private const val SHARP = 200
        private const val STEM = 0xFF3FA845.toInt()
        private const val LEAF = 0xFF7BD35A.toInt()
        private const val GREEN = 0xFF9FE870.toInt()
        private const val FOREST = 0xFF163300.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        @get:DrawableRes private val FLOWERS = intArrayOf(R.drawable.art_flower_coral, R.drawable.art_flower_daisy, R.drawable.art_flower_gold)
    }
}
