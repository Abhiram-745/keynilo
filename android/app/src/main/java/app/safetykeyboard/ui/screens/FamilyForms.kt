package app.safetykeyboard.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.safetykeyboard.R
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.SafetyField
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The longest name that the family server takes. */
internal const val LONGEST_NAME = 30
internal const val LONGEST_FAMILY_NAME = 40

@Composable
fun SignInScreen(busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onGoogle: () -> Unit, onEmail: (String) -> Unit) = DetailPage(
    "Sign in or sign up", onBack, "So that your family knows it’s you. If you’re new, we make your account along the way.",
) {
    var email by rememberSaveable { mutableStateOf("") }
    var google by remember { mutableStateOf(false) }
    fun send() {
        if (busy || email.isBlank()) return
        google = false
        onEmail(email.trim())
    }
    Picture(R.drawable.art_sign_in, 176.dp)
    Spacer(Modifier.height(20.dp))
    Problem(trouble)
    GoogleButton(if (busy && google) "Opening Google…" else "Continue with Google", enabled = !busy) {
        google = true
        onGoogle()
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(SafetyColor.Line))
        Text("or with your email", style = SafetyType.bodySmall, color = SafetyColor.Grey)
        Box(Modifier.weight(1f).height(1.dp).background(SafetyColor.Line))
    }
    SafetyField(
        "Email address", email, { email = it.take(120) }, Modifier.semantics { contentType = ContentType.EmailAddress }, hint = "you@example.com",
        options = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send), actions = KeyboardActions { send() },
    )
    Spacer(Modifier.height(16.dp))
    SafetyButton(if (busy && !google) "One moment…" else "Email me a code", Modifier.fillMaxWidth(), enabled = !busy && email.isNotBlank(), onClick = ::send)
    Spacer(Modifier.height(20.dp))
    Text(
        "No password to remember. Clerk looks after the accounts: it keeps your email address, and with Google also your name and picture. It learns nothing about your messages. You can delete the account at any time, right here in the app. Accounts are for people who are 13 or older.",
        style = SafetyType.bodySmall, color = SafetyColor.Grey,
    )
}

@Composable
fun CodeScreen(email: String, busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onAgain: () -> Unit, onCode: (String) -> Unit) =
    DetailPage("Check your email", onBack, "We sent a six-digit code to $email.") {
        Picture(R.drawable.art_mail, 176.dp)
        Spacer(Modifier.height(20.dp))
        var code by rememberSaveable { mutableStateOf("") }
        fun send() {
            if (!busy && code.length == CODE) onCode(code)
        }
        SafetyField(
            "The code", code, { typed ->
                val now = typed.filter { it.isDigit() }.take(CODE)
                val whole = now.length == CODE && now != code
                code = now
                if (whole) send()   // nobody has to look for the button
            }, Modifier.semantics { contentType = ContentType.SmsOtpCode }, hint = "123456",
            options = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), actions = KeyboardActions { send() },
        )
        Spacer(Modifier.height(16.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Carry on", Modifier.fillMaxWidth(), enabled = !busy && code.length == CODE, onClick = ::send)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Send a new code") { if (!busy) onAgain() } }
    }

private const val CODE = 6

/** With a name there is a family name as well, so that one tap can be enough. */
@Composable
fun CreateFamilyScreen(name: String, busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onCreate: (family: String, me: String) -> Unit) =
    DetailPage("Create a family", onBack, "You’ll be its first guardian. Next, you invite the others.") {
        var me by rememberSaveable { mutableStateOf(name) }
        var own by rememberSaveable { mutableStateOf<String?>(null) }   // null until they think of one themselves
        val family = own ?: if (me.isBlank()) "" else "${me.trim()}’s family"
        val ready = !busy && family.isNotBlank() && me.isNotBlank()
        fun create() {
            if (ready) onCreate(family.trim(), me.trim())
        }
        Picture(R.drawable.art_create, 188.dp)
        Spacer(Modifier.height(20.dp))
        MyName(me, { me = it }, ::create)
        Spacer(Modifier.height(16.dp))
        SafetyField(
            "Family name", family, { own = it.take(LONGEST_FAMILY_NAME) }, hint = "The Shahs",
            options = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done), actions = KeyboardActions { create() },
        )
        Spacer(Modifier.height(24.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Create my family", Modifier.fillMaxWidth(), enabled = ready, onClick = ::create)
    }

/** [invited] is the code from an invitation that was opened, or empty. */
@Composable
fun JoinScreen(name: String, invited: String, busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onLook: (code: String, me: String) -> Unit) =
    DetailPage(
        if (invited.isEmpty()) "Join a family" else "You’re invited!", onBack,
        if (invited.isEmpty()) "Open the invitation that a guardian sent you, or type in its code. You’ll see whose family it is before you join."
        else "Tell the family what to call you. You’ll see whose family it is before you join.",
    ) {
        var code by rememberSaveable { mutableStateOf(invited.chunked(INVITE / 2).joinToString("-")) }
        var me by rememberSaveable { mutableStateOf(name) }
        val ready = !busy && code.count { it.isLetterOrDigit() } == INVITE && me.isNotBlank()
        Picture(R.drawable.art_invite, 176.dp)
        Spacer(Modifier.height(20.dp))
        SafetyField(
            "The code", code, { code = it.uppercase(Locale.ROOT).take(INVITE + 3) }, hint = "ABCD-2345",
            options = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        )
        Spacer(Modifier.height(16.dp))
        MyName(me, { me = it }) { if (ready) onLook(code, me.trim()) }
        Spacer(Modifier.height(24.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Carry on", Modifier.fillMaxWidth(), enabled = ready) { onLook(code, me.trim()) }
    }

private const val INVITE = 8

@Composable
private fun MyName(name: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    SafetyField(
        "Your first name", name, { onChange(it.take(LONGEST_NAME)) }, hint = "Priya",
        options = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done), actions = KeyboardActions { onDone() },
    )
    Text("The others in the family see it.", Modifier.padding(top = 6.dp), style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

/** First who it is for, which is one tap, and then the invitation: to scan, to send or to read out. */
@Composable
fun InviteContent(invite: Invite?, busy: Boolean, trouble: Trouble?, onMake: (Role) -> Unit, onShare: (Invite) -> Unit, onDone: () -> Unit) {
    if (invite == null) {
        Picture(R.drawable.art_together, 180.dp)
        Spacer(Modifier.height(20.dp))
        Text(if (busy) "One moment…" else "Who is it for?", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
        Spacer(Modifier.height(16.dp))
        Problem(trouble)
        RowCard(rows = listOf(
            { LinkRow("Someone to look out for", "They decide for themselves whether guardians get alerts about them") { if (!busy) onMake(Role.MEMBER) } },
            { LinkRow("Another guardian", "They get alerts too, and can invite and remove people") { if (!busy) onMake(Role.GUARDIAN) } },
        ))
    } else {
        Text("Next to each other? Let their camera look at this. It’s for one ${invite.role.id}, until ${day(invite.until)}.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            QrCode(invite.link, Modifier.size(200.dp))
            Spacer(Modifier.height(16.dp))
            Text(invite.spoken, Modifier.semantics { contentDescription = invite.code.toList().joinToString(" ") }, style = SafetyType.titleMedium, color = SafetyColor.Title)
        }
        Spacer(Modifier.height(20.dp))
        SafetyButton("Send the invitation", Modifier.fillMaxWidth(), icon = SafetyIcons.Chat) { onShare(invite) }
        Spacer(Modifier.height(12.dp))
        SafetyButton("Done", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDone)
    }
}

/** Black on white in the dark as well: many cameras read nothing else. */
@Composable
private fun QrCode(text: String, modifier: Modifier) {
    val squares = remember(text) { Encoder.encode(text, ErrorCorrectionLevel.M).matrix }
    Canvas(modifier.background(Color.White, SafetyShape.Field).padding(16.dp).semantics { contentDescription = "Invitation to scan with a camera" }) {
        val side = size.minDimension / squares.width
        // A hair too large, so that no light shows between two dark squares.
        for (y in 0 until squares.height) for (x in 0 until squares.width) if (squares[x, y].toInt() == 1) drawRect(Color.Black, Offset(x * side, y * side), Size(side + 0.5f, side + 0.5f))
    }
}

internal fun day(time: Long, zone: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(time).atZone(zone).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK))

/** Goes out as a message, so it says who it is from, what the app is and that nobody has to do this. */
internal fun invitation(family: String, invite: Invite) =
    "You’re invited to “$family” on Keynilo, an app that warns about scams and unkind messages. If you’d like to join, open this on your Android phone: ${invite.link}\n\n" +
        "Or type in the code ${invite.spoken}. It works once, until ${day(invite.until)}."

/** Every "are you sure" about a family: what happens, a button that does it and one that does not. */
@Composable
fun SureContent(text: String, yes: String, no: String, busy: Boolean, trouble: Trouble?, onYes: () -> Unit, onNo: () -> Unit) {
    Text(text, style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(24.dp))
    Problem(trouble)
    SafetyButton(if (busy) "One moment…" else yes, Modifier.fillMaxWidth(), ButtonKind.Strong, enabled = !busy, onClick = onYes)
    Spacer(Modifier.height(12.dp))
    SafetyButton(no, Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onNo)
}

internal fun removal(member: Member) =
    if (member.role == Role.GUARDIAN) "${member.name} gets no more alerts, and can’t look after this family any more. They can see that they were removed."
    else "You get no more alerts about ${member.name}. They can see that they were removed, and can only come back with a new code."

/** Google wants its own colours, a light ground and these words: https://developers.google.com/identity/branding-guidelines */
@Composable
private fun GoogleButton(words: String, enabled: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().pressable(SafetyShape.Pill, enabled, onClick = onClick).heightIn(min = 56.dp)
        .background(Color.White, SafetyShape.Pill).border(1.dp, Color(0xFF747775), SafetyShape.Pill).padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
) {
    Image(GoogleG, null, Modifier.size(20.dp))
    Text(words, style = SafetyType.titleMedium, color = Color(0xFF1F1F1F))
}

private val GoogleG: ImageVector by lazy {
    ImageVector.Builder(defaultWidth = 48.dp, defaultHeight = 48.dp, viewportWidth = 48f, viewportHeight = 48f).apply {
        for ((colour, path) in listOf(
            0xFFEA4335 to "M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z",
            0xFF4285F4 to "M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z",
            0xFFFBBC05 to "M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z",
            0xFF34A853 to "M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z",
        )) addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color(colour)))
    }.build()
}
