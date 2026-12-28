package app.safetykeyboard.family

import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.Verdict

/**
 * All that a guardian ever learns about a message: which of the first four it was. The server knows the same [id]s and the same
 * words, and takes nothing else (supabase/functions/alert).
 */
enum class RiskKind(val id: String, val title: String) {
    SCAM("scam", "Possible scam message detected"),
    SECRECY("secrecy", "Possible “keep this secret” message detected"),
    THREAT("threat", "Possible threat or bullying in a message"),
    DISTRESS("distress", "Possible cry for help in a message"),

    /** A member trying out whether alerts arrive. No message is ever behind this one. */
    TEST("test", "Test alert. Family alerts are working");

    companion object {
        fun of(id: String?): RiskKind? = entries.firstOrNull { it.id == id }

        /**
         * Null for everything that is not a high risk. Guardians only hear about messages that call for a pause. For scams and
         * secrets that takes the model: the rules alone never do more than warn about those.
         */
        fun of(verdict: Verdict): RiskKind? = when {
            verdict.action != Action.BLOCK_AND_PAUSE -> null
            verdict.isCrisis -> DISTRESS
            verdict.label == Label.HARASSMENT || Policy.BLACKMAIL in verdict.reasons -> THREAT
            verdict.reasons.any { it in Policy.HIDING || it in Policy.TOO_CLOSE } -> SECRECY
            else -> SCAM
        }
    }
}
