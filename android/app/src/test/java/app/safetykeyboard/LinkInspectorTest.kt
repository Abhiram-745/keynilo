package app.safetykeyboard

import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.LinkInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Offline phishing-link and email-spoofing checks: catches real tricks without crying wolf on official links. */
@RunWith(RobolectricTestRunner::class)
class LinkInspectorTest {
    @Test
    fun flagsLookalikeAndPhishingDomains() {
        val bad = listOf(
            "Your parcel failed. Pay fee at royalmail-redelivery.xyz/pay",
            "HMRC rebate ready: hmrc-tax-refund.top/claim",
            "Account locked, sign in at paypa1.com/login",
            "Check your balance on barclays.verify-now.site",
            "Update billing at ee-billing.online/update",
            "Login required at xn--pypal-4ve.com",
            "Confirm here: http" + "://185.220.101.4/verify",
        )
        for (msg in bad) {
            val res = LinkInspector.inspect(msg, Direction.INCOMING)
            assertNotNull("expected flag for: $msg", res.verdict)
            assertTrue("expected highlight for: $msg", res.highlights.isNotEmpty())
        }
    }

    @Test
    fun flagsSpoofedEmailSenderHeaders() {
        val res = LinkInspector.inspect("Please confirm your account details.", Direction.INCOMING, "HMRC <refunds84@gmail.com>")
        assertEquals(Action.BLOCK_AND_PAUSE, res.verdict?.action)
        assertTrue("spoofed sender" in res.verdict!!.reasons)

        val bodyHeader = LinkInspector.inspect("From: PayPal Support <alerts@random-mail.xyz>\nYour account is limited", Direction.INCOMING)
        assertEquals(Action.BLOCK_AND_PAUSE, bodyHeader.verdict?.action)
        assertTrue(bodyHeader.highlights.isNotEmpty())

        val realSender = LinkInspector.inspect("Your tax summary is ready.", Direction.INCOMING, "HMRC <noreply@hmrc.gov.uk>")
        assertNull(realSender.verdict)
    }

    @Test
    fun flagsShortenersOnlyWithPressure() {
        val risky = LinkInspector.inspect("Urgent parcel fee unpaid, verify now: bit.ly/3xyz99", Direction.INCOMING)
        assertEquals(Action.WARN, risky.verdict?.action)
        assertTrue("shortened link with pressure" in risky.verdict!!.reasons)

        val friendly = LinkInspector.inspect("Here are the picnic photos bit.ly/3xyz99", Direction.INCOMING)
        assertNull(friendly.verdict)
    }

    @Test
    fun ignoresOfficialDomainsAndOrdinaryText() {
        val ok = listOf(
            "Track your parcel at royalmail.com/track-your-item",
            "Check your tax code on www.gov.uk/check-income-tax",
            "Log into paypal.com to see your receipt",
            "Order update from amazon.co.uk/gp/css",
            "Meet me at the coffee shop near Amazon locker at 4",
            "See you at Barclays on High Street tomorrow",
        )
        for (msg in ok) {
            assertNull("unexpected flag for: $msg", LinkInspector.inspect(msg, Direction.INCOMING).verdict)
        }
    }

    @Test
    fun aSubjectInFrontOfTheSenderIsNotTheSender() {
        assertNull(LinkInspector.inspect("Grandma's apple pie. Anna Baker <anna@family.example> to me.", Direction.INCOMING).verdict)
        assertNotNull(LinkInspector.inspect("Your refund. HMRC Refunds <hmrc.refunds@gmail.com> to me.", Direction.INCOMING).verdict)
    }
}
