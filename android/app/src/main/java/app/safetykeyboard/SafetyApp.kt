package app.safetykeyboard

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import app.safetykeyboard.data.AlertStore
import app.safetykeyboard.data.KeystoreSealer
import app.safetykeyboard.data.OwnWords
import app.safetykeyboard.data.PeopleStore
import app.safetykeyboard.data.Sealer
import app.safetykeyboard.data.Settings
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.data.Vault
import app.safetykeyboard.detect.KnownSites
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.family.Account
import app.safetykeyboard.family.Bell
import app.safetykeyboard.family.ClerkAccount
import app.safetykeyboard.family.Families
import app.safetykeyboard.family.FamilyBackend
import app.safetykeyboard.family.FamilyNotes
import app.safetykeyboard.family.FamilyStore
import app.safetykeyboard.family.FamilyWork
import app.safetykeyboard.family.GooglePush
import app.safetykeyboard.family.GuardianAlerts
import app.safetykeyboard.family.GuardianFeed
import app.safetykeyboard.family.Ntfy
import app.safetykeyboard.family.PhoneStore
import app.safetykeyboard.family.SupabaseBackend
import app.safetykeyboard.family.PhoneDesk
import app.safetykeyboard.insights.Summariser
import app.safetykeyboard.island.Island
import app.safetykeyboard.model.ModelManager
import app.safetykeyboard.vision.VisionManager
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob

/** Everything the screens, the keyboard and the listener share. They all run in one process. */
class Graph(context: Context, sealer: Sealer, account: () -> Account, families: (Account) -> FamilyBackend, bell: () -> Bell) {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val vault = Vault(File(context.filesDir, "vault"), sealer)

    val settings = Settings.get(context)
    val people = PeopleStore(vault, io)
    val alerts = AlertStore(vault, io)
    val words = OwnWords(vault, io)
    val stats = StatsStore(context)
    val island by lazy { Island(context, settings) }
    val model by lazy { ModelManager(context, settings, io) }
    val vision by lazy { VisionManager(context, settings, io) }

    // Families are optional, so nothing here starts by itself. Without one, all that ever happens is a look at an empty file.
    val family = FamilyStore(vault, io)
    val guardianFeed by lazy { GuardianFeed(context, Ntfy(BuildConfig.NTFY_URL), mayShow = { FamilyNotes.heard(context) }) { FamilyNotes.show(context, it) } }
    val families by lazy {
        val me = account()
        Families(me, families(me), family, PhoneStore(vault, io), guardianFeed, bell(), desk = PhoneDesk(context, settings)) { FamilyWork.follow(context, it) }
    }
    val summariser by lazy { Summariser { system, grammar, question, most, limit -> SafetyPipeline.ready(context).write(system, grammar, question, most, limit) } }
    val guardianAlerts = GuardianAlerts({ family.loaded().firstOrNull() }) { kind, at, me -> FamilyWork.raise(context, kind, at, me) }
}

open class SafetyApp : Application(), Configuration.Provider {
    val graph: Graph by lazy { Graph(this, sealer(), ::account, ::familyBackend, ::bell) }

    override fun onCreate() {
        super.onCreate()
        KnownSites.comeFrom(this)
    }

    /** Android's helper for work in the background. It starts when a family first needs it, and not with the app. It numbers its jobs well away from the download's. */
    override val workManagerConfiguration = Configuration.Builder().setJobSchedulerJobIdRange(10_000, 20_000).build()

    /** The model is by far the biggest thing we hold, and the easiest to do without for a while. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Android 10 to 13 also send a first, mild warning, which loading the model can cause by itself.
        @Suppress("DEPRECATION") val mild = level < TRIM_MEMORY_RUNNING_LOW
        if (!mild && level != TRIM_MEMORY_UI_HIDDEN) SafetyPipeline.giveBack()   // that one only says that our screen was left
    }

    /** Tests replace this, because the Keystore only exists on a real phone. */
    protected open fun sealer(): Sealer = KeystoreSealer()

    /** And these three, so that no test needs an account or a server. */
    protected open fun account(): Account = ClerkAccount(this, BuildConfig.CLERK_KEY)
    protected open fun bell(): Bell = GooglePush(this)
    protected open fun familyBackend(account: Account): FamilyBackend = SupabaseBackend(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY, token = account::token)
}

val Context.graph: Graph get() = (applicationContext as SafetyApp).graph
