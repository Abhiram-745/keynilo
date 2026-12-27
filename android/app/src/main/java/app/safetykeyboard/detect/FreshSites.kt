package app.safetykeyboard.detect

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.graph
import app.safetykeyboard.keep.Keep
import app.safetykeyboard.web.LinkGuard
import app.safetykeyboard.web.PageGuard
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Fetches today's list of reported websites. Fake ones come and go within days, so the list in the app is soon out of date.
 *
 * Everybody gets the same whole file, and the request says nothing about the person or any link. .github/workflows/scam-list.yml makes it
 * every day. None of it runs unless links, web pages or messages are being checked.
 */
object FreshSites {
    private const val JOB = 5   // 1 and 2 are the downloads, 3 and 4 are in keep/
    private const val DAY_MS = 24 * 60 * 60_000L
    private const val TIMEOUT_MS = 30_000

    internal fun file(context: Context) = File(context.filesDir, "fresh_sites.bin")

    /** The one that was fetched, unless the app was updated after that and brought a list of its own. */
    internal fun newest(context: Context): ByteArray? = file(context)
        .takeIf { it.lastModified() > context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }?.readBytes()

    /** Call this whenever a check was switched on or off. */
    fun follow(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (BuildConfig.SITES_URL.isEmpty() || !wanted(context)) return jobs.cancel(JOB)
        if (jobs.getPendingJob(JOB) != null) return
        jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(context, SitesJob::class.java)).setPeriodic(DAY_MS).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build(),
        )
    }

    /** Something is being checked: the person switched it on here, and allowed it in Android's settings. */
    private fun wanted(context: Context): Boolean {
        val settings = context.graph.settings
        return Keep.wanted(context) || settings.checkLinks && LinkGuard.chosen(context) || settings.checkPages && PageGuard.allowed(context)
    }

    /** Every day on Wi-Fi. Where data may cost money, once a week. */
    internal fun due(context: Context): Boolean {
        val age = System.currentTimeMillis() - file(context).lastModified()
        return !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered || age !in 0..7 * DAY_MS
    }

    /** False if the old list has to do for now. */
    internal fun fetch(context: Context, url: String = BuildConfig.SITES_URL): Boolean {
        val list = try {
            get(url)
        } catch (_: IOException) {
            null
        }
        if (list == null || !KnownSites.isGood(list)) return false
        return try {
            val part = File(file(context).path + ".part")
            part.writeBytes(list)
            part.renameTo(file(context)).also { if (it) KnownSites.comeFrom(context) }
        } catch (_: IOException) {   // no space
            false
        }
    }

    /** GitHub sends us on to where it keeps its files. Android never follows from https to http. */
    private fun get(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.useCaches = false
            c.setRequestProperty("User-Agent", "SafetyKeyboard")   // not the default, which names the phone model
            if (c.responseCode != HttpURLConnection.HTTP_OK || c.contentLengthLong > KnownSites.MOST_BYTES) return null
            val out = java.io.ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > KnownSites.MOST_BYTES) return null
                }
            }
            return out.toByteArray()
        } finally {
            c.disconnect()
        }
    }
}

class SitesJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (!FreshSites.due(this)) return false
        thread { jobFinished(params, !FreshSites.fetch(applicationContext)) }   // Android tries again later, and waits longer each time
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
