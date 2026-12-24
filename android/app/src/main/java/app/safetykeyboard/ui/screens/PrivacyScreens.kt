package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.ui.art.PrivateMessages
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotImage
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.WholeWords
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The privacy policy in the app's own words. Keep it in step with docs/PRIVACY_POLICY.md. */
@Composable
fun AboutPrivacyScreen(modelOffered: Boolean, familiesOffered: Boolean, onBack: () -> Unit, onPolicy: (() -> Unit)? = null, onWrite: () -> Unit = {},
    privacyKey: @Composable () -> Unit = { SpotImage(Spot.Key, Modifier.fillMaxSize()) },
    onLicences: () -> Unit,
) = DetailPage("About your privacy", onBack) {
    val dark = LocalPalette.current.dark
    val backdrop = if (dark) listOf(Color(0xFF272443), Color(0xFF443976))
        else listOf(Color(0xFFFFF1C9), Color(0xFFFFCA9F))
    Row(
        Modifier.fillMaxWidth().background(Brush.linearGradient(backdrop), SafetyShape.Hero)
            .padding(start = 22.dp, end = 13.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WholeWords(
            "Your messages never leave your phone.", SafetyType.titleLarge,
            if (dark) Color(0xFFFFF4D3) else SafetyColor.Forest, Modifier.weight(1f),
        )
        PrivateMessages(Modifier.size(if (LocalLargerText.current) 82.dp else 114.dp), privacyKey)
    }
    Section("What we look at")
    InfoRow(SafetyIcons.Bell, "New message notifications", "From your chat and email apps, unless you skip some in Settings. Only while “Check notifications” is on. Your other apps only count if you turn on “Check every app”.")
    Divider(picture = true)
    InfoRow(SafetyIcons.Keyboard, "What you type", "Checked while you type, then forgotten, unless you skip the app in Settings. Password, PIN, search and address boxes are never checked.")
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
    if (modelOffered) InfoRow(SafetyIcons.Download, "To fetch the smarter checker or the screenshot reader", "Only when you tap Download. The websites they come from can see your internet address, as any website can.")
    if (modelOffered && familiesOffered) Divider(picture = true)
    if (familiesOffered) InfoRow(
        SafetyIcons.People, "For a family, if you want one",
        "That takes an account with your email address, kept by Clerk. Supabase keeps your first name, and each alert for 30 days. ${BuildConfig.NTFY_URL.substringAfter("//")} can carry the alerts. An alert is the kind of risk, a name and the time. Google can wake a guardian’s phone, and isn’t told why.",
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
    Licence("SmolVLM 500M Instruct", "Apache License 2.0. Optional screenshot checker", "apache-2.0.txt"),
    Licence("ZXing", "Apache License 2.0. Offline QR code reader", "apache-2.0.txt"),
    Licence("llama.cpp", "MIT License", "llama.cpp.txt"),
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
