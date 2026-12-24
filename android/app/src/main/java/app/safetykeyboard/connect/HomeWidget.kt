package app.safetykeyboard.connect

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.graph
import app.safetykeyboard.ui.protection
import app.safetykeyboard.ui.screens.Protection
import app.safetykeyboard.ui.screens.SetupStatus

/**
 * The card from our Home, on the phone's home screen: whether protection is on, how much was checked, and a button for
 * copied text. Anybody can see a home screen, so it only holds a number, and never says that something was flagged.
 */
class HomeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { draw(context, manager, it) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = draw(context, manager, id)

    companion object {
        private fun name(context: Context) = ComponentName(context, HomeWidget::class.java)

        /** After a check, and when the person leaves the app. Costs next to nothing without a widget. */
        fun refresh(context: Context) {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return   // some tablets and TVs have none
            for (id in manager.getAppWidgetIds(name(context))) draw(context, manager, id)
        }

        /** Android asks the person where to put it. False on home screens that cannot do that. */
        fun offer(context: Context): Boolean {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
            return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(name(context), null, null)
        }

        private fun draw(context: Context, manager: AppWidgetManager, id: Int) {
            val state = protection(context.graph.settings.snapshot.value, SetupStatus.read(context))
            context.graph.stats.refresh()
            val checked = context.graph.stats.week.value.sumOf { it.checked }
            val wide = views(context, state, checked, small = false)
            val small = views(context, state, checked, small = true)
            manager.updateAppWidget(
                id,
                if (Build.VERSION.SDK_INT >= 31) RemoteViews(mapOf(SizeF(100f, 80f) to small, SizeF(WIDE.toFloat(), 80f) to wide))
                else if (manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDE) < WIDE) small else wide,
            )
        }

        internal fun views(context: Context, state: Protection, checked: Int, small: Boolean) =
            RemoteViews(context.packageName, if (small) R.layout.widget_small else R.layout.widget_wide).apply {
                setTextViewText(R.id.widget_title, state.lines.joinToString(" "))
                setTextViewText(R.id.widget_help, when {
                    state == Protection.Off || state == Protection.Unfinished -> state.help
                    checked == 1 -> "1 message checked this week"
                    checked > 0 -> "$checked checked this week"
                    else -> state.help
                })
                // Before Android 12 the picture would stick out of the round corners.
                if (!small) {
                    setViewVisibility(R.id.widget_art, if (Build.VERSION.SDK_INT >= 31) View.VISIBLE else View.GONE)
                    setInt(R.id.widget_art, "setImageAlpha", (70 + 185 * state.colour).toInt())   // pale when something is off, as on Home
                }
                setOnClickPendingIntent(android.R.id.background, open(context, 1, Intent(context, MainActivity::class.java)))
                setOnClickPendingIntent(R.id.widget_check, open(context, 2, Intent(context, CheckCopiedActivity::class.java)))
            }

        private fun open(context: Context, code: Int, page: Intent) =
            PendingIntent.getActivity(context, code, page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** From this many dp on there is room for the picture and the longer words. */
        private const val WIDE = 230
    }
}
