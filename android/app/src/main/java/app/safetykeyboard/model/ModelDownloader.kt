package app.safetykeyboard.model

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** The one file the app downloads. */
data class ModelSpec(val url: String, val sha256: String, val bytes: Long)

/** Why a download stopped. After [NETWORK] it starts again by itself. */
enum class Failure { NETWORK, SERVER, NO_SPACE, WRONG_FILE, DISK }

class DownloadException(val failure: Failure, cause: Throwable? = null) : IOException(failure.name, cause)

/**
 * Downloads one large file so that it survives lost signal, a closed app and a restarted phone.
 *
 *  1. Bytes go to "model.gguf.part". What is already there is kept, and the next request asks for the rest
 *     (HTTP Range).
 *  2. When all of it has arrived, the whole file is checked against the SHA-256 that was built into the app.
 *  3. Only then is it renamed to "model.gguf", in one step. The rest of the app can never see half a model,
 *     or a different one.
 *
 * This is the only file in the app that opens a network connection, and PrivacyTest keeps it that way. The
 * request carries no identifier, no cookie and nothing about the person or their messages.
 */
class ModelDownloader(
    private val spec: ModelSpec,
    private val target: File,
    private val freeSpace: () -> Long,
    private val requireHttps: Boolean = true,
    /** Asks Android to empty the caches of other apps, if that is what it takes. */
    private val makeRoom: (Long) -> Unit = {},
) {
    val part = File(target.path + ".part")

    /** Bytes that are safely on disk already. */
    val saved: Long get() = if (target.exists()) target.length() else part.length()

    /**
     * Runs until the model is in place. Blocking: call it on an I/O thread. Interrupt it with [keepGoing], which
     * is asked before every piece. Returns false if it was stopped, and throws [DownloadException] if it failed.
     */
    fun run(keepGoing: () -> Boolean, onProgress: (Long) -> Unit, onVerify: (Long) -> Unit): Boolean {
        if (target.exists()) return true
        target.parentFile?.mkdirs()
        if (part.length() > spec.bytes) part.delete()
        if (part.length() < spec.bytes) {
            val needed = spec.bytes - part.length() + SPARE_BYTES
            if (freeSpace() < needed) throw DownloadException(Failure.NO_SPACE)
            try {
                makeRoom(needed)
            } catch (e: IOException) {
                throw DownloadException(Failure.NO_SPACE, e)
            }
            if (!fetch(keepGoing, onProgress)) return false
        }
        return install(keepGoing, onVerify)
    }

    fun delete() {
        part.delete()
        target.delete()
    }

    private fun fetch(keepGoing: () -> Boolean, onProgress: (Long) -> Unit): Boolean {
        onProgress(part.length())
        val connection = try {
            open(part.length())
        } catch (e: DownloadException) {
            throw e
        } catch (e: IOException) {
            throw DownloadException(Failure.NETWORK, e)
        }
        try {
            // 206 continues where we stopped. 200 means that the server ignored the range and sends everything again.
            val from = if (connection.responseCode == HttpURLConnection.HTTP_PARTIAL) rangeStart(connection) else 0L
            if (from > part.length()) throw DownloadException(Failure.SERVER)
            if (!write(connection, from, keepGoing, onProgress)) return false
        } catch (e: DownloadException) {
            throw e
        } catch (e: IOException) {   // for example while the connection is closed
            throw DownloadException(Failure.NETWORK, e)
        } finally {
            connection.disconnect()
        }
        if (part.length() < spec.bytes) throw DownloadException(Failure.NETWORK)   // the connection closed early
        return true
    }

    private fun write(connection: HttpURLConnection, from: Long, keepGoing: () -> Boolean, onProgress: (Long) -> Unit): Boolean {
        val input = try {
            connection.inputStream
        } catch (e: IOException) {
            throw DownloadException(Failure.NETWORK, e)
        }
        input.use {
            onDisk { RandomAccessFile(part, "rw") }.use { out ->
                onDisk {
                    out.setLength(from)
                    out.seek(from)
                }
                var done = from
                var reported = 0L
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    if (!keepGoing()) return false
                    val n = try {
                        input.read(buffer)
                    } catch (e: IOException) {
                        throw DownloadException(Failure.NETWORK, e)
                    }
                    if (n < 0) break
                    if (done + n > spec.bytes) {   // longer than the real model, so it is not the model
                        out.setLength(0)
                        throw DownloadException(Failure.WRONG_FILE)
                    }
                    onDisk { out.write(buffer, 0, n) }
                    done += n
                    val now = System.nanoTime()
                    if (now - reported > REPORT_EVERY_NS) {
                        reported = now
                        onProgress(done)
                    }
                }
                onDisk { out.fd.sync() }
                onProgress(done)
            }
        }
        return true
    }

    /** Whatever the phone's own storage refuses is for the person to know, and not a reason to crash. */
    private fun <T> onDisk(work: () -> T): T = try {
        work()
    } catch (e: IOException) {
        throw DownloadException(if (freeSpace() < SPARE_BYTES / 4) Failure.NO_SPACE else Failure.DISK, e)
    }

    /** Follows redirects by hand, so that every hop is checked: file hosts pass large files on to a CDN. */
    private fun open(from: Long): HttpURLConnection {
        var url = URL(spec.url)
        repeat(MAX_HOPS) {
            if (requireHttps && url.protocol != "https") throw DownloadException(Failure.SERVER)
            val c = url.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.useCaches = false
            c.setRequestProperty("User-Agent", "SafetyKeyboard")   // not the default, which names the phone model
            c.setRequestProperty("Accept-Encoding", "identity")    // a compressed answer could not be resumed
            if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
            when (val code = c.responseCode) {
                HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_PARTIAL -> return c
                in 300..399 -> {
                    val next = c.getHeaderField("Location")
                    c.disconnect()
                    url = URL(url, next ?: throw DownloadException(Failure.SERVER))
                }
                416 -> {   // our part file does not fit what the server has: start again next time
                    c.disconnect()
                    part.delete()
                    throw DownloadException(Failure.SERVER)
                }
                else -> {
                    c.disconnect()
                    throw DownloadException(if (code >= 500) Failure.NETWORK else Failure.SERVER)
                }
            }
        }
        throw DownloadException(Failure.SERVER)
    }

    /** "bytes 1000-1999/2000" starts at 1000. */
    private fun rangeStart(c: HttpURLConnection): Long =
        c.getHeaderField("Content-Range")?.substringAfter("bytes ", "")?.substringBefore('-')?.trim()?.toLongOrNull()
            ?: throw DownloadException(Failure.SERVER)

    private fun install(keepGoing: () -> Boolean, onVerify: (Long) -> Unit): Boolean {
        onVerify(0)
        val actual = try {
            sha256(part, keepGoing, onVerify) ?: return false
        } catch (e: IOException) {
            throw DownloadException(Failure.DISK, e)
        }
        if (part.length() != spec.bytes || !actual.equals(spec.sha256, ignoreCase = true)) {
            part.delete()   // damaged, or not the file we expect: never keep it, never open it
            throw DownloadException(Failure.WRONG_FILE)
        }
        if (!part.renameTo(target)) throw DownloadException(Failure.DISK)
        return true
    }

    companion object {
        const val SPARE_BYTES = 200_000_000L   // leave the phone some room to breathe
        private const val MAX_HOPS = 6
        private const val TIMEOUT_MS = 30_000
        private const val REPORT_EVERY_NS = 150_000_000L

        /** Null if it was stopped halfway. */
        fun sha256(file: File, keepGoing: () -> Boolean = { true }, onProgress: (Long) -> Unit = {}): String? {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(1 shl 20)
            var done = 0L
            file.inputStream().use { input ->
                while (true) {
                    if (!keepGoing()) return null
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                    done += n
                    onProgress(done)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
