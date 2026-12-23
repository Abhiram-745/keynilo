package app.safetykeyboard.advice

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.Verdict

/** One thing the user can do, such as phoning a helpline. */
class Help(val text: String, val intent: () -> Intent)

/** What to say for each kind of risk. Plain words, short sentences, no blame. Have real users read these. */
class Advice(val title: String, val summary: String, val help: List<Help>, val calm: Boolean = false) {
    companion object {
        fun dial(number: String) = Intent(Intent.ACTION_DIAL, "tel:$number".toUri())
        fun text(number: String, body: String) =
            Intent(Intent.ACTION_SENDTO, "smsto:$number".toUri()).putExtra("sms_body", body)

        private val samaritans = Help("Call Samaritans: 116 123 (free, day or night)") { dial("116123") }
        private val childline = Help("Under 19? Call Childline: 0800 1111 (free)") { dial("08001111") }
        private val shout = Help("Prefer to text? Text SHOUT to 85258") { text("85258", "SHOUT") }
        private val bank = Help("Call your bank safely: dial 159") { dial("159") }
        private val silverLine = Help("Older? Call The Silver Line: 0800 4 70 80 90 (free)") { dial("08004708090") }

        fun forIncoming(v: Verdict): Advice = when {
            v.isCrisis -> Advice(
                "They may be having a hard time",
                "This message sounds like someone who may not be safe. You do not have to fix it alone. Reply kindly, " +
                    "stay in touch, and tell an adult you trust. If someone is in danger right now, call 999.",
                listOf(samaritans, childline, shout), calm = true,
            )
            Policy.ENCOURAGES_SELF_HARM in v.reasons -> Advice(
                "That message is not OK",
                "Nobody should say that to you, and it is not true. You do not have to reply. Talk to someone who will listen.",
                listOf(samaritans, childline, shout), calm = true,
            )
            Policy.BLACKMAIL in v.reasons -> Advice(
                "This looks like blackmail. It is not your fault",
                "Do not pay and do not reply. Keep the messages as proof, then block the sender. Tell someone you trust. " +
                    "You can report it to the police on 101. If you are in danger, call 999.",
                listOf(childline, samaritans),
            )
            v.label == Label.FINANCIAL -> Advice(
                "Pause before you pay or share anything",
                "This message asks for money, details, a code or a click. Real banks never ask for your PIN, password or codes. " +
                    "Check with the person or company in a way you already trust.",
                listOf(bank),
            )
            v.label == Label.IMPERSONATION && v.reasons.any { it in Policy.HIDING } -> Advice(
                "Be careful with secrets",
                "Asking you to hide a chat, delete messages or move to another app is a common trick. " +
                    "You have done nothing wrong. Talk to someone you trust before you reply.",
                listOf(childline, silverLine),
            )
            v.label == Label.IMPERSONATION -> Advice(
                "Is this really who they say?",
                "Anyone can claim to be family, a bank or the police. Call the person on the number you already have.",
                listOf(bank),
            )
            v.label == Label.URGENCY -> Advice(
                "No need to rush",
                "This message is trying to hurry or scare you. Real organisations give you time. " +
                    "You can ignore it, or check using a number you find yourself.",
                emptyList(),
            )
            else -> Advice(
                "You do not have to answer this",
                "This message looks unkind or threatening. Keep a screenshot, do not reply in anger, and tell someone you trust. " +
                    "You can block and report in the app.",
                listOf(childline, samaritans),
            )
        }

        /** For when a draft was sent before the check finished. It is not too late to act. */
        val afterSharing = Advice(
            "Did you just share private details?",
            "If you sent a PIN, password, code or card number, act now. Call your bank, and change any password you " +
                "shared. Scammers are good at this. It is not your fault.",
            listOf(bank),
        )

        fun forOutgoing(v: Verdict): Advice = when {
            v.isCrisis -> Advice(
                "You matter, and you are not alone",
                "It sounds like things are really hard. You can still send your message. " +
                    "You can also talk to someone right now, about anything. If you are in danger, call 999.",
                listOf(samaritans, childline, shout), calm = true,
            )
            v.label == Label.FINANCIAL -> Advice(
                "Stop: are you about to share money or private details?",
                "Never send a PIN, password, security code or card number in a message, not even to someone you know.",
                listOf(bank),
            )
            v.label == Label.HARASSMENT -> Advice(
                "How would this feel to read?",
                "This could hurt someone. Take a moment. You can change it or not send it.",
                emptyList(),
            )
            else -> Advice(
                "Take a moment first",
                "Being asked to keep a chat secret or move to another app is a warning sign. Talk to someone you trust before you reply.",
                emptyList(),
            )
        }
    }
}

/**
 * Asks a trusted person for help. It opens the user's own messaging app with a ready-made text, and
 * nothing is sent until they press send there. It never includes the message or who sent it.
 */
object TrustedContact {
    fun request(number: String): Intent =
        Advice.text(number, "Hi, I got a message I'm not sure about. Could you call me when you can?")
}

/** Opens a phone, text or chat app. Returns false if the phone has none, for example on a tablet. */
fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))   // needed when called from the keyboard
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
