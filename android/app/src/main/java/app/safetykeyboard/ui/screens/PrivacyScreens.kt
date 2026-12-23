package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.SectionTitle
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.components.WholeWords
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The privacy policy in the app's own words. Keep it in step with docs/PRIVACY_POLICY.md. */
@Composable
fun AboutPrivacyScreen(modelOffered: Boolean, onBack: () -> Unit, onPolicy: (() -> Unit)? = null, onLicences: () -> Unit) = DetailPage("About your privacy", onBack) {
    Row(
        Modifier.fillMaxWidth().background(SafetyColor.Hero, SafetyShape.Hero).padding(24.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        WholeWords("Your messages never leave your phone.", SafetyType.titleLarge, SafetyColor.Green, Modifier.weight(1f))
        Mascot(Modifier.width(72.dp))
    }
    Block("What we look at")
    Fact(SafetyIcons.Bell, "New message notifications", "Only from the chat apps you picked, and only while “Check notifications” is on.")
    Divider()
    Fact(SafetyIcons.Keyboard, "What you type in those apps", "Checked while you type, then forgotten. Password boxes are never read.")
    Block("What stays on this phone")
    Fact(SafetyIcons.Bookmark, "Flagged messages", "Kept for 30 days, encrypted. You can delete them in Settings.")
    Divider()
    Fact(SafetyIcons.Keyboard, "New words you use", "Such as names, to suggest them while you type. Only the words, encrypted, and never the message. You can clear them in Settings.")
    Divider()
    Fact(SafetyIcons.People, "Your trusted people", "Their names and numbers, encrypted. They are not told that you added them.")
    Divider()
    Fact(SafetyIcons.Check, "Daily counts", "How many messages were checked. Not who or what.")
    Block("What we never do")
    Fact(SafetyIcons.CloudOff, "Upload your messages", "There is no server to send them to, no account, no ads and no tracking.")
    Divider()
    Fact(SafetyIcons.Lock, "Tell anyone", "Nobody hears from this app. You choose who to ask, and you press send.")
    if (modelOffered) {
        Block("The one time we go online")
        Fact(SafetyIcons.Download, "To fetch the smarter checker", "Only when you tap Download. The website it comes from can see your internet address, as any website can.")
    }
    Spacer(Modifier.height(24.dp))
    Text(
        "We can miss things, and we can be wrong. If a message feels off, trust that feeling and ask someone.",
        style = SafetyType.bodyLarge, color = SafetyColor.Grey,
    )
    Spacer(Modifier.height(12.dp))
    if (onPolicy != null) {
        LinkRow("Full privacy policy", "Opens in your browser", onClick = onPolicy)
        Divider()
    }
    LinkRow("Licences", "The open work inside this app", onClick = onLicences)
    Spacer(Modifier.height(8.dp))
    Text("Version ${BuildConfig.VERSION_NAME}", style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

@Composable
private fun Block(title: String) {
    Spacer(Modifier.height(28.dp))
    SectionTitle(title)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Fact(icon: ImageVector, title: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        IconChip(icon)
        TwoLines(title, text, Modifier.weight(1f))
    }
}

internal class Licence(val name: String, val about: String, val file: String)

internal val licences = listOf(
    Licence("Llama 3.2", "Built with Llama. Llama 3.2 is licensed under the Llama 3.2 Community License, Copyright © Meta Platforms, Inc. All Rights Reserved.", "llama-3.2.txt"),
    Licence("llama.cpp", "MIT License", "llama.cpp.txt"),
    Licence("Word lists", "SCOWL, and counts from Google Books Ngrams by way of SymSpell, CC BY 3.0", "word-lists.txt"),
    Licence("DM Sans", "SIL Open Font License 1.1", "dm-sans.txt"),
    Licence("Bricolage Grotesque", "SIL Open Font License 1.1", "bricolage-grotesque.txt"),
    Licence("Kotlin, Jetpack Compose and AndroidX", "Apache License 2.0", "apache-2.0.txt"),
)

@Composable
fun LicencesScreen(onBack: () -> Unit, onOpen: (Int) -> Unit) = DetailPage("Licences", onBack) {
    licences.forEachIndexed { i, licence ->
        LinkRow(licence.name, licence.about) { onOpen(i) }
        if (i < licences.lastIndex) Divider()
    }
}

@Composable
fun LicenceScreen(index: Int, onBack: () -> Unit) {
    val licence = licences.getOrElse(index) { licences.first() }
    val context = LocalContext.current
    val paragraphs by produceState(emptyList<String>(), licence) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("licences/${licence.file}").bufferedReader().use { it.readText() }.trim().split(Regex("\n\\s*\n"))
        }
    }
    DetailPage(licence.name, onBack) {
        Column { for (p in paragraphs) Text(p.trim().replace(Regex("\\s*\n\\s*"), " "), Modifier.padding(bottom = 12.dp), style = SafetyType.bodySmall, color = SafetyColor.Grey) }
        Box(Modifier.height(1.dp))
    }
}
