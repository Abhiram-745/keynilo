package app.safetykeyboard.model

import android.content.Context
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.detect.Room

/**
 * Which of the three models this phone gets. A bigger one judges better, so each phone gets the biggest that it can hold. The small
 * one misses more, but a phone that is short of memory would never get to load a bigger one, and would be left with the rules.
 *
 * It goes by the memory that the phone was made with, which never changes, so nobody is asked to download twice.
 */
object PhoneModel {
    private val best = ModelSpec(BuildConfig.BEST_MODEL_URL, BuildConfig.BEST_MODEL_SHA256, BuildConfig.BEST_MODEL_BYTES)
    private val large = ModelSpec(BuildConfig.MODEL_URL, BuildConfig.MODEL_SHA256, BuildConfig.MODEL_BYTES)
    private val small = ModelSpec(BuildConfig.SMALL_MODEL_URL, BuildConfig.SMALL_MODEL_SHA256, BuildConfig.SMALL_MODEL_BYTES)

    /** Sold with 12 GB. The best model needs 2.1 GB to spare, which a phone with 8 GB often has not got while other apps are open. */
    private const val BEST_FROM = 10_000_000_000L

    /** A phone sold with 6 GB says a bit under that. One with 4 GB has about 1 GB to spare, and the large model needs 1.14 GB. */
    private const val LARGE_FROM = 5_000_000_000L

    fun of(context: Context): ModelSpec = of(Room.total(context))

    internal fun of(memory: Long): ModelSpec = when {
        memory >= BEST_FROM -> best
        memory >= LARGE_FROM -> large
        else -> small
    }
}
