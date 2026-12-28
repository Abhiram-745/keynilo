package app.safetykeyboard.detect

import android.content.Context
import java.security.MessageDigest

/**
 * Websites that were reported as fake, in a list on the phone. So looking one up asks nobody, and tells nobody.
 * One comes with the app, and [FreshSites] fetches a newer one.
 *
 * tools/links/build_list.py makes the file: the first [BYTES] bytes of the SHA-256 of every name, sorted. A name that is not on the
 * list looks like one that is about once in three million times.
 */
object KnownSites {
    private const val BYTES = 5
    private const val FEWEST_BYTES = 100_000 * BYTES
    internal const val MOST_BYTES = 4_000_000 * BYTES

    /** A list with one of these on it is broken, and would do more harm than an old one. */
    private val neverBad = listOf("google.com", "youtube.com", "bbc.co.uk", "gov.uk", "nhs.uk", "paypal.com", "amazon.co.uk", "apple.com", "microsoft.com", "whatsapp.com", "facebook.com", "github.com", "childline.org.uk", "samaritans.org")

    @Volatile private var source: (() -> ByteArray)? = null
    private var held: ByteArray? = null

    /** Only says where the list is. It is read the first time that a link has to be looked up, and most messages have none. */
    fun comeFrom(context: Context) = use { FreshSites.newest(context) ?: context.assets.open("bad_sites.bin").use { it.readBytes() } }

    internal fun use(list: (() -> ByteArray)?) = synchronized(this) {
        source = list
        held = null
    }

    /** Whether [host], or the site that it is a part of, was reported. */
    fun holds(host: String): Boolean {
        val list = list() ?: return false
        val labels = host.lowercase().trim('.').removePrefix("www.").split('.')
        return (0..labels.size - 2).any { list.has(mark(labels.drop(it).joinToString("."))) }
    }

    /** Whether a list that was fetched is whole and can be trusted: a likely size, sorted, and without the names that everybody uses. */
    internal fun isGood(list: ByteArray): Boolean = list.size % BYTES == 0 && list.size in FEWEST_BYTES..MOST_BYTES &&
        (BYTES until list.size step BYTES).all { list.order(it, list, it - BYTES) > 0 } && neverBad.none { list.has(mark(it)) }

    /** What the list holds for a name. */
    internal fun mark(name: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(name.encodeToByteArray()).copyOf(BYTES)

    private fun list(): ByteArray? = held ?: synchronized(this) { held ?: source?.invoke()?.also { held = it } }

    private fun ByteArray.has(mark: ByteArray): Boolean {
        var low = 0
        var high = size / BYTES - 1
        while (low <= high) {
            val middle = (low + high) / 2
            val order = order(middle * BYTES, mark, 0)
            if (order == 0) return true
            if (order < 0) low = middle + 1 else high = middle - 1
        }
        return false
    }

    /** Which of two marks comes first: the one here at [at], or the one in [other] at [there]. */
    private fun ByteArray.order(at: Int, other: ByteArray, there: Int): Int {
        for (i in 0 until BYTES) {
            val order = this[at + i].toUByte().compareTo(other[there + i].toUByte())
            if (order != 0) return order
        }
        return 0
    }
}
