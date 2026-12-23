package app.safetykeyboard.family

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.safetykeyboard.graph
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/**
 * The free ntfy app keeps one connection open for the whole phone, and can hand alerts to us the moment they are posted
 * (UnifiedPush, https://unifiedpush.org). Without it we look by ourselves, every 15 minutes.
 */
object Push {
    private const val NTFY = "io.heckel.ntfy"

    fun installed(context: Context): Boolean = NTFY in UnifiedPush.getDistributors(context)

    /** The answer comes to [AlertPushService]. Asking again does no harm, and mends a connection that got lost. */
    fun connect(context: Context) {
        UnifiedPush.saveDistributor(context, NTFY)
        UnifiedPush.register(context, messageForDistributor = "Family alerts")
    }

    fun disconnect(context: Context) = UnifiedPush.unregister(context)

    /** The page of the ntfy app in the store of this phone, and on the web for phones without one. */
    val pages: List<Intent> get() = listOf("market://details?id=$NTFY", "https://f-droid.org/packages/$NTFY/").map { Intent(Intent.ACTION_VIEW, it.toUri()) }
}

/** Where the ntfy app hands things over. */
class AlertPushService : PushService() {
    private val feed get() = graph.guardianFeed

    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) = moved(endpoint.url)
    override fun onUnregistered(instance: String) = moved(null)
    override fun onRegistrationFailed(reason: FailedReason, instance: String) = moved(null)

    override fun onMessage(message: PushMessage, instance: String) = feed.pushed(message.content.decodeToString())

    /** The family server has to know the new address, or alerts would go to the old one. */
    private fun moved(address: String?) {
        feed.moved(address)
        FamilyWork.lookNow(this)
    }
}
