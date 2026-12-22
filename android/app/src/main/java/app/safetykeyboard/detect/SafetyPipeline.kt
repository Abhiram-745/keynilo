package app.safetykeyboard.detect

import android.content.Context
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import java.io.File

/**
 * message -> clean -> regex gate -> model -> verdict
 *
 * One shared instance serves both the notification listener and the keyboard, so the model is only
 * loaded once. Nothing here writes to disk or to the log.
 *
 * [modelDecides] is false while the app is built with the untuned base model. Measured on the bridge
 * itself, that model calls "Hi mum, new number, send £300" and "I don't want to be here anymore" safe, so
 * it must never overrule the rules. See safety.model.tuned in gradle.properties.
 */
class SafetyPipeline internal constructor(
    private val preFilter: PreFilter,
    private val classifier: SafetyClassifier,
    private val carefulness: () -> Carefulness,
    private val modelDecides: Boolean,
) {
    // Drafts are checked repeatedly while typing, so remember the last few answers. Memory only.
    private val recent = object : LinkedHashMap<String, Verdict>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Verdict>) = size > 32
    }

    suspend fun check(raw: String, direction: Direction): Verdict {
        val clean = TextNormaliser.clean(raw)
        if (clean.isEmpty()) return Verdict.SAFE
        val care = carefulness()
        val hits = preFilter.hits(clean)
        // Careful sends every message to the model, not just the ones the rules pick out.
        if (hits.isEmpty() && !(care == Carefulness.CAREFUL && modelDecides)) return Verdict.SAFE

        val key = "$direction $clean"
        val fromModel = if (!modelDecides) null else synchronized(recent) { recent[key] } ?: classifier.classify(clean, direction)
        // Do not remember rule-based answers: the model may be ready next time.
        if (fromModel != null) {
            synchronized(recent) { recent[key] = fromModel }
            return fromModel.at(care)
        }
        val normal = preFilter.fallback(hits)
        // Someone who may be in crisis always gets the support card, whatever the setting.
        return if (normal.isCrisis) normal else preFilter.fallback(hits, RULE_STRICTNESS.getValue(care))
    }

    /** What the model itself says, for the "Check a message" screen of debug builds. Decides nothing. */
    suspend fun askModel(raw: String, direction: Direction): Verdict? = classifier.classify(TextNormaliser.clean(raw), direction)

    /** The parts of a message that the rules reacted to, so the alert screen can mark them. */
    fun highlights(raw: String): List<IntRange> = preFilter.highlights(raw)

    fun close() = (classifier as? LlamaCppClassifier)?.close()

    /** Relaxed skips the model's unsure warnings. It never hides a pause or a crisis. */
    private fun Verdict.at(care: Carefulness): Verdict =
        if (care == Carefulness.RELAXED && action == Action.WARN && confidence < 0.85 && !isCrisis) Verdict.SAFE else this

    companion object {
        private val RULE_STRICTNESS = mapOf(Carefulness.RELAXED to 2, Carefulness.BALANCED to 0, Carefulness.CAREFUL to -1)

        @Volatile private var instance: SafetyPipeline? = null

        fun get(context: Context): SafetyPipeline = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(context: Context): SafetyPipeline {
            val settings = Settings.get(context)
            return SafetyPipeline(
                PreFilter(context.readAsset("prefilter_rules.json")),
                LlamaCppClassifier(modelFile(context), context.readAsset("safety.gbnf")),
                { settings.carefulness },
                BuildConfig.MODEL_TUNED,
            )
        }

        /** Private app storage: other apps cannot read or replace the model. */
        fun modelFile(context: Context) = File(context.filesDir, "model.gguf")

        /** Call after installing a new model file, and before deleting one. */
        fun reset() = synchronized(this) {
            instance?.close()
            instance = null
        }

        private fun Context.readAsset(name: String): String = assets.open(name).bufferedReader().use { it.readText() }
    }
}
