package app.safetykeyboard.connect

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.graph
import app.safetykeyboard.listen.Warnings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** "It's fine" on a heads-up. The alert stays in the list, where the person can take that back. */
class NoteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(MainActivity.EXTRA_ALERT) ?: return
        RiskStore.settle(id)
        val graph = context.graph
        val waiting = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                graph.alerts.loaded().firstOrNull { it.id == id }?.let { Warnings.dismiss(context, it) }
                graph.alerts.mark(id, AlertState.FINE).join()
            } finally {
                waiting?.finish()
            }
        }
    }

    companion object {
        /** The buttons under a heads-up. When somebody may be in danger there is one, for help, and no way to wave it off. */
        fun buttons(context: Context, alert: Alert): List<Notification.Action> {
            val code = alert.app.hashCode()   // like the note itself, one set for each app
            fun page(label: String, change: Intent.() -> Unit) = button(context, label, PendingIntent.getActivity(
                context, code + label.hashCode(), Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply(change), FLAGS,
            )).build()
            if (alert.verdict.isCrisis || Policy.ENCOURAGES_SELF_HARM in alert.verdict.reasons || Policy.BLACKMAIL in alert.verdict.reasons) {
                return listOf(page("Get help") { putExtra(MainActivity.EXTRA_TAB, "Help") })
            }
            val fine = button(context, "It’s fine", PendingIntent.getBroadcast(context, code, Intent(context, NoteReceiver::class.java).putExtra(MainActivity.EXTRA_ALERT, alert.id), FLAGS))
            if (Build.VERSION.SDK_INT >= 31) fine.setAuthenticationRequired(true)   // not for whoever picks up a locked phone
            return listOf(page("Ask someone") { putExtra(MainActivity.EXTRA_ASK, true) }, fine.build())
        }

        private fun button(context: Context, label: String, does: PendingIntent) = Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_shield_check), label, does)
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
