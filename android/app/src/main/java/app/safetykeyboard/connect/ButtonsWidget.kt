package app.safetykeyboard.connect

import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.ui.components.Tab

/** Three large buttons: check what was copied, ask someone, and get help. A small one has only the first. */
class ButtonsWidget : SafetyWidget() {
    override fun views(context: Context, size: SizeF) = Companion.views(context, size)

    companion object {
        internal fun views(context: Context, size: SizeF) = RemoteViews(context.packageName, R.layout.widget_buttons).apply {
            val first = if (size.wide) (size.width - GAP) * .54f else size.width
            setViewVisibility(R.id.widget_more, if (size.wide) View.VISIBLE else View.GONE)
            val person = (size.height * .66f).coerceAtMost(first * .74f)
            setStanding(context, R.id.widget_art, size, person, end = 8f, bottom = 0f)
            setHeadline(context, R.id.widget_title, "Check copied text", if (size.tall) 26f else 19f, first - 32, size.height * .36f)
            val side = size.width - GAP - first - 28 - 52
            setHeadline(context, R.id.widget_ask_title, "Ask someone", 17f, side, (size.height - GAP) / 2 - 12)
            setHeadline(context, R.id.widget_help_title, "Get help", 17f, side, (size.height - GAP) / 2 - 12)
            setOnClickPendingIntent(R.id.widget_check, open(context, 2, Intent(context, CheckCopiedActivity::class.java)))
            setOnClickPendingIntent(R.id.widget_ask, open(context, 3, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ASK, true)))
            setOnClickPendingIntent(R.id.widget_get_help, open(context, 4, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, Tab.Help.name)))
        }

        /** As in widget_buttons.xml. */
        private const val GAP = 8f
    }
}
