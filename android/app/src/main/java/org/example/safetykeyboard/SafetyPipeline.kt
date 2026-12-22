package org.example.safetykeyboard

import android.content.Context
import java.io.File

/**
 * message -> clean -> regex gate -> model -> verdict
 *
 * One shared instance serves both the notification listener and the keyboard, so the model is only
 * loaded once. Nothing here writes to disk or to the log.
 */
class SafetyPipeline private constructor(context: Context) {
    private val settings = Settings(context)
    private val preFilter = PreFilter(context.readAsset("prefilter_rules.json"))
    private val classifier: SafetyClassifier =
        LlamaCppClassifier(modelFile(context), context.readAsset("safety.gbnf"))

    // Drafts are checked repeatedly while typing, so remember the last few answers. Memory only.
    private val recent = object : LinkedHashMap<String, Verdict>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Verdict>) = size > 32
    }

    suspend fun check(raw: String, direction: Direction): Verdict {
        val clean = TextNormaliser.clean(raw)
        if (clean.isEmpty()) return Verdict.SAFE
        val hits = preFilter.hits(clean)
        if (hits.isEmpty() && !settings.thorough) return Verdict.SAFE

        val key = "$direction $clean"
        synchronized(recent) { recent[key] }?.let { return it }
        val fromModel = classifier.classify(clean, direction)
        val verdict = fromModel ?: preFilter.fallback(hits)
        // Do not remember rule-based answers: the model may be ready next time.
        if (fromModel != null) synchronized(recent) { recent[key] = verdict }
        return verdict
    }

    companion object {
        @Volatile private var instance: SafetyPipeline? = null

        fun get(context: Context): SafetyPipeline = instance ?: synchronized(this) {
            instance ?: SafetyPipeline(context.applicationContext).also { instance = it }
        }

        /** Private app storage: other apps cannot read or replace the model. */
        fun modelFile(context: Context) = File(context.filesDir, "model.gguf")

        /** Call after installing a new model file. */
        fun reset() = synchronized(this) { instance = null }

        private fun Context.readAsset(name: String): String = assets.open(name).bufferedReader().use { it.readText() }
    }
}
