package app.safetykeyboard.ui.screens

import app.safetykeyboard.ui.components.BackRow
import app.safetykeyboard.ui.art.Actor
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.safetykeyboard.data.Person
import app.safetykeyboard.family.Family
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.PeopleScene
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.Avatar
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.PageTop
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.SafetyField
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.focusRing
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

/** 08. [onAdd] gets what the new person is likely to be, if that is clear from what was tapped. Without [onFamily], this app has no families. */
@Composable
fun PeopleScreen(people: List<Person>, onAdd: (relation: String?) -> Unit, family: Family? = null, onFamily: (() -> Unit)? = null, onBack: (() -> Unit)? = null, onOpen: (Person) -> Unit) = ScrollPage(top = 12.dp, bottom = SafetySpace.tabBarClearance) {
    BackRow(onBack)
    PageTop("Trusted people", "Who to ask when something feels off.")
    val familyRow = @Composable { LinkRow(family?.name ?: "Family alerts", describe(family), leading = { SpotIcon(Spot.Bell) }, onClick = { onFamily?.invoke() }) }
    // Whoever is in a family comes here for it. For everybody else it is an offer, and that can wait.
    if (onFamily != null && family != null) {
        RowCard(rows = listOf(familyRow))
        Spacer(Modifier.height(20.dp))
    }
    PeopleScene(Modifier.fillMaxWidth().height(137.dp))
    Spacer(Modifier.height(20.dp))
    SafetyButton("Add a person", Modifier.fillMaxWidth(), icon = SafetyIcons.Plus) { onAdd(null) }
    if (people.isEmpty()) {
        Section("Who could it be?", card = true)
        RowCard(rows = starters.map { (relation, title, help) -> { LinkRow(title, help) { onAdd(relation) } } })
    } else {
        Section("Your people")
        Rows(people, Person::id) { PersonRow(it) { onOpen(it) } }
    }
    if (onFamily != null && family == null) {
        Section("Family", card = true)
        RowCard(rows = listOf(familyRow))
    }
}

private fun describe(family: Family?) = when {
    family == null -> "Tell a guardian when something risky arrives"
    family.guarding -> "You’re a guardian"
    family.sharing -> "You share alerts"
    else -> "You don’t share alerts"
}

/** Nobody has been added yet. Three ideas are easier to answer than an empty page. */
private val starters = listOf(
    Triple("Family", "Someone in your family", "A parent, a son, an aunt"),
    Triple("Friend", "A friend or a neighbour", "Someone who picks up the phone"),
    Triple("Teacher", "A teacher or a carer", "Someone you see most weeks"),
)

@Composable
private fun PersonRow(person: Person, onClick: () -> Unit) = LinkRow(person.name, describe(person), leading = { Avatar(person.name, person.id) }, onClick = onClick)

private fun describe(person: Person) = listOf(person.relation, person.number).filter { it.isNotBlank() }.joinToString(" · ")

/** What you can do with one person. */
@Composable
fun PersonSheetContent(person: Person, onAsk: () -> Unit, onCall: () -> Unit, onEdit: () -> Unit) {
    Text(describe(person), style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(20.dp))
    SafetyButton("Ask for a call back", Modifier.fillMaxWidth(), icon = SafetyIcons.Chat, onClick = onAsk)
    Spacer(Modifier.height(12.dp))
    SafetyButton("Call now", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Phone, onClick = onCall)
    Spacer(Modifier.height(16.dp))
    Text(
        "“Ask” opens a text that says you got a message you’re not sure about. You press send. The message itself is not in it.",
        style = SafetyType.bodySmall, color = SafetyColor.Grey,
    )
    Spacer(Modifier.height(8.dp))
    Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Change or remove", onClick = onEdit) }
}

/** Shown when "Ask someone I trust" is tapped and there is more than one person to choose from. */
@Composable
fun AskSheetContent(people: List<Person>, onPick: (Person) -> Unit) {
    Text(
        "We’ll open a text for you to send. It doesn’t include the message or who sent it.",
        style = SafetyType.bodyLarge, color = SafetyColor.Grey,
    )
    Spacer(Modifier.height(8.dp))
    Rows(people, Person::id) { PersonRow(it) { onPick(it) } }
}

private val relations = listOf("Family", "Friend", "Carer", "Teacher", "Other")

internal fun isPhoneNumber(number: String) = number.count { it.isDigit() } in 3..15 && number.all { it.isDigit() || it in "+ ()-" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.EditPersonContent(person: Person?, onSave: (Person) -> Unit, likely: String? = null, name: String = "", onRemove: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(person?.name ?: name) }
    var number by rememberSaveable { mutableStateOf(person?.number.orEmpty()) }
    var relation by rememberSaveable { mutableStateOf(person?.relation ?: likely ?: relations.first()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val contacts = rememberLauncherForActivityResult(PickNumber) { uri ->
        uri?.let(context::readNumber)?.let { (n, p) ->
            name = n
            number = p
        }
    }
    fun save() {
        tried = true
        if (name.isBlank() || !isPhoneNumber(number)) return
        onSave(Person(name.trim(), relation, number.trim(), person?.id ?: java.util.UUID.randomUUID().toString()))
    }
    if (person == null) {
        // On a small screen the boxes matter more.
        if (LocalWindowInfo.current.containerDpSize.height >= 760.dp) {
            Picture(Actor.Book, 150.dp)
            Spacer(Modifier.height(16.dp))
        }
        SafetyButton("Choose from contacts", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Person) {
            runCatching { contacts.launch(Unit) }   // a phone with no contacts app still has the boxes below
        }
        Spacer(Modifier.height(20.dp))
    }
    SafetyField(
        "Name", name, { name = it.take(40) }, hint = "Mum", problem = if (tried && name.isBlank()) "Add a name, so you know who it is." else null,
        options = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    )
    Spacer(Modifier.height(16.dp))
    SafetyField(
        "Phone number", number, { number = it.take(20) }, hint = "07700 900123",
        problem = if (tried && !isPhoneNumber(number)) "Check the number. It should only have digits." else null,
        options = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done), actions = KeyboardActions { save() },
    )
    Spacer(Modifier.height(16.dp))
    Text("Who are they?", style = SafetyType.titleSmall, color = SafetyColor.Title)
    Spacer(Modifier.height(8.dp))
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in relations) {
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .focusRing(source, SafetyShape.Pill)
                    .selectable(option == relation, source, null, role = Role.RadioButton) { relation = option }
                    .heightIn(min = 48.dp)
                    .background(if (option == relation) SafetyColor.Green else SafetyColor.Card, SafetyShape.Pill)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(option, style = SafetyType.titleSmall, color = if (option == relation) SafetyColor.Forest else SafetyColor.Title) }
        }
    }
    Spacer(Modifier.height(24.dp))
    SafetyButton("Save", Modifier.fillMaxWidth(), onClick = ::save)
    if (person != null) {
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { TextLink("Remove ${person.name}", onClick = onRemove) }
    }
}

/** Android's own contact picker. It hands over the one number that was tapped, so no permission is needed. */
private object PickNumber : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) =
        android.content.Intent(android.content.Intent.ACTION_PICK, Phone.CONTENT_URI)

    override fun parseResult(resultCode: Int, intent: android.content.Intent?): Uri? = intent?.data
}

private fun Context.readNumber(uri: Uri): Pair<String, String>? = try {
    contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0).orEmpty().take(40) to it.getString(1).orEmpty().take(20) else null
    }
} catch (_: SecurityException) {
    null
}
