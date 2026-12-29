package app.safetykeyboard.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The privacy policy in the app's own words. Keep it in step with docs/PRIVACY_POLICY.md. */
@Composable
fun AboutPrivacyScreen(modelOffered: Boolean, familiesOffered: Boolean, onBack: () -> Unit, onPolicy: (() -> Unit)? = null, onWrite: () -> Unit = {},
    onLicences: () -> Unit,
) = DetailPage("About your privacy", onBack, "Your messages never leave your phone.") {
    Picture(Actor.Diary, 208.dp)
    Section("What we look at")
    InfoRow(SafetyIcons.Bell, "New message notifications", "From chat and email apps, while “Check notifications” is on. Other apps only if you turn on “Check every app”.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Keyboard, "What you type", "Checked, then forgotten. Password, PIN, search and address boxes are never checked.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Swap, "Websites, if you turn it on", "The address of a link that you tap, and the page that is open in your browser. Checked, then forgotten.")
    Section("What stays on this phone")
    InfoRow(SafetyIcons.Bookmark, "Flagged messages", "Kept for 30 days, encrypted. Delete them under Message checks.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Keyboard, "New words you use", "Only the words, encrypted, and never the message. Clear them under Keyboard.")
    Divider(picture = true)
    InfoRow(SafetyIcons.People, "Your trusted people", "Encrypted. They aren’t told that you added them.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Check, "Daily counts", "How many messages were checked. Not who or what.")
    Section("What we never do")
    InfoRow(SafetyIcons.CloudOff, "Upload your messages", "No server ever gets them. No ads, and no tracking.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Lock, "Tell anyone behind your back", "You choose who to ask, and you press send." + if (familiesOffered) " Guardians only get alerts, or help with settings, if you agree." else "")
    Section("When we go online")
    InfoRow(SafetyIcons.Swap, "For a fresh list of scam websites", "Once a day, while something is being checked. GitHub sees your internet address, but not which websites you open.")
    if (modelOffered || familiesOffered) Divider(picture = true)
    if (modelOffered) InfoRow(SafetyIcons.Download, "To fetch the AI checker or the screenshot reader", "Only when you tap Download. Those websites see your internet address.")
    if (modelOffered && familiesOffered) Divider(picture = true)
    if (familiesOffered) {
        InfoRow(SafetyIcons.Person, "For an account, if you want one", "The app works without one. Clerk keeps your email address, and your name and picture if you came with Google. For people of 13 or older.")
        Divider(picture = true)
        InfoRow(
            SafetyIcons.People, "For a family, if you want one",
            "Supabase keeps your first name, and each alert for 30 days. If guardians help with settings, it keeps five of those too. ${BuildConfig.NTFY_URL.substringAfter("//")} can carry the alerts. An alert is the kind of risk, a name and the time. Google can wake a guardian’s phone, and isn’t told why.",
        )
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
    LinkRow("Ask us about it", BuildConfig.CONTACT_EMAIL, onClick = onWrite)
    Divider()
    LinkRow("Licences", "The open work inside this app", onClick = onLicences)
    Spacer(Modifier.height(8.dp))
    Text("Version ${BuildConfig.VERSION_NAME}", style = SafetyType.bodySmall, color = SafetyColor.Grey)
}

internal class Licence(val name: String, val about: String, val file: String)

internal val licences = listOf(
    Licence("Qwen", "Apache License 2.0, Copyright Alibaba Cloud. The checker, trained further for Keynilo", "apache-2.0.txt"),
    Licence("SmolLM3", "Apache License 2.0, Copyright Hugging Face. The checker on phones with a lot of memory, trained further for Keynilo", "apache-2.0.txt"),
    Licence("SmolVLM 500M Instruct", "Apache License 2.0. Optional screenshot checker", "apache-2.0.txt"),
    Licence("Lottie and Okio", "Apache License 2.0. Play the moving pictures", "apache-2.0.txt"),
    Licence("ZXing", "Apache License 2.0. Offline QR code reader", "apache-2.0.txt"),
    Licence("llama.cpp", "MIT License", "llama.cpp.txt"),
    Licence("Phishing.Database", "MIT License. The list of reported websites", "phishing-database.txt"),
    Licence("Word lists", "SCOWL, and counts from Google Books Ngrams by way of SymSpell, CC BY 3.0", "word-lists.txt"),
    Licence("DM Sans", "SIL Open Font License 1.1", "dm-sans.txt"),
    Licence("Bricolage Grotesque", "SIL Open Font License 1.1", "bricolage-grotesque.txt"),
    Licence("Kotlin, Jetpack Compose and AndroidX", "Apache License 2.0", "apache-2.0.txt"),
    Licence("Firebase Cloud Messaging, UnifiedPush, OkHttp, Retrofit, Gson and Tink", "Apache License 2.0. For families", "apache-2.0.txt"),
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
