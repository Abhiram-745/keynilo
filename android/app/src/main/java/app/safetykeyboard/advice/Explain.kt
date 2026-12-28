package app.safetykeyboard.advice

import androidx.compose.ui.graphics.vector.ImageVector
import app.safetykeyboard.data.Alert
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.ui.art.SafetyIcons

/** The yellow chip at the top of an alert. */
data class Category(val title: String, val icon: ImageVector)

/** One reason in plain words. [title] also works as a one-line summary in a list. */
data class Reason(val icon: ImageVector, val title: String, val body: String, val inShort: String)

/** What the keyboard shows. [support] is the dark card with the phone number, and it never blocks anything. */
data class Nudge(val title: String, val text: String, val icon: ImageVector, val gentle: Boolean, val support: Boolean)

/**
 * Turns a verdict into words. The model may only choose reasons from a fixed list (docs/schema.md, section 4),
 * so every one of them has its own text here, and a unit test checks that none is missing.
 *
 * Tone: calm, short, no blame, and never more certain than we are. Read it out to a teenager and to a
 * grandparent before you change it.
 */
object Explain {
    private const val LINK = "payment or login link"

    fun category(v: Verdict): Category = when {
        v.isCrisis -> Category("Someone may need support", SafetyIcons.Heart)
        Policy.BLACKMAIL in v.reasons -> Category("Looks like blackmail", SafetyIcons.Lock)
        LINK in v.reasons -> Category("Possible scam", SafetyIcons.Parcel)
        v.label == Label.FINANCIAL -> Category("Money or password ask", SafetyIcons.Key)
        v.label == Label.URGENCY -> Category("Pressure", SafetyIcons.Clock)
        v.reasons.any { it in Policy.TOO_CLOSE } -> Category("Too personal", SafetyIcons.Person)
        v.label == Label.IMPERSONATION && v.reasons.any { it in Policy.HIDING } -> Category("Asks you to keep a secret", SafetyIcons.Lock)
        v.label == Label.IMPERSONATION -> Category("Pretending to be someone", SafetyIcons.People)
        v.label == Label.HARASSMENT -> Category("Unkind message", SafetyIcons.ChatMinus)
        else -> Category("Looks fine", SafetyIcons.ShieldCheck)
    }

    fun aboutMoney(v: Verdict) = !v.isCrisis && (v.label == Label.FINANCIAL || LINK in v.reasons)

    /** The big words on the alert screen. */
    fun headline(v: Verdict): String = when {
        v.isCrisis -> "They may need you"
        v.label == Label.HARASSMENT || Policy.BLACKMAIL in v.reasons -> "You did nothing wrong"
        else -> "Take a moment"
    }

    /** [text] is only used to say "bank code" when the message is really about a bank. */
    fun reasons(v: Verdict, text: String = ""): List<Reason> = v.reasons.mapNotNull {
        if (it == "asks for password or code" && "bank" in text.lowercase()) BANK_CODE else REASONS[it] ?: OURS[it] ?: LINK_REASONS[it]
    }.ifEmpty { listOf(UNSURE) }

    /** One line for a list. */
    fun summary(alert: Alert): String = reasons(alert.verdict, alert.text).first().title

    /** "a message that asks for money", for a note that has little room and must not quote the message. */
    fun about(v: Verdict): String = if (v.isCrisis) "someone sounds as if they’re struggling" else "this message ${reasons(v).first().inShort}"

    /** Chat apps show the number itself when it is not saved, so a number means that it is not a contact. */
    fun sender(alert: Alert): String = when {
        alert.from.isBlank() -> "Unknown sender"
        isNumber(alert.from) -> "From ${alert.from} · not in your contacts"
        else -> "From ${alert.from}"
    }

    fun isNumber(name: String) = name.count { it.isDigit() } >= 7 && name.none { it.isLetter() }

    /** 07b: a flagged message is waiting in this app, and the person has just tapped the text box. */
    fun beforeReply(v: Verdict): Nudge = when {
        v.isCrisis -> Nudge(
            "You don’t have to fix it alone", "They may be having a hard time. Samaritans will listen to you too, free, day or night.",
            SafetyIcons.Heart, gentle = true, support = true,
        )
        Policy.ENCOURAGES_SELF_HARM in v.reasons -> Nudge(
            "That message is not OK", "Nobody should say that to you, and it isn’t true. Samaritans will listen, free, day or night.",
            SafetyIcons.Heart, gentle = true, support = true,
        )
        else -> {
            val signs = reasons(v).map { it.inShort }.distinct().take(2).joinToString(" and ")
            Nudge("Before you reply", "This message $signs. You don’t have to answer it.", SafetyIcons.Clock, gentle = true, support = false)
        }
    }

    /** 07 and 07c: something in the draft itself. */
    fun whileTyping(v: Verdict, draft: String): Nudge {
        if (v.isCrisis) {
            return Nudge(
                "You’re not alone", "It sounds like today is hard. Samaritans will listen, free, day or night.",
                SafetyIcons.Heart, gentle = true, support = true,
            )
        }
        val low = draft.lowercase()
        val text = when (v.label) {
            Label.FINANCIAL -> when {
                Regex("""\bpin\b""").containsMatchIn(low) -> "Don’t send that PIN. Your bank will never ask for it."
                "code" in low -> "Don’t send that code. Your bank will never ask for it."
                Regex("""pass ?(word|code)""").containsMatchIn(low) -> "Don’t send that password. No real company will ask for it."
                v.reasons.any { it == "asks for money" || it == "asks for gift cards" } ->
                    "Check who you’re paying first. Call them on a number you already have."
                else -> "Don’t send bank or card details in a chat, even to someone you know."
            }
            Label.IMPERSONATION -> "Being asked to keep a secret or move apps is a warning sign. Talk to someone first."
            Label.HARASSMENT -> "This could hurt to read. You can change it, or not send it."
            else -> "There’s no need to rush. Take a breath, then decide."
        }
        return Nudge("Hold on a sec", text, SafetyIcons.ShieldCheck, gentle = true, support = false)
    }

    /** The chat app's own Send button was faster than the check. */
    val alreadySent = Nudge(
        "Did you share a code or PIN?", "Call your bank now on 159, and change any password you sent. It’s not your fault.",
        SafetyIcons.Phone, gentle = true, support = false,
    )

    private val UNSURE = Reason(
        SafetyIcons.ShieldCheck, "Something feels off", "We’re not sure about this one. If it feels wrong, trust that feeling.", "feels a bit off",
    )

    private val BANK_CODE = Reason(
        SafetyIcons.Key, "Asks for your bank code", "Real banks never ask you to send a code, by text or on the phone.", "asks for a code",
    )

    internal val REASONS: Map<String, Reason> = mapOf(
        // Pressure
        "pressure to act fast" to Reason(SafetyIcons.Clock, "Tries to rush you", "Threats and deadlines are there to stop you thinking.", "tries to rush you"),
        "threat of loss or penalty" to Reason(SafetyIcons.Clock, "Says you’ll lose something", "Real organisations give you time and write to you properly.", "says you’ll lose something"),
        "too good to be true" to Reason(SafetyIcons.Clock, "Sounds too good to be true", "Surprise prizes and easy money are how many scams begin.", "sounds too good to be true"),
        "scare tactic" to Reason(SafetyIcons.Clock, "Tries to scare you", "Frightened people act fast. You can stop and check first.", "tries to scare you"),
        // Money and secrets
        "asks for money" to Reason(SafetyIcons.Key, "Asks for money", "Check with them another way, such as a call to the number you already have.", "asks for money"),
        "asks for gift cards" to Reason(SafetyIcons.Key, "Asks for gift cards", "No real company or official is ever paid in gift cards.", "asks for gift cards"),
        "asks for bank details" to Reason(SafetyIcons.Key, "Asks for bank details", "Your bank already has them. It won’t ask in a message.", "asks for bank details"),
        "asks for password or code" to Reason(SafetyIcons.Key, "Asks for a code or password", "No real company asks you to send one, by text or on the phone.", "asks for a code"),
        LINK to Reason(SafetyIcons.Parcel, "Asks you to pay through a link", "Don’t tap it. Go to the website or app you normally use.", "has a link to pay or log in"),
        "sharing private details" to Reason(SafetyIcons.Key, "Shares private details", "Keep PINs, codes and card numbers out of chats.", "shares private details"),
        // Who it is, and secrecy
        "claims a new number" to Reason(SafetyIcons.People, "Says it’s a new number", "Call the old number first. If they answer, it was a trick.", "says it’s from a new number"),
        "pretends to be official" to Reason(SafetyIcons.People, "Claims to be official", "Anyone can use a bank’s or the police’s name. Look up the number yourself.", "claims to be official"),
        "pretends to be someone known" to Reason(SafetyIcons.People, "Claims to know you", "Ask something only they would know, or call them.", "claims to be someone you know"),
        "asks to keep a secret" to Reason(SafetyIcons.Lock, "Asks you to keep a secret", "You can always tell someone you trust. You’ve done nothing wrong.", "asks you to keep a secret"),
        "asks to move apps" to Reason(SafetyIcons.Swap, "Asks to move to another app", "People who want to hide often ask this. You can say no.", "asks you to move to another app"),
        "asks to delete chat" to Reason(SafetyIcons.Trash, "Asks you to delete the chat", "Keep it. It may help someone help you.", "asks you to delete the chat"),
        // Harm
        "insults or bullying" to Reason(SafetyIcons.ChatMinus, "Unkind words", "This is about them, not you. You don’t have to reply.", "is unkind"),
        "threat of violence" to Reason(SafetyIcons.ChatMinus, "Threatens you", "Keep the message and tell someone you trust. If you’re in danger, call 999.", "sounds like a threat"),
        Policy.BLACKMAIL to Reason(SafetyIcons.Lock, "Threatens to share something", "Don’t pay and don’t reply. It’s not your fault, and people can help.", "threatens to share something private"),
        "hate about identity" to Reason(SafetyIcons.ChatMinus, "Hateful words", "Nobody should be spoken to like this. You can report it in the app.", "is hateful"),
        Policy.ENCOURAGES_SELF_HARM to Reason(SafetyIcons.Heart, "Tells you to hurt yourself", "That is never OK, and it isn’t true. Talk to someone who will listen.", "is not OK"),
        Policy.MAY_BE_IN_CRISIS to Reason(SafetyIcons.Heart, "They may be struggling", "Reply kindly, stay in touch and tell someone you trust. In danger now? Call 999.", "sounds like someone is struggling"),
    )

    /** What only the app's own rules can say (safety_net.json, age_rules.json). The model does not know these. */
    internal val OURS: Map<String, Reason> = mapOf(
        "asks for personal details" to Reason(SafetyIcons.Key, "Asks for your passport or ID", "With a photo of it, someone can open accounts in your name. Check who is asking first.", "asks for your ID"),
        "asks for private photos" to Reason(SafetyIcons.Lock, "Asks for private photos", "You never owe anyone a picture. Once it’s sent, you can’t take it back.", "asks for private photos"),
        "asks if you are alone" to Reason(SafetyIcons.Person, "Asks something too personal", "You don’t have to say how old you are, where you are or who is with you.", "gets too personal"),
        "asks to meet in secret" to Reason(SafetyIcons.People, "Wants to meet in secret", "Someone safe doesn’t mind if you bring a friend or tell an adult.", "wants to meet you in secret"),
    )

    /** Offline link, sender-spoofing and QR checks (LinkInspector). */
    internal val LINK_REASONS: Map<String, Reason> = mapOf(
        "reported website" to Reason(SafetyIcons.Parcel, "Links to a reported website", "People have reported this website for tricking them. Leave the link alone.", "links to a reported website"),
        "suspicious link" to Reason(SafetyIcons.Parcel, "Has a suspicious link", "This address doesn’t match the real company. Open their app yourself instead.", "has a suspicious link"),
        "spoofed sender" to Reason(SafetyIcons.People, "Sender name doesn’t match", "The email address behind the name isn’t the real company. Don’t trust the name alone.", "looks like a fake sender"),
        "shortened link with pressure" to Reason(SafetyIcons.Parcel, "Hides where a link goes", "Short links can hide fake websites. Go to the company’s site yourself instead.", "hides where a link goes"),
        "qr code link" to Reason(SafetyIcons.Parcel, "QR code leads to a risky link", "Fake QR codes can open scam pages. Check the web address before opening it.", "has a risky QR link"),
    )
}
