package app.safetykeyboard.island

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import app.safetykeyboard.MainActivity
import app.safetykeyboard.listen.Warnings
import org.json.JSONArray
import org.json.JSONObject

/**
 * The island that some phones already have. Xiaomi's (HyperOS 3 and later) takes a notification with a description of what to show,
 * and draws it itself: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2131
 *
 * Android's own Live Updates are not for this. They are for something the person has started, and not for alerts or messages.
 */
class PhoneIsland(private val context: Context) {
    enum class State {
        /** This phone has none that an app can use. */
        None,

        /** It has one, and the phone does not let Keynilo in it yet. */
        Closed,
        Open,
    }

    private val manager = context.getSystemService(NotificationManager::class.java)

    /** As [look] last found it. */
    @Volatile
    var state = if (exists()) State.Closed else State.None
        private set

    /** Asks the phone, which can take a moment. Not for the main thread. */
    fun look(): State {
        if (state != State.None) state = if (Warnings.allowed(context) && letsUsIn()) State.Open else State.Closed
        return state
    }

    @SuppressLint("PrivateApi")   // the way that Xiaomi's guide gives
    private fun exists(): Boolean = try {
        Class.forName("android.os.SystemProperties").getMethod("getBoolean", String::class.java, Boolean::class.javaPrimitiveType)
            .invoke(null, "persist.sys.feature.island", false) == true
    } catch (_: ReflectiveOperationException) {
        false
    }

    private fun letsUsIn(): Boolean = try {
        context.contentResolver.call("content://miui.statusbar.notification.public".toUri(), "canShowFocus", null, Bundle().apply { putString("package", context.packageName) })
            ?.getBoolean("canShowFocus") == true
    } catch (_: RuntimeException) {   // nobody there, or not for us
        false
    }

    fun show(note: Note) {
        // Its own sound stays off, because the message has just made one.
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "This phone’s island", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Heads-ups in the island that your phone already has"
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        hideOnLockScreen()   // first, or a screen that goes off right now is missed
        manager.notify(TAG, ID, notification(note))
    }

    internal fun notification(note: Note): Notification {
        val why = PendingIntent.getActivity(
            context, ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { note.alert?.let { putExtra(MainActivity.EXTRA_ALERT, it.id) } },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val face = Warnings.face(context)
        return Warnings.base(context, CHANNEL)
            .setContentTitle(note.title)
            .setContentText("${note.app}: ${note.about}")
            .setContentIntent(why)
            .setAutoCancel(true)
            .setTimeoutAfter(IslandScript.WAIT)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(Warnings.base(context, CHANNEL).setContentTitle(DISCREET).build())
            .addExtras(Bundle().apply {
                note.alert?.let { putString(MainActivity.EXTRA_ALERT, it.id) }
                putString("miui.focus.param", describe(note).toString())
                putBundle("miui.focus.pics", Bundle().apply { putParcelable(FACE, face) })
                putBundle("miui.focus.actions", Bundle().apply { putParcelable(WHY, Notification.Action.Builder(face, "See why", why).build()) })
            })
            .build()
    }

    /** Small, it is the guardian with a few words. Open, it says what the message seems to want, and never quotes it. */
    internal fun describe(note: Note): JSONObject {
        val picture = JSONObject().put("type", 1).put("pic", FACE)
        return JSONObject().put("param_v2", JSONObject()
            .put("protocol", 1)
            .put("business", "warning")
            .put("updatable", true)
            .put("reopen", "reopen")   // a second warning opens it again
            .put("islandFirstFloat", true)
            .put("enableFloat", true)
            .put("filterWhenNoPermission", false)
            .put("ticker", note.title)
            .put("aodTitle", DISCREET)
            .put("param_island", JSONObject()
                .put("islandProperty", 1)
                .put("islandTimeout", IslandScript.WAIT / 1_000)
                .put("highlightColor", if (note.calm) "#9FE870" else "#FFE15A")
                .put("bigIslandArea", JSONObject()
                    .put("imageTextInfoLeft", JSONObject().put("type", 1).put("picInfo", picture))
                    .put("textInfo", JSONObject().put("title", note.title)))
                .put("smallIslandArea", JSONObject().put("picInfo", picture)))
            .put("chatInfo", JSONObject().put("type", 1).put("picProfile", FACE).put("title", note.title).put("content", "${note.app}: ${note.about}"))
            .put("textButton", JSONArray().put(JSONObject().put("type", 1).put("action", WHY).put("actionIntent", WHY).put("actionIntentType", 1).put("actionTitle", "See why"))))
    }

    /** Only the note about [alert], or any when that is null. */
    fun hide(alert: String? = null) {
        if (state == State.None) return
        if (alert == null || manager.activeNotifications.any { it.tag == TAG && it.notification.extras.getString(MainActivity.EXTRA_ALERT) == alert }) manager.cancel(TAG, ID)
    }

    private var watching = false

    /** The phone may put its island on the lock screen as well, where anybody can read it. The quiet note in the list stays. */
    @Synchronized
    private fun hideOnLockScreen() {
        if (watching) return
        watching = true
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = hide()
        }, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    internal companion object {
        const val CHANNEL = "phone_island"
        const val TAG = "island"
        const val ID = 1
        const val FACE = "miui.focus.pic_face"
        const val WHY = "miui.focus.action_why"
        const val DISCREET = "Keynilo has a note for you"
    }
}
