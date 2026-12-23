package app.safetykeyboard.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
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
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.SafetyField
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The longest name that the family server takes. */
internal const val LONGEST_NAME = 30
internal const val LONGEST_FAMILY_NAME = 40

private val word = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next)

@Composable
fun SignInScreen(busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onGoogle: () -> Unit, onEmail: (String) -> Unit) = DetailPage(
    "Sign in", onBack, "So that your family knows it’s you. If you have no account yet, you get one.",
) {
    var email by rememberSaveable { mutableStateOf("") }
    fun send() {
        if (!busy && email.isNotBlank()) onEmail(email.trim())
    }
    GoogleButton(enabled = !busy, onGoogle)
    Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(SafetyColor.Line))
        Text("or", style = SafetyType.bodySmall, color = SafetyColor.Grey)
        Box(Modifier.weight(1f).height(1.dp).background(SafetyColor.Line))
    }
    SafetyField(
        "Email address", email, { email = it.take(120) }, Modifier.semantics { contentType = ContentType.EmailAddress }, hint = "you@example.com",
        options = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send), actions = KeyboardActions { send() },
    )
    Spacer(Modifier.height(16.dp))
    Problem(trouble)
    SafetyButton(if (busy) "One moment…" else "Email me a code", Modifier.fillMaxWidth(), enabled = !busy && email.isNotBlank(), onClick = ::send)
    Spacer(Modifier.height(20.dp))
    Text(
        "Clerk looks after the accounts. It keeps your email address, and learns nothing about your messages. You can delete the account at any time, right here in the app. Accounts are for people who are 13 or older.",
        style = SafetyType.bodySmall, color = SafetyColor.Grey,
    )
}

@Composable
fun CodeScreen(email: String, busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onAgain: () -> Unit, onCode: (String) -> Unit) =
    DetailPage("Check your email", onBack, "We sent a six-digit code to $email.") {
        var code by rememberSaveable { mutableStateOf("") }
        fun send() {
            if (!busy && code.length == CODE) onCode(code)
        }
        SafetyField(
            "The code", code, { typed -> code = typed.filter { it.isDigit() }.take(CODE) }, Modifier.semantics { contentType = ContentType.SmsOtpCode }, hint = "123456",
            options = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), actions = KeyboardActions { send() },
        )
        Spacer(Modifier.height(16.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Carry on", Modifier.fillMaxWidth(), enabled = !busy && code.length == CODE, onClick = ::send)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Send a new code") { if (!busy) onAgain() } }
    }

private const val CODE = 6

@Composable
fun CreateFamilyScreen(name: String, busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onCreate: (family: String, me: String) -> Unit) =
    DetailPage("Create a family", onBack, "You’ll be its first guardian. Then you can invite the others.") {
        var family by rememberSaveable { mutableStateOf("") }
        var me by rememberSaveable { mutableStateOf(name) }
        val ready = !busy && family.isNotBlank() && me.isNotBlank()
        SafetyField("Family name", family, { family = it.take(LONGEST_FAMILY_NAME) }, hint = "The Shahs", options = word)
        Spacer(Modifier.height(16.dp))
        MyName(me, { me = it }) { if (ready) onCreate(family.trim(), me.trim()) }
        Spacer(Modifier.height(24.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Create it", Modifier.fillMaxWidth(), enabled = ready) { onCreate(family.trim(), me.trim()) }
    }

@Composable
fun JoinScreen(name: String, busy: Boolean, trouble: Trouble?, onBack: () -> Unit, onLook: (code: String, me: String) -> Unit) =
    DetailPage("Join a family", onBack, "A guardian can make a code for you in their own app. You’ll see whose family it is before you join.") {
        var code by rememberSaveable { mutableStateOf("") }
        var me by rememberSaveable { mutableStateOf(name) }
        val ready = !busy && code.count { it.isLetterOrDigit() } == INVITE && me.isNotBlank()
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

/** First who it is for, then the code. */
@Composable
fun InviteContent(invite: Invite?, busy: Boolean, trouble: Trouble?, onMake: (Role) -> Unit, onShare: (Invite) -> Unit, onDone: () -> Unit) {
    var role by rememberSaveable { mutableStateOf(Role.MEMBER) }
    if (invite == null) {
        SegmentedControl(listOf(Role.MEMBER to "A member", Role.GUARDIAN to "A guardian"), role) { role = it }
        Spacer(Modifier.height(12.dp))
        Text(
            if (role == Role.MEMBER) "Somebody to look out for. They decide for themselves whether guardians get alerts about them."
            else "Somebody who looks out for the others. They get alerts, and can invite and remove people.",
            style = SafetyType.bodyLarge, color = SafetyColor.Grey,
        )
        Spacer(Modifier.height(24.dp))
        Problem(trouble)
        SafetyButton(if (busy) "One moment…" else "Make a code", Modifier.fillMaxWidth(), enabled = !busy) { onMake(role) }
    } else {
        Box(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(24.dp), Alignment.Center) {
            DisplayText(invite.spoken, Modifier.semantics { contentDescription = invite.code.toList().joinToString(" ") }, SafetyType.displayMedium)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "For one ${invite.role.id}, until ${day(invite.until)}. They open Safety Keyboard, go to Trusted people, then Family alerts, and type it in.",
            style = SafetyType.bodyLarge, color = SafetyColor.Grey,
        )
        Spacer(Modifier.height(24.dp))
        SafetyButton("Send the code", Modifier.fillMaxWidth(), icon = SafetyIcons.Chat) { onShare(invite) }
        Spacer(Modifier.height(12.dp))
        SafetyButton("Done", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDone)
    }
}

internal fun day(time: Long, zone: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(time).atZone(zone).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK))

/** Goes out as a text message, so it says what the app is and that nobody has to do this. */
internal fun invitation(family: String, invite: Invite) =
    "Join “$family” on Safety Keyboard. Open the app, go to Trusted people, then Family alerts, and type in this code: ${invite.spoken}. It works once, until ${day(invite.until)}."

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
private fun GoogleButton(enabled: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().pressable(SafetyShape.Pill, enabled, onClick = onClick).heightIn(min = 56.dp)
        .background(Color.White, SafetyShape.Pill).border(1.dp, Color(0xFF747775), SafetyShape.Pill).padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
) {
    Image(GoogleG, null, Modifier.size(20.dp))
    Text("Continue with Google", style = SafetyType.titleMedium, color = Color(0xFF1F1F1F))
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
