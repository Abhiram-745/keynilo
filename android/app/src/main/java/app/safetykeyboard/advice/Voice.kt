package app.safetykeyboard.advice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Reads our own words out, with the voice of the phone. Only a voice that works without the internet is used, and a message is
 * never given to it. Starts with the first tap.
 */
class Voice(private val context: Context, private val onMissing: () -> Unit) {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var next: String? = null

    /** A second tap while it is talking makes it stop. */
    fun read(text: String) {
        val talking = engine
        when {
            talking == null -> {
                next = text
                engine = TextToSpeech(context.applicationContext, ::started)
            }
            !ready -> next = text
            talking.isSpeaking -> talking.stop()
            else -> say(talking, text)
        }
    }

    private fun started(status: Int) {
        val talking = engine ?: return   // the page was closed in the meantime
        val voice = if (status != TextToSpeech.SUCCESS) null else try {
            talking.voices.orEmpty().filter { it.locale.language == Locale.ENGLISH.language && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                .maxByOrNull { (if (it.locale.country == Locale.UK.country) 1000 else 0) + it.quality }
        } catch (_: RuntimeException) {
            null   // some engines fail inside this list
        }
        if (voice == null) {
            stop()
            onMissing()
            return
        }
        talking.voice = voice
        talking.setSpeechRate(SLOWER)
        ready = true
        next?.let { say(talking, it) }
        next = null
    }

    private fun say(talking: TextToSpeech, text: String) = talking.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alert")

    fun stop() {
        engine?.shutdown()
        engine = null
        ready = false
        next = null
    }

    private companion object {
        const val SLOWER = .9f
    }
}
