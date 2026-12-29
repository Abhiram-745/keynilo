package app.safetykeyboard

import app.safetykeyboard.model.PhoneModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which model a phone gets. The numbers are what phones say that they have, which is less than what is on the box. */
class PhoneModelTest {
    @Test
    fun aPhoneWithTwelveGigabytesGetsTheBestOne() {
        for (memory in listOf(11_100_000_000, 11_900_000_000, 15_800_000_000)) assertEquals(BuildConfig.BEST_MODEL_SHA256, PhoneModel.of(memory).sha256)
    }

    @Test
    fun aPhoneWithSixGigabytesGetsTheLargeOne() {
        for (memory in listOf(5_500_000_000, 7_600_000_000, 8_100_000_000)) assertEquals(BuildConfig.MODEL_SHA256, PhoneModel.of(memory).sha256)
    }

    @Test
    fun aPhoneWithFourGigabytesGetsTheSmallOne() {
        for (memory in listOf(3_400_000_000, 3_900_000_000, 4_100_000_000)) assertEquals(BuildConfig.SMALL_MODEL_SHA256, PhoneModel.of(memory).sha256)
    }

    @Test
    fun theyAreThreeFiles() {
        assertEquals(3, setOf(BuildConfig.BEST_MODEL_SHA256, BuildConfig.MODEL_SHA256, BuildConfig.SMALL_MODEL_SHA256).size)
        assertEquals(3, setOf(BuildConfig.BEST_MODEL_URL, BuildConfig.MODEL_URL, BuildConfig.SMALL_MODEL_URL).size)
        assertTrue(BuildConfig.SMALL_MODEL_BYTES < BuildConfig.MODEL_BYTES && BuildConfig.MODEL_BYTES < BuildConfig.BEST_MODEL_BYTES)
    }
}
