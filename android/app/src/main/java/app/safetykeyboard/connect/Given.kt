package app.safetykeyboard.connect

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import app.safetykeyboard.detect.Direction

/** What somebody handed over to be checked. Other apps can send these too, so take nothing for granted. */
sealed interface Given {
    data class Words(val text: String, val direction: Direction = Direction.INCOMING) : Given
    data class Picture(val uri: Uri) : Given

    /** There was nothing to check. [secret] when the copied words are a password, which we leave alone. */
    data class Nothing(val secret: Boolean = false) : Given

    companion object {
        const val MOST = 2_000

        /** From the menu over selected text, or from Share. */
        fun from(intent: Intent): Given = when (intent.action) {
            // Words that can still be changed are most likely a reply that somebody is writing.
            Intent.ACTION_PROCESS_TEXT -> words(
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT),
                if (intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)) Direction.INCOMING else Direction.OUTGOING,
            )
            Intent.ACTION_SEND -> {
                val picture = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (intent.type?.startsWith("image/") == true && picture?.scheme == "content") Picture(picture)
                else words(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
            }
            else -> Nothing()
        }

        /** The clipboard. The only place that reads it, and only after a tap on something that says so. */
        fun copied(context: Context): Given {
            val board = context.getSystemService(ClipboardManager::class.java)
            val about = board.primaryClipDescription ?: return Nothing()
            if (about.extras?.getBoolean(SENSITIVE) == true) return Nothing(secret = true)
            val item = board.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return Nothing()
            val picture = item.uri
            return if (picture?.scheme == "content" && about.hasMimeType("image/*")) Picture(picture) else words(item.text)
        }

        private fun words(text: CharSequence?, direction: Direction = Direction.INCOMING): Given =
            text?.toString()?.take(MOST)?.takeIf { it.isNotBlank() }?.let { Words(it, direction) } ?: Nothing()

        /** Password managers have used this name since before Android 13 gave it a constant. */
        private const val SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}
