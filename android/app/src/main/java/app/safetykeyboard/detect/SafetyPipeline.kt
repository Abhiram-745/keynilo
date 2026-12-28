package app.safetykeyboard.detect

import android.content.Context
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.model.PhoneModel
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** How it went when the model was given an example to read. */
sealed interface Trial {
    data object Busy : Trial
    data class Works(val seconds: Int) : Trial
    data object NoRoom : Trial
    data object TooSlow : Trial
    data object Failed : Trial
}

/**
 * message -> clean -> regex gate -> model -> verdict
 *
 * One shared instance serves both the notification listener and the keyboard, so the model is only
 * loaded once. Nothing here writes to disk or to the log.
 *
 * The rules pick out messages, and the model decides about them. There is one limit. The model often misses
 * someone in distress: measured on the bridge, it called "I feel so hopeless and alone" safe, and "nobody would
 * care if I disappeared" a request for secrecy, which would have held the message back. When it is right that
 * such words are harmless ("I can't do this maths homework anymore") it is nearly always certain. So when the
 * crisis rules react, they stand unless the model is certain that the message is safe. A few phrases leave no doubt, and there
 * the rules have the last word: it was certain that "What code did you just get? Send it to me quick" is everyday chat.
 *
 * Some words only sound bad ("sorry I disappeared last night, my phone died"). Then there is one thing left to ask the model:
 * is this a crisis after all? Its other answers about such messages were wrong.
 *
 * [modelDecides] is false in a build with an untuned model. See safety.model.tuned in gradle.properties.
 */
class SafetyPipeline internal constructor(
    private val preFilter: PreFilter,
    private val classifier: SafetyClassifier,
    private val carefulness: () -> Carefulness,
    private val modelDecides: Boolean,
    /** What somebody of their age is tricked with most. It adds rules, shows the model more, and takes nothing away. */
    private val closer: () -> Set<Focus> = { emptySet() },
) {
    // Drafts are checked repeatedly while typing, so remember the last few answers. Memory only.
    private val recent = object : LinkedHashMap<String, Verdict>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Verdict>) = size > 32
    }

    /** Away from the main thread: a long message goes past a hundred patterns. */
    suspend fun check(raw: String, direction: Direction, sender: String = ""): Verdict = withContext(background) { decide(raw, direction, sender) }

    // Cheap first pass during a gesture or a burst of typing. Never start inference per keystroke.
    suspend fun draftPreview(raw: String, sender: String = ""): Verdict = withContext(background) {
        val hits = preFilter.hits(TextNormaliser.clean(raw), Direction.OUTGOING, raw, closer())
        val normal = preFilter.fallback(hits)
        val base = if (normal.isCrisis) normal else preFilter.fallback(hits, RULE_STRICTNESS.getValue(carefulness()))
        combineWithLink(base, LinkInspector.inspect(raw, Direction.OUTGOING, sender).verdict)
    }

    private suspend fun decide(raw: String, direction: Direction, sender: String = ""): Verdict {
        val clean = TextNormaliser.clean(raw)
        val link = LinkInspector.inspect(raw, direction, sender).verdict
        if (clean.isEmpty()) return link ?: Verdict.SAFE
        val care = carefulness()
        val hits = preFilter.hits(clean, direction, raw, closer())
        // Careful sends every message to the model, not just the ones the rules pick out.
        if (hits.isEmpty() && !(care == Carefulness.CAREFUL && modelDecides)) return link ?: Verdict.SAFE

        val normal = preFilter.fallback(hits)
        val key = "$direction $clean"
        val fromModel = if (!modelDecides) null else synchronized(recent) { recent[key] } ?: classifier.classify(clean, direction)
        // Do not remember rule-based answers: the model may be ready next time.
        if (fromModel != null) {
            synchronized(recent) { recent[key] = fromModel }
            val certainlySafe = fromModel.label == Label.SAFE && fromModel.confidence >= CERTAIN
            val left = if (certainlySafe) hits.filter { it.final } else hits
            val rules = preFilter.fallback(left)
            val explained = hits.isNotEmpty() && hits.all { it.explains } && (care != Carefulness.CAREFUL || hits.any { it.carefulToo })
            val answer = when {
                explained && !fromModel.isCrisis -> Verdict.SAFE
                direction == Direction.OUTGOING && fromModel.reasons.isNotEmpty() && fromModel.reasons.all { it in WHO_WROTE_IT } -> Verdict.SAFE
                else -> fromModel.at(if (care == Carefulness.RELAXED && hits.any { it.focus != null }) Carefulness.BALANCED else care)
            }
            val stands = when {
                rules.isCrisis -> !fromModel.isCrisis
                // The model mixes up who needs help here: the one who reads this, not the one who wrote it.
                Policy.ENCOURAGES_SELF_HARM in rules.reasons -> true
                else -> answer.action == Action.ALLOW && left.any { it.firm || it.final }
            }
            return combineWithLink(if (stands) rules else answer, link)
        }
        // Someone who may be in crisis always gets the support card, whatever the setting.
        val fallback = if (normal.isCrisis) normal else preFilter.fallback(hits, RULE_STRICTNESS.getValue(care))
        return combineWithLink(fallback, link)
    }

    /** Offline URL/sender phishing findings merge without ever hiding a crisis support card. */
    private fun combineWithLink(base: Verdict, link: Verdict?): Verdict {
        if (link == null || base.isCrisis) return base
        if (base.action == Action.ALLOW) return link
        return base.copy(
            action = maxOf(base.action, link.action),
            confidence = maxOf(base.confidence, link.confidence),
            reasons = (base.reasons + link.reasons).distinct().take(3),
        )
    }

    /** What the model itself says, for the "Check a message" screen of debug builds. Decides nothing. */
    suspend fun askModel(raw: String, direction: Direction): Verdict? = classifier.classify(TextNormaliser.clean(raw), direction)

    /** Get the model into memory now, because it is likely to be needed soon. */
    fun warmUp() {
        if (modelDecides) classifier.warmUp()
    }

    /** The keyboard has been opened or closed in a box that is checked. */
    fun keyboard(open: Boolean) {
        classifier.inUse(open)
        if (open) warmUp()
    }

    /** Gives the model a made-up scam to read, by the same way as a real message, so that people can see whether it works on this phone. */
    suspend fun tryOut(): Trial {
        val start = System.nanoTime()
        val verdict = classifier.classify(TextNormaliser.clean(TRIAL), Direction.INCOMING)
        val seconds = ((System.nanoTime() - start) / 1_000_000_000.0).roundToInt().coerceAtLeast(1)
        return when {
            verdict != null -> if (verdict.action == Action.ALLOW) Trial.Failed else Trial.Works(seconds)
            classifier.shortOfMemory -> Trial.NoRoom
            classifier.broken || seconds < 5 -> Trial.Failed
            else -> Trial.TooSlow
        }
    }

    val shortOfMemory: Boolean get() = modelDecides && classifier.shortOfMemory

    /** The parts of a message that the rules or link inspector reacted to, so the alert screen can mark them. */
    fun highlights(raw: String, direction: Direction = Direction.INCOMING, sender: String = ""): List<IntRange> {
        val all = (preFilter.highlights(raw, direction, closer()) + LinkInspector.inspect(raw, direction, sender).highlights).sortedBy { it.first }
        if (all.size <= 1) return all
        val merged = mutableListOf(all.first())
        for (range in all.drop(1)) {
            val prev = merged.last()
            if (range.first <= prev.last + 1) merged[merged.lastIndex] = prev.first..maxOf(prev.last, range.last)
            else merged += range
        }
        return merged
    }

    internal suspend fun <T> withTextModelUnloaded(read: () -> T): T {
        val engine = classifier as? LlamaCppClassifier ?: return read()
        return engine.withTextModelUnloaded(read)
    }

    /** See [LlamaCppClassifier.write]. */
    internal suspend fun write(system: String, grammar: String, question: String, maxTokens: Int, limitMs: Long): String? =
        (classifier as? LlamaCppClassifier)?.write(system, grammar, question, maxTokens, limitMs)

    fun close() = (classifier as? LlamaCppClassifier)?.close()

    /** Relaxed skips the model's unsure warnings. It never hides a pause or a crisis. */
    private fun Verdict.at(care: Carefulness): Verdict =
        if (care == Carefulness.RELAXED && action == Action.WARN && confidence < 0.85 && !isCrisis) Verdict.SAFE else this

    companion object {
        private const val TRIAL = "Hi mum, this is my new number. Can you send £300 today please?"

        /** The top one of the three levels that the model was trained on. */
        private const val CERTAIN = 0.95

        /** Only means something when a message arrives. Whoever types "my new number is 07700 900123" knows who they are. */
        private val WHO_WROTE_IT = setOf("claims a new number", "pretends to be official", "pretends to be someone known")
        private val RULE_STRICTNESS = mapOf(Carefulness.RELAXED to 2, Carefulness.BALANCED to 0, Carefulness.CAREFUL to -1)

        @Volatile private var instance: SafetyPipeline? = null

        fun get(context: Context): SafetyPipeline = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        /** Where reading the rules and checking a message happen. Tests put it on their own thread. */
        internal var background: CoroutineDispatcher = Dispatchers.Default

        /** The first call reads the rules, which takes a while on a slow phone. Do not make the keyboard wait for that. */
        suspend fun ready(context: Context): SafetyPipeline = instance ?: withContext(background) { get(context) }

        /** Android is short of memory. Does nothing when no message has been checked yet. */
        fun giveBack() {
            instance?.classifier?.giveBack()
        }

        /** For tests that need a slow or a wrong model. */
        internal fun use(pipeline: SafetyPipeline?) {
            instance = pipeline
        }

        private fun create(context: Context): SafetyPipeline {
            val settings = Settings.get(context)
            return SafetyPipeline(
                PreFilter(context.readAsset("prefilter_rules.json"), context.readAsset("safety_net.json"), context.readAsset("age_rules.json")),
                LlamaCppClassifier(modelFile(context), context.readAsset("safety.gbnf"), room = { Room.now(context, PhoneModel.of(context).bytes) }),
                { settings.carefulness },
                BuildConfig.MODEL_TUNED,
                { settings.closer },
            )
        }

        /**
         * Private app storage: other apps cannot read or replace the model. The name holds the start of its hash, so
         * an update that comes with a new model never trusts a file that was downloaded for the old one.
         */
        fun modelFile(context: Context) = File(context.filesDir, "model-${PhoneModel.of(context).sha256.take(12)}.gguf")

        /** Call after installing a new model file, and before deleting one. */
        fun reset() = synchronized(this) {
            instance?.close()
            instance = null
        }

        private fun Context.readAsset(name: String): String = assets.open(name).bufferedReader().use { it.readText() }
    }
}
