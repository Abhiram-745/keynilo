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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.WholeWords
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The privacy policy in the app's own words. Keep it in step with docs/PRIVACY_POLICY.md. */
@Composable
fun AboutPrivacyScreen(modelOffered: Boolean, familiesOffered: Boolean, onBack: () -> Unit, onPolicy: (() -> Unit)? = null, onWrite: () -> Unit = {}, onLicences: () -> Unit) = DetailPage("About your privacy", onBack) {
    Row(
        Modifier.fillMaxWidth().background(SafetyColor.Hero, SafetyShape.Hero).padding(24.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        WholeWords("Your messages never leave your phone.", SafetyType.titleLarge, SafetyColor.Green, Modifier.weight(1f))
        Mascot(Modifier.width(72.dp))
    }
    Section("What we look at")
    InfoRow(SafetyIcons.Bell, "New message notifications", "Only from the chat apps you picked, and only while “Check notifications” is on.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Keyboard, "What you type in those apps", "Checked while you type, then forgotten. Password boxes are never read.")
    Section("What stays on this phone")
    InfoRow(SafetyIcons.Bookmark, "Flagged messages", "Kept for 30 days, encrypted. You can delete them in Settings.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Keyboard, "New words you use", "Such as names, to suggest them while you type. Only the words, encrypted, and never the message. You can clear them in Settings.")
    Divider(picture = true)
    InfoRow(SafetyIcons.People, "Your trusted people", "Their names and numbers, encrypted. They are not told that you added them.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Check, "Daily counts", "How many messages were checked. Not who or what.")
    Section("What we never do")
    InfoRow(SafetyIcons.CloudOff, "Upload your messages", "No server ever gets them. You need no account, and there are no ads and no tracking.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Lock, "Tell anyone behind your back", "You choose who to ask, and you press send." + if (familiesOffered) " Guardians in a family only get alerts about you if you agree to that." else "")
    if (modelOffered || familiesOffered) Section("When we go online")
    if (modelOffered) InfoRow(SafetyIcons.Download, "To fetch the smarter checker", "Only when you tap Download. The website it comes from can see your internet address, as any website can.")
    if (modelOffered && familiesOffered) Divider(picture = true)
    if (familiesOffered) InfoRow(
        SafetyIcons.People, "For a family, if you want one",
        "That takes an account with your email address, kept by Clerk. Supabase keeps your first name, and each alert for 30 days. ${BuildConfig.NTFY_URL.substringAfter("//")} carries the alerts. An alert is the kind of risk, a name and the time.",
    )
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
    LinkRow("Ask us about it", BuildConfig.CONTACT_EMAIL, onClick = onWrite)
    Divider()
    LinkRow("Licences", "The open work inside this app", onClick = onLicences)
    Spacer(Modifier.height(8.dp))
    Text("Version ${BuildConfig.VERSION_NAME}", style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

internal class Licence(val name: String, val about: String, val file: String)

internal val licences = listOf(
    Licence("Llama 3.2", "Built with Llama. Llama 3.2 is licensed under the Llama 3.2 Community License, Copyright © Meta Platforms, Inc. All Rights Reserved.", "llama-3.2.txt"),
    Licence("llama.cpp", "MIT License", "llama.cpp.txt"),
    Licence("Word lists", "SCOWL, and counts from Google Books Ngrams by way of SymSpell, CC BY 3.0", "word-lists.txt"),
    Licence("DM Sans", "SIL Open Font License 1.1", "dm-sans.txt"),
    Licence("Bricolage Grotesque", "SIL Open Font License 1.1", "bricolage-grotesque.txt"),
    Licence("Kotlin, Jetpack Compose and AndroidX", "Apache License 2.0", "apache-2.0.txt"),
    Licence("UnifiedPush, OkHttp, Retrofit, Gson and Tink", "Apache License 2.0. For families", "apache-2.0.txt"),
    Licence("Clerk and JWTDecode", "MIT License. For families", "clerk.txt"),
    Licence("Protocol Buffers", "BSD 3-Clause License. For families", "protobuf.txt"),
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
