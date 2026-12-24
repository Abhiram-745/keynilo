package app.safetykeyboard.vision

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Gets a screenshot ready for the reader: cuts the empty space off, and a full screen in two. The reader squeezes every picture into the same few squares, so a short message on a
 * tall, empty screen ends up tiny and squashed, and then it reads little more than the sender's name.
 */
object ScreenshotTrim {
    private const val DIFFERENT = 60

    fun trim(picture: Bitmap): Bitmap {
        val w = picture.width
        val h = picture.height
        if (h < w || w < 100) return picture   // not a phone screen
        val row = IntArray(w)
        var top = -1
        var bottom = -1
        var left = w
        var right = 0
        // Not the clock and the battery at the top.
        for (y in h / 20 until h) {
            picture.getPixels(row, 0, w, 0, y, w, 1)
            // The left edge shows the background of this row, also where a bar or a dimmed page starts.
            val background = row[2]
            for (x in 0 until w step 2) if (differ(row[x], background)) {
                if (top < 0) top = y
                bottom = y
                left = minOf(left, x)
                right = maxOf(right, x)
            }
        }
        if (top < 0) return picture
        val margin = w / 40
        top = maxOf(0, top - margin)
        bottom = minOf(h - 1, bottom + margin)
        left = maxOf(0, left - margin)
        right = minOf(w - 1, right + margin)
        return Bitmap.createBitmap(picture, left, top, right - left + 1, bottom - top + 1)
    }

    /** A tall picture as an upper and a lower half, so that the reader sees it less squashed. The cut goes where there are the fewest edges, between two messages. */
    fun halves(picture: Bitmap): List<Bitmap> {
        val w = picture.width
        val h = picture.height
        if (h <= w * 3 / 2) return listOf(picture)
        val row = IntArray(w)
        var cut = h / 2
        var fewest = Int.MAX_VALUE
        for (y in h * 2 / 5 until h * 3 / 5) {
            picture.getPixels(row, 0, w, 0, y, w, 1)
            val edges = (2 until w step 2).count { differ(row[it], row[it - 2]) }
            if (edges < fewest || edges == fewest && abs(y - h / 2) < abs(cut - h / 2)) {
                fewest = edges
                cut = y
            }
        }
        val halves = listOf(Bitmap.createBitmap(picture, 0, 0, w, cut), Bitmap.createBitmap(picture, 0, cut, w, h - cut))
        picture.recycle()
        return halves
    }

    private fun differ(a: Int, b: Int) =
        abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b)) > DIFFERENT
}
