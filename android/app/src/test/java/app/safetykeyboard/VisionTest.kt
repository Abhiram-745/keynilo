package app.safetykeyboard

import android.graphics.Bitmap
import android.graphics.Color
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.LinkInspector
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.vision.QrScanner
import app.safetykeyboard.vision.VisionOutput
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
}
