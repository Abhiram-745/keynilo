package app.safetykeyboard.connect

import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.graph
import app.safetykeyboard.ui.protection
import app.safetykeyboard.ui.screens.Protection
import app.safetykeyboard.ui.screens.SetupStatus

/**
 * Whether protection is on: someone at ease with their phone, on a hill by day or by night. When protection is off, the hill is pale and empty.
 * Placed widgets know this class by its name, so it has to keep it.
 */
class HomeWidget : SafetyWidget() {
    override fun views(context: Context, size: SizeF): RemoteViews {
        context.graph.stats.refresh()
        return views(context, size, protection(context.graph.settings.snapshot.value, SetupStatus.read(context)), context.graph.stats.week.value.sumOf { it.checked })
    }

    companion object {
        internal fun views(context: Context, size: SizeF, state: Protection, checked: Int) = RemoteViews(context.packageName, R.layout.widget_protection).apply {
            val beside = size.wide && !size.tall
            setScenery(context, size, faint = state == Protection.Off)
            val person = if (size.tall) (size.height * .66f).coerceAtMost(size.width * .7f) else if (beside) (size.height - 16).coerceAtMost(size.width * .4f) else (size.height * .56f).coerceAtMost(size.width * .7f)
            setViewVisibility(R.id.widget_art, if (state == Protection.Off) View.GONE else View.VISIBLE)
            setStanding(context, R.id.widget_art, size, person, end = if (beside) 14f else 8f, bottom = 0f)

            val room = size.width - if (beside) person + 14 + PAD + 8 else 2 * PAD
            setInt(R.id.widget_words, "setGravity", if (beside) Gravity.CENTER_VERTICAL else Gravity.TOP)
            val title = setHeadline(
                context, R.id.widget_title, state.lines.joinToString(if (size.wide) " " else "\n"),
                if (size.tall) 32f else if (beside) 24f else 20f, room, size.height * .4f, lines = if (size.wide) 1 else 2,
            )
            val help = when {
                state == Protection.Off || state == Protection.Unfinished -> state.help
                checked == 1 -> "1 message checked this week"
                checked > 0 -> "$checked checked this week"
                else -> state.help
            }
            val under = if (size.wide) BUTTON else person
            setHelp(context, help, room, size.height - 2 * 16 - 3 - title - under)
            // On a small one the picture needs the room, and Quick buttons has the same button.
            setViewVisibility(R.id.widget_check, if (size.wide) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(android.R.id.background, open(context, 1, Intent(context, MainActivity::class.java)))
            setOnClickPendingIntent(R.id.widget_check, open(context, 2, Intent(context, CheckCopiedActivity::class.java)))
        }

        private const val PAD = 20f
        /** The button with the space above it. */
        private const val BUTTON = 58f
    }
}
