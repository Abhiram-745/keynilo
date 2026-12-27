package app.safetykeyboard.connect

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.safetykeyboard.MainActivity

/**
 * Every tap outside the app that leads into it: on a note, an island, a widget.
 *
 * Android takes two of these for one and the same when only their extras differ, and then the newer one changes where the older
 * one leads. So each has a [name] of its own, which Android does compare, and that of a note holds the alert that it is about.
 */
object Doors {
    fun page(context: Context, name: String, extras: Intent.() -> Unit = {}): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).setIdentifier(name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply(extras),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** The page about this one alert. [ask] also asks who should be told about it. */
    fun alert(context: Context, id: String, ask: Boolean = false): PendingIntent = page(context, if (ask) "ask about $id" else "alert $id") {
        putExtra(MainActivity.EXTRA_ALERT, id)
        if (ask) putExtra(MainActivity.EXTRA_ASK, true)
    }
}
