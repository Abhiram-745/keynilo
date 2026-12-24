package app.safetykeyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.LinkInspector
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.vision.QrScanner
import app.safetykeyboard.vision.ScreenshotTrim
import app.safetykeyboard.vision.VisionOutput
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisionTest {
    private fun qrBitmap(text: String, size: Int = 240): Bitmap {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }

    @Test
    fun parsesTranscriptionAndVisualRisk() {
        val parsed = VisionOutput.parse("From: HMRC <help@gmail.com>\nPay now.\nVISUAL_RISK: Fake government logo and urgent locked-account popup")
        assertTrue("HMRC" in parsed.text)
        assertEquals("Fake government logo and urgent locked-account popup", parsed.visualCue)

        val none = VisionOutput.parse("See you at four.\nVISUAL_RISK: NONE")
        assertEquals("See you at four.", none.text)
        assertNull(none.visualCue)
    }

    @Test
    fun decodesRiskyQrCodeOfflineAndFlagsIt() {
        val phishing = "royalmail-redelivery.xyz/pay"
        val decoded = QrScanner.decode(qrBitmap(phishing))
        assertEquals(phishing, decoded)

        val qrVerdict = LinkInspector.inspect(decoded!!, Direction.INCOMING).verdict
        assertNotNull(qrVerdict)
        val merged = VisionOutput.mergeVerdict(Verdict.SAFE, decoded, qrVerdict, null)
        assertEquals(Action.BLOCK_AND_PAUSE, merged.action)
        assertTrue("qr code link" in merged.reasons)
    }

    @Test
    fun visualCueWarnsWhenNoTextWasFlagged() {
        val merged = VisionOutput.mergeVerdict(Verdict.SAFE, null, null, "Fake bank login popup demanding urgent payment")
        assertEquals(Action.WARN, merged.action)

        val calm = VisionOutput.mergeVerdict(Verdict.SAFE, null, null, "Two cups of tea on a sofa")
        assertEquals(Action.ALLOW, calm.action)
    }

    private fun screen(paint: (Canvas, Paint) -> Unit) =
        Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888).also { paint(Canvas(it).apply { drawColor(Color.WHITE) }, Paint()) }

    @Test
    fun emptySpaceIsCutOff() {
        val trimmed = ScreenshotTrim.trim(screen { canvas, paint ->
            canvas.drawRect(10f, 5f, 60f, 20f, paint)   // the clock, which does not count
            canvas.drawRect(40f, 100f, 300f, 200f, paint)
        })
        assertEquals(279 to 120, trimmed.width to trimmed.height)
        assertEquals(Color.BLACK, trimmed.getPixel(20, 20))
        assertEquals(Color.WHITE, trimmed.getPixel(2, 2))
    }

    @Test
    fun picturesWithoutEmptySpaceStayWhole() {
        val empty = screen { _, _ -> }
        assertSame(empty, ScreenshotTrim.trim(empty))
        val wide = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
        assertSame(wide, ScreenshotTrim.trim(wide))
    }

    @Test
    fun aFullScreenIsCutBetweenTwoMessages() {
        val halves = ScreenshotTrim.halves(screen { canvas, paint ->
            for (y in listOf(50f, 250f, 440f, 640f)) for (x in 20..380 step 20) canvas.drawRect(x.toFloat(), y, x + 10f, y + 100f, paint)
        })
        assertEquals(listOf(400, 400), halves.map { it.height })
        val square = Bitmap.createBitmap(400, 500, Bitmap.Config.ARGB_8888)
        assertSame(square, ScreenshotTrim.halves(square).single())
    }
}
