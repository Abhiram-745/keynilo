package org.example.safetykeyboard

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/**
 * Optional link check with Google Safe Browsing v5, used only after the user taps "Check the link".
 *
 * It uses the hashes.search method: Google receives the first 4 bytes of a hash, never the link or the
 * message. Google still sees the phone's IP address. Free for non-commercial use; a commercial app
 * needs the Web Risk API instead.
 *
 * An API key inside an app can be extracted. In Google Cloud, restrict it to this app and to this API.
 */
object UrlChecker {
    const val AVAILABLE = true

    /** true = on Google's list, false = not on it, null = could not check. */
    suspend fun isDangerous(link: String): Boolean? = withContext(Dispatchers.IO) {
        if (BuildConfig.SAFE_BROWSING_KEY.isEmpty()) return@withContext null
        try {
            val hashes = expressions(link).map { sha256(it) }
            val prefixes = hashes.map { Base64.getEncoder().encodeToString(it.copyOf(4)) }.distinct()
            val query = prefixes.joinToString("") { "&hashPrefixes=" + URLEncoder.encode(it, "UTF-8") }
            val url = URL("https://safebrowsing.googleapis.com/v5/hashes:search?alt=json&key=${BuildConfig.SAFE_BROWSING_KEY}$query")
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            try {
                if (connection.responseCode != 200) return@withContext null
                listed(connection.inputStream.bufferedReader().use { it.readText() }, hashes)
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }

    /** Many links share a 4-byte prefix, so compare the full hashes Google sends back. */
    internal fun listed(json: String, ours: List<ByteArray>): Boolean {
        val found = JSONObject(json).optJSONArray("fullHashes") ?: return false
        return (0 until found.length()).any { i ->
            val theirs = Base64.getDecoder().decode(found.getJSONObject(i).getString("fullHash"))
            ours.any { it.contentEquals(theirs) }
        }
    }

    /**
     * The host and path combinations Google asks clients to look up, for example a.b.com/1/ and b.com/.
     * Simplified: it does not decode %-escapes, numeric IP tricks or international domain names, and it
     * takes the last two labels as the shortest domain instead of using the Public Suffix List.
     */
    internal fun expressions(link: String): List<String> {
        val rest = link.trim().replace(Regex("[\\t\\r\\n]"), "").substringBefore('#').substringAfter("://")
        val hostPart = rest.substringBefore('/').substringBefore('?')
        val host = hostPart.substringAfterLast('@').substringBefore(':').lowercase().trim('.').replace(Regex("\\.+"), ".")
        val afterHost = rest.removePrefix(hostPart)
        val query = if ('?' in afterHost) "?" + afterHost.substringAfter('?') else ""
        val path = ("/" + afterHost.substringBefore('?')).replace(Regex("/+"), "/")

        val labels = host.split(".")
        val isIp = labels.size == 4 && labels.all { p -> p.toIntOrNull() in 0..255 }
        val hosts = if (isIp) listOf(host) else listOf(host) + (minOf(5, labels.size - 1) downTo 2).map { labels.takeLast(it).joinToString(".") }

        val folders = path.split("/").drop(1).dropLast(1)
        val prefixes = (0..minOf(3, folders.size)).map { n -> "/" + folders.take(n).joinToString("") { "$it/" } }
        val paths = (if (query.isEmpty()) emptyList() else listOf(path + query)) + path + prefixes
        return hosts.distinct().flatMap { h -> paths.distinct().map { p -> h + p } }
    }

    internal fun sha256(s: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
}
