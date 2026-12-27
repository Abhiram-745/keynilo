package app.safetykeyboard.detect

import android.content.Context
import java.security.MessageDigest

/**
 * Websites that were reported as fake, in a list that comes with the app. So looking one up asks nobody, and tells nobody.
 *
 * tools/links/build_list.py makes the file: the first [BYTES] bytes of the SHA-256 of every name, sorted. A name that is not on the
 * list looks like one that is about once in three million times.
 */
object KnownSites {
    private const val BYTES = 5

    @Volatile private var source: (() -> ByteArray)? = null
    private var held: ByteArray? = null

    /** Only says where the list is. It is read the first time that a link has to be looked up, and most messages have none. */
    fun comeFrom(context: Context) = use { context.assets.open("bad_sites.bin").use { it.readBytes() } }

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

    /** What the list holds for a name. */
    internal fun mark(name: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(name.encodeToByteArray()).copyOf(BYTES)

    private fun list(): ByteArray? = held ?: synchronized(this) { held ?: source?.invoke()?.also { held = it } }

    private fun ByteArray.has(mark: ByteArray): Boolean {
        var low = 0
        var high = size / BYTES - 1
        while (low <= high) {
            val middle = (low + high) / 2
            val order = (0 until BYTES).firstNotNullOfOrNull { i -> (this[middle * BYTES + i].toUByte().compareTo(mark[i].toUByte())).takeIf { it != 0 } } ?: return true
            if (order < 0) low = middle + 1 else high = middle - 1
        }
        return false
    }
}
