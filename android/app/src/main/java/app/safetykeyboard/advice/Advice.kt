package app.safetykeyboard.advice

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.safetykeyboard.data.Audience
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.Verdict

/** One thing the user can do, such as phoning a helpline. [button] is what it is called on a button. */
class Help(val text: String, val button: String = text, val intent: () -> Intent)

/** Somebody to talk to at once. */
data class Lifeline(val name: String, val number: String, val terms: String) {
    fun dial() = Advice.dial(number.replace(" ", ""))
}

/** What to say for each kind of risk. Plain words, short sentences, no blame. Have real users read these. */
class Advice(val title: String, val summary: String, val help: List<Help>, val steps: List<String> = emptyList(), val calm: Boolean = false) {
    companion object {
        fun dial(number: String) = Intent(Intent.ACTION_DIAL, "tel:$number".toUri())
        fun text(number: String, body: String) =
            Intent(Intent.ACTION_SENDTO, "smsto:$number".toUri()).putExtra("sms_body", body)

        private val samaritans = Help("Call Samaritans: 116 123 (free, day or night)", "Call Samaritans") { dial("116123") }
        private val childline = Help("Call Childline: 0800 1111 (free)", "Call Childline") { dial("08001111") }
        private val childlineForSome = Help("Under 19? Call Childline: 0800 1111 (free)", "Call Childline") { dial("08001111") }
        private val shout = Help("Prefer to text? Text SHOUT to 85258", "Text Shout") { text("85258", "SHOUT") }
        val bank = Help("Call your bank safely: dial 159", "Call 159") { dial("159") }
        private val silverLine = Help("Call The Silver Line: 0800 4 70 80 90 (free)", "Call The Silver Line") { dial("08004708090") }
        private val silverLineForSome = Help("Older? Call The Silver Line: 0800 4 70 80 90 (free)", "Call The Silver Line") { dial("08004708090") }
        val police = Help("Tell the police: 101, or 999 in danger", "Call 101") { dial("101") }

        /** Run by Childline and the Internet Watch Foundation, for people under 18. */
        private val reportRemove = Help("Get a picture of you taken down (under 18)", "Report Remove") { Intent(Intent.ACTION_VIEW, "https://www.childline.org.uk/remove".toUri()) }

        /** The one line to put on a button while somebody is having a hard time. */
        fun lifeline(whose: Audience): Lifeline = if (whose == Audience.YOUNG) Lifeline("Childline", "0800 1111", "free") else Lifeline("Samaritans", "116 123", "free, day or night")

        /** For somebody who worries about someone else, whatever their age. */
        val listeners: List<Help> get() = listeners(Audience.ANYONE)

        /** Nobody should have to work out which of the numbers is for them, once they have told us. */
        private fun listeners(whose: Audience) = when (whose) {
            Audience.YOUNG -> listOf(childline, shout, samaritans)
            Audience.ANYONE -> listOf(samaritans, childlineForSome, shout)
            Audience.OLDER -> listOf(samaritans, silverLine)
        }

        fun forIncoming(v: Verdict, whose: Audience = Audience.ANYONE): Advice {
            val young = whose == Audience.YOUNG
            return when {
                v.isCrisis -> Advice(
                    "They may be having a hard time",
                    "This message sounds like someone who may not be safe. You do not have to fix it alone. Reply kindly, " +
                        "stay in touch, and tell ${if (young) "an adult" else "someone"} you trust. If someone is in danger right now, call 999.",
                    listeners(whose),
                    listOf(
                        if (young) "Reply kindly. You don’t need perfect words." else "Reply kindly, or give them a ring.",
                        if (young) "Tell an adult you trust today." else "Tell someone who is close to them.",
                        "If they’re in danger right now, call 999.",
                    ),
                    calm = true,
                )
                Policy.ENCOURAGES_SELF_HARM in v.reasons -> Advice(
                    "That message is not OK",
                    "Nobody should say that to you, and it is not true. You do not have to reply. Talk to someone who will listen.",
                    listeners(whose),
                    listOf("Don’t reply. You owe them nothing.", "Talk to someone who will listen, now.", "Keep the message, then block the sender."),
                    calm = true,
                )
                Policy.BLACKMAIL in v.reasons -> Advice(
                    "This is not your fault",
                    "This looks like blackmail. Do not pay and do not reply. Keep the messages as proof, then block the sender. Tell someone you trust. " +
                        "You can report it to the police on 101. If you are in danger, call 999.",
                    if (young) listOf(childline, reportRemove, police) else if (whose == Audience.OLDER) listOf(police, samaritans) else listOf(police, childlineForSome, reportRemove, samaritans),
                    listOf(
                        if (young) "Don’t pay, and don’t send any more pictures." else "Don’t pay, and don’t reply.",
                        if (young) "Keep the messages as proof. Don’t pass any pictures on." else "Keep the messages. They are proof.",
                        if (young) "Tell an adult you trust, or call Childline." else "Tell someone you trust, and call the police on 101.",
                    ),
                )
                v.label == Label.FINANCIAL -> Advice(
                    "Pause before you pay or share",
                    "This message asks for money, details, a code or a click. Real banks never ask for your PIN, password or codes. " +
                        "Check with the person or company in a way you already trust.",
                    listOf(bank),
                    listOf(
                        "Don’t send money, codes or card details yet.",
                        "Leave any link alone.",
                        if (young) "Show it to someone at home before you do anything." else "Ring the person or company on a number you already have.",
                    ),
                )
                v.reasons.any { it in Policy.TOO_CLOSE } -> Advice(
                    "You can say no to this",
                    "People who mean harm often ask for pictures, for where you are, or to meet alone. " +
                        "You have done nothing wrong. Talk to someone you trust before you reply.",
                    when (whose) {
                        Audience.YOUNG -> listOf(childline, reportRemove, shout)
                        Audience.ANYONE -> listOf(childlineForSome, reportRemove, police)
                        Audience.OLDER -> listOf(silverLine, police)
                    },
                    listOf(
                        "Don’t send pictures, and don’t say where you are.",
                        "Keep the messages, and stay in this app.",
                        if (young) "Tell an adult you trust, even if they say not to." else "Tell someone you trust, even if they say not to.",
                    ),
                )
                v.label == Label.IMPERSONATION && v.reasons.any { it in Policy.HIDING } -> Advice(
                    "Be careful with secrets",
                    "Asking you to hide a chat, delete messages or move to another app is a common trick. " +
                        "You have done nothing wrong. Talk to someone you trust before you reply.",
                    when (whose) {
                        Audience.YOUNG -> listOf(childline, shout)
                        Audience.ANYONE -> listOf(childlineForSome, silverLineForSome)
                        Audience.OLDER -> listOf(silverLine)
                    },
                    listOf(
                        if (young) "Don’t send pictures, and don’t agree to meet." else "Don’t send money or personal details.",
                        "Stay in this app, and keep the messages.",
                        if (young) "Tell an adult you trust, even if they say not to." else "Tell someone you trust, even if they say not to.",
                    ),
                )
                v.label == Label.IMPERSONATION -> Advice(
                    "Is this really who they say?",
                    "Anyone can claim to be family, a bank or the police. Call the person on the number you already have.",
                    listOf(bank),
                    listOf("Don’t reply to this message yet.", "Ring them on the number you already have.", "Send nothing until you’re sure it’s them."),
                )
                v.label == Label.URGENCY -> Advice(
                    "There’s no need to rush",
                    "This message is trying to hurry or scare you. Real organisations give you time. " +
                        "You can ignore it, or check using a number you find yourself.",
                    emptyList(),
                    listOf("Put the phone down for ten minutes.", "Leave any link or number in it alone.", "Look up the real number yourself, then check."),
                )
                else -> Advice(
                    "You don’t have to answer this",
                    "This message looks unkind or threatening. Keep a screenshot, do not reply in anger, and tell someone you trust. " +
                        "You can block and report in the app.",
                    when (whose) {
                        Audience.YOUNG -> listOf(childline, shout, samaritans)
                        Audience.ANYONE -> listOf(childlineForSome, samaritans)
                        Audience.OLDER -> listOf(silverLine, samaritans)
                    },
                    listOf("Don’t reply while you’re upset.", "Take a screenshot, in case you want to report it.", if (young) "Tell an adult you trust, then block them." else "Tell someone you trust, then block them."),
                )
            }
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
                listeners(Audience.ANYONE), calm = true,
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
