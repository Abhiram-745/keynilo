package app.safetykeyboard.family

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One short request to the family server or to ntfy. Next to the model download, this is the only place in the app that opens
 * a connection. PrivacyTest looks after that, and after who may use it.
 */
internal object Web {
    class Answer(val code: Int, val body: String) {
        val fine: Boolean get() = code in 200..299
    }

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): Answer = send(url, headers, null)

    suspend fun post(url: String, headers: Map<String, String>, body: String): Answer = send(url, headers + ("Content-Type" to "application/json"), body)

    private suspend fun send(url: String, headers: Map<String, String>, body: String?): Answer = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = CONNECT_MS
            c.readTimeout = READ_MS
            c.useCaches = false
            c.setRequestProperty("User-Agent", "SafetyKeyboard")   // not the default, which names the phone model
            for ((name, value) in headers) c.setRequestProperty(name, value)
            if (body != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.outputStream.use { it.write(body.encodeToByteArray()) }
            }
            val code = c.responseCode
            Answer(code, (if (code < 400) c.inputStream else c.errorStream)?.use { String(it.readUpTo(MAX_BYTES)) }.orEmpty())
        } catch (e: IOException) {
            throw FamilyException(Trouble.OFFLINE, e)
        } finally {
            c.disconnect()
        }
    }

    /** Nothing that we ask for is long. */
    private fun java.io.InputStream.readUpTo(most: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() < most) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private const val CONNECT_MS = 10_000
    private const val READ_MS = 20_000
    private const val MAX_BYTES = 500_000
}
