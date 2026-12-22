package org.example.safetykeyboard

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** The full-screen version of the pause screen, opened by tapping our warning notification. */
class PauseActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = intent.getStringExtra(EXTRA_APP).orEmpty()
        val risk = RiskStore.get(app) ?: return finish()   // already handled, or more than half an hour old
        val link = risk.link

        val view = PauseView(
            context = this,
            advice = Advice.forIncoming(risk.verdict),
            verdict = risk.verdict,
            trustedNumber = Settings(this).trustedNumber,
            linkCheck = if (UrlChecker.AVAILABLE && link != null) ({ checkLink(link) }) else null,
            choices = listOf(
                PauseChoice("Close", afterCountdown = false) { finish() },
                PauseChoice("I checked. It's fine", afterCountdown = true) {
                    RiskStore.clear(app)
                    finish()
                },
            ),
        )
        view.fitsSystemWindows = true
        setContentView(view)
    }

    private fun checkLink(link: String) {
        scope.launch {
            val answer = when (UrlChecker.isDangerous(link)) {
                true -> "Google lists this link as dangerous. Do not open it."
                false -> "Not on Google's list. That does not prove it is safe: new scam links appear every hour."
                null -> "Could not check the link right now."
            }
            Toast.makeText(this@PauseActivity, answer, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_APP = "app"
    }
}
