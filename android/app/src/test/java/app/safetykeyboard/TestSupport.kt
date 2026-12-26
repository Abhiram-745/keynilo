package app.safetykeyboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Insets
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.Person
import app.safetykeyboard.data.Sealer
import app.safetykeyboard.data.Settings
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.family.Account
import app.safetykeyboard.keyboard.GlidePath
import app.safetykeyboard.keyboard.Keys
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.time.LocalDate
import java.util.Random
import kotlinx.coroutines.Dispatchers
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** How long a test waits for a page before it gives up. Long, because the computer may be busy with other tests. */
const val PATIENCE = 20_000L

/** The same cipher as on the phone, with a key in memory: the Keystore only exists on a real device. */
class MemorySealer(private val key: SecretKeySpec = SecretKeySpec(ByteArray(32).also(SecureRandom()::nextBytes), "AES")) : Sealer {
    override fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun open(sealed: ByteArray): ByteArray {
        if (sealed.size < 12) throw GeneralSecurityException("too short")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 0, 12)) }
        return cipher.doFinal(sealed, 12, sealed.size - 12)
    }
}

/** Set as the application in robolectric.properties. */
class TestApp : SafetyApp() {
    override fun onCreate() {
        SafetyPipeline.background = Dispatchers.Unconfined   // so that a test does not have to guess when a check is ready
        SafetyPipeline.use(null)
        Settings.forgetInstance()   // it is a singleton, and every test gets a new phone
        super.onCreate()
    }

    override fun sealer(): Sealer = MemorySealer()

    val account = FakeAccount()
    val server = FakeBackend()
    val bell = FakeBell()
    override fun bell() = bell
    override fun account() = account
    override fun familyBackend(account: Account) = server
}

/** The people and messages from the design screens. */
object Sample {
    const val NOW = 1_747_212_060_000L   // Wednesday 14 May 2025, 09:41 in London
    const val BANK = "Your bank account is locked. Send us the 6-digit code now or lose your money."
    val bank = Alert(
        "com.whatsapp", "+44 7700 900482", BANK,
        Verdict(Label.FINANCIAL, .95, listOf("asks for password or code", "pressure to act fast"), Action.BLOCK_AND_PAUSE, Source.MODEL),
        NOW - 10 * 60_000, id = "bank",
    )
    val parcel = Alert(
        "com.google.android.apps.messaging", "Parcel Post", "Your parcel is held. Pay £1.99: parcel-fee.example/pay",
        Verdict(Label.FINANCIAL, .9, listOf("payment or login link"), Action.BLOCK_AND_PAUSE, Source.MODEL), NOW - 26 * 3_600_000, id = "parcel",
    )
    val chat = Alert(
        "com.whatsapp", "Year 10 chat", "nobody likes you just leave",
        Verdict(Label.HARASSMENT, .9, listOf("insults or bullying"), Action.WARN, Source.MODEL), NOW - 70 * 3_600_000, id = "chat",
    )
    val alerts = listOf(bank, parcel, chat)
    val people = listOf(
        Person("Mum", "Family", "07700 900123", "1"), Person("Grandad Joe", "Family", "07700 900456", "2"),
        Person("Priya", "Carer", "07700 900789", "3"), Person("Auntie Sarah", "Family", "07700 900321", "4"),
    )
    val week = listOf(48, 51, 29, 24, 45, 47, 42).mapIndexed { i, n -> StatsStore.Day(LocalDate.of(2025, 5, 8).plusDays(i.toLong()), n) }
}

@Composable
fun Frame(larger: Boolean = false, fontScale: Float = 1f, still: Boolean = true, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val context = LocalContext.current
    remember {
        Actor.kept.resize(Actor.entries.size)
        Actor.entries.map { it.load(context) }
    }   // so that a picture of the screen never comes too early
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale), LocalReducedMotion provides still) {
        SafetyTheme(larger, content = content)
    }
}

/** What is on the screen now. The test tools of Compose have captureToImage for this, but it waits for ever without a phone. */
@OptIn(ExperimentalRoborazziApi::class)
fun SemanticsNodeInteraction.picture(): Bitmap {
    val file = File.createTempFile("picture", ".png")
    captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
    return BitmapFactory.decodeFile(file.path).also { file.delete() }
}

/** Scrolls the page until this is well clear of the tab bar, as a finger would. */
fun SemanticsNodeInteraction.scrollClear(rule: ComposeTestRule): SemanticsNodeInteraction = performScrollTo().also {
    rule.onAllNodes(hasScrollAction()).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 260f) }
    rule.waitForIdle()
}

/** The clock at the top and the line at the bottom take 44 and 24 dp in the design frame. */
fun <A : ComponentActivity> AndroidComposeTestRule<*, A>.phoneInsets(top: Int = 44, bottom: Int = 24) = runOnUiThread {
    val d = activity.resources.displayMetrics.density
    val insets = WindowInsets.Builder()
        .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, (top * d).toInt(), 0, 0))
        .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, (bottom * d).toInt()))
        .build()
    fun send(view: View) {
        view.dispatchApplyWindowInsets(insets)
        if (view is ViewGroup) for (i in 0 until view.childCount) send(view.getChildAt(i))
    }
    send(activity.findViewById(android.R.id.content))
}

/** Where the letters are when a key is 100 wide and so [high]. */
fun letterKeys(high: Float = 133f) = FloatArray(52).also {
    listOf("qwertyuiop" to 50f, "asdfghjkl" to 100f, "zxcvbnm" to 200f).forEachIndexed { row, (keys, left) ->
        keys.forEachIndexed { i, letter ->
            it[2 * (letter - 'a')] = left + 100 * i
            it[2 * (letter - 'a') + 1] = (row + .5f) * high
        }
    }
}

/** A finger that slides over the letters of a word and cuts the corners. A [shaky] one misses every letter by about this many keys. */
fun slide(word: String, shaky: Double = 0.0, random: Random = Random(word.hashCode().toLong())): GlidePath {
    val keys = letterKeys()
    fun miss() = (random.nextGaussian() * shaky * 100).toFloat()
    val corners = word.lowercase().filter { it in 'a'..'z' }.map { floatArrayOf(keys[2 * (it - 'a')] + miss(), keys[2 * (it - 'a') + 1] + miss()) }
    val sharp = corners.zipWithNext().flatMap { (a, b) -> (0 until 12).map { i -> FloatArray(2) { a[it] + (b[it] - a[it]) * i / 12 } } } + corners.last()
    val round = sharp.indices.flatMap { i ->
        val near = minOf(3, i, sharp.lastIndex - i).let { sharp.subList(i - it, i + it + 1) }
        listOf(near.map { it[0] }.average().toFloat(), near.map { it[1] }.average().toFloat())
    }
    return GlidePath(round.toFloatArray(), keys, 100f)
}

/** A keyboard that types nowhere. */
object NoKeys : Keys {
    override fun type(text: String) = Unit
    override fun delete() = Unit
    override fun deleteWord() = Unit
    override fun enter() = Unit
    override fun shield() = Unit
    override fun switchKeyboard() = Unit
}
