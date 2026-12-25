package app.safetykeyboard.connect

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.content.edit
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import java.time.LocalDate

/** One thing that is good to know, with a picture. There is another every day, and the arrow brings the next one at once. */
class TipWidget : SafetyWidget() {
    override fun views(context: Context, size: SizeF) = views(context, size, Tip.today(context))

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != NEXT) return super.onReceive(context, intent)
        Tip.skip(context)
        redraw(context)
    }

    companion object {
        internal const val NEXT = "app.safetykeyboard.NEXT_TIP"

        internal fun views(context: Context, size: SizeF, tip: Tip) = RemoteViews(context.packageName, R.layout.widget_tip).apply {
            val beside = size.wide && !size.tall
            val art = if (beside) (size.height * .66f).coerceAtMost(size.width * .27f) else (size.height * if (size.tall) .5f else .42f).coerceAtMost(size.width * .5f)
            setImageViewResource(R.id.widget_card, tip.card)
            setImageViewResource(R.id.widget_art, tip.art)
            setViewPadding(
                R.id.widget_art, context.px(if (beside) size.width - ARROW - art else PAD), context.px(if (beside) (size.height - art) / 2 else size.height - art - 14),
                context.px(if (beside) ARROW else size.width - PAD - art), context.px(if (beside) (size.height - art) / 2 else 14f),
            )
            setViewPadding(R.id.widget_words, context.px(PAD), context.px(16f), context.px(PAD), context.px(14f))
            val room = size.width - PAD - if (beside) ARROW + art + 10 else PAD
            val title = setHeadline(context, R.id.widget_title, tip.title, if (size.tall) 28f else if (beside) 21f else 18f, room, size.height * if (beside) .36f else .4f, lines = if (beside) 2 else 3)
            setHelp(context, tip.help, room, size.height - 30 - title - 3 - if (beside) 0f else art + 14)
            setOnClickPendingIntent(android.R.id.background, open(context, 5, Intent(context, MainActivity::class.java)))
            setOnClickPendingIntent(R.id.widget_next, PendingIntent.getBroadcast(context, 6, Intent(context, TipWidget::class.java).setAction(NEXT), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }

        private const val PAD = 18f
        /** What the arrow in the corner takes, with some air. */
        private const val ARROW = 56f
    }
}

internal enum class Tip(val title: String, val help: String, @param:DrawableRes val art: Int, @param:DrawableRes val card: Int) {
    Code("Codes are only for you", "Your bank will never ask for one.", R.drawable.spot_key, R.drawable.widget_card_sky),
    Parcel("A fee for a parcel?", "Look it up on the courier’s own website.", R.drawable.spot_parcel, R.drawable.widget_card_green),
    Rush("A rush is a warning", "Anyone real can wait ten minutes.", R.drawable.spot_clock, R.drawable.widget_card_yellow),
    NewNumber("“Hi Mum, new number”", "Ring the old number before you send money.", R.drawable.spot_call, R.drawable.widget_card_peach),
    SafeAccount("No bank has a “safe account”", "If someone asks you to move money, hang up.", R.drawable.spot_bank, R.drawable.widget_card_yellow),
    Secret("“Don’t tell anyone”", "That’s the best reason to tell someone.", R.drawable.spot_chats, R.drawable.widget_card_peach),
    Reply("You don’t have to reply", "You can block someone and say nothing.", R.drawable.spot_pause, R.drawable.widget_card_sky),
    Remote("Your phone is yours", "Never let a caller control it.", R.drawable.spot_device, R.drawable.widget_card_green),
    Ask("Not sure? Ask someone", "Two people spot more than one.", R.drawable.spot_support, R.drawable.widget_card_yellow);

    companion object {
        private const val SKIPPED = "skipped"
        private fun prefs(context: Context) = context.getSharedPreferences("tips", Context.MODE_PRIVATE)

        fun today(context: Context, day: LocalDate = LocalDate.now()) = entries[Math.floorMod(day.toEpochDay() + prefs(context).getInt(SKIPPED, 0), entries.size)]
        fun skip(context: Context) = prefs(context).edit { putInt(SKIPPED, (prefs(context).getInt(SKIPPED, 0) + 1) % entries.size) }
    }
}
