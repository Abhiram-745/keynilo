package app.safetykeyboard.family

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.graph
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Something that can ring at this phone, so that an alert does not have to wait for our next look. */
interface Bell {
    /** The number to ring at. Null when there is none, for example on a phone without Google Play. */
    suspend fun number(): String?

    /** This phone does not belong to a guardian any more. */
    fun forget()
}

/**
 * Google's push service, for guardians only. It carries "look now" and nothing else, and the phone then asks our own server.
 * It does not start with the app: for everybody who is no guardian, none of this ever runs, and Google hears nothing.
 */
class GooglePush(context: Context) : Bell {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("google_push", Context.MODE_PRIVATE)

    /** A phone or a network without Google does not say so, it just never answers. Waiting for that once an hour is enough. */
    @Volatile private var quietUntil = 0L

    override suspend fun number(): String? {
        if (SystemClock.elapsedRealtime() < quietUntil || !start(app)) return null
        prefs.edit { putBoolean(USED, true) }
        return withTimeoutOrNull(WAIT_MS) {
            suspendCancellableCoroutine { waiting ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { waiting.resume(if (it.isSuccessful) it.result else null) }
            }
        }.also { if (it == null) quietUntil = SystemClock.elapsedRealtime() + QUIET_MS }
    }

    override fun forget() {
        if (!prefs.getBoolean(USED, false) || !start(app)) return
        FirebaseMessaging.getInstance().deleteToken().addOnSuccessListener { prefs.edit { remove(USED) } }
    }

    companion object {
        private const val USED = "used"
        private const val WAIT_MS = 4_000L
        private const val QUIET_MS = 3_600_000L

        /** False in a build without a Firebase project. */
        @Synchronized
        fun start(context: Context): Boolean {
            if (BuildConfig.FIREBASE_APP.isBlank()) return false
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context.applicationContext,
                    FirebaseOptions.Builder().setProjectId(BuildConfig.FIREBASE_PROJECT).setApplicationId(BuildConfig.FIREBASE_APP)
                        .setApiKey(BuildConfig.FIREBASE_KEY).setGcmSenderId(BuildConfig.FIREBASE_SENDER).build(),
                )
            }
            return true
        }
    }
}

/** Google rings. What for is on our own server. */
class GooglePushService : FirebaseMessagingService() {
    override fun onCreate() {
        GooglePush.start(this)
        super.onCreate()
    }

    override fun onMessageReceived(message: RemoteMessage) = look()

    /** Google changes the number now and then. The look tells our server. */
    override fun onNewToken(token: String) = look()

    private fun look() {
        if (graph.guardianFeed.open) FamilyWork.lookNow(this)
    }
}
