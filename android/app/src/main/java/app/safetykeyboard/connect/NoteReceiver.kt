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
            if (alert.verdict.needsHelp) return listOf(button(context, "Get help", Doors.alert(context, alert.id)).build())   // the numbers are on that page
            val fine = button(context, "It’s fine", PendingIntent.getBroadcast(context, code, Intent(context, NoteReceiver::class.java).putExtra(MainActivity.EXTRA_ALERT, alert.id), FLAGS))
            if (Build.VERSION.SDK_INT >= 31) fine.setAuthenticationRequired(true)   // not for whoever picks up a locked phone
            return listOf(button(context, "Ask someone", Doors.alert(context, alert.id, ask = true)).build(), fine.build())
        }

        private fun button(context: Context, label: String, does: PendingIntent) = Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_shield_check), label, does)
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
