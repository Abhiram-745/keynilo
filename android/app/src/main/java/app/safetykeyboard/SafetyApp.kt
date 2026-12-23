package app.safetykeyboard

import android.app.Application
import android.content.Context
import app.safetykeyboard.data.AlertStore
import app.safetykeyboard.data.KeystoreSealer
import app.safetykeyboard.data.OwnWords
import app.safetykeyboard.data.PeopleStore
import app.safetykeyboard.data.Sealer
import app.safetykeyboard.data.Settings
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.data.Vault
import app.safetykeyboard.model.ModelManager
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob

/** Everything the screens, the keyboard and the listener share. They all run in one process. */
class Graph(context: Context, sealer: Sealer) {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val vault = Vault(File(context.filesDir, "vault"), sealer)

    val settings = Settings.get(context)
    val people = PeopleStore(vault, io)
    val alerts = AlertStore(vault, io)
    val words = OwnWords(vault, io)
    val stats = StatsStore(context)
    val model by lazy { ModelManager(context, settings, io) }
}

open class SafetyApp : Application() {
    val graph: Graph by lazy { Graph(this, sealer()) }

    /** Tests replace this, because the Keystore only exists on a real phone. */
    protected open fun sealer(): Sealer = KeystoreSealer()
}

val Context.graph: Graph get() = (applicationContext as SafetyApp).graph
