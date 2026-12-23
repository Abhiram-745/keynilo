package app.safetykeyboard.keyboard

import android.view.View
import android.view.accessibility.AccessibilityEvent
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeProviderCompat
import java.text.Normalizer

/** What a screen reader says for a key. Left to themselves, some stay silent for a dot, or say "e" for "é" and "E". */
object Spoken {
    private val signs: Map<String, String> = listOf(
        ". full stop", ", comma", "? question mark", "! exclamation mark", "' apostrophe", "\" quotation mark", "- hyphen", "@ at",
        ": colon", "; semicolon", "/ slash", "\\ backslash", "( opening bracket", ") closing bracket", "& and", "# hash", "% per cent",
        "+ plus", "= equals", "* star", "_ underscore", "~ tilde", "… dots", "| vertical bar", "^ caret", "< less than", "> greater than",
        "[ opening square bracket", "] closing square bracket", "{ opening curly bracket", "} closing curly bracket",
        "£ pound", "€ euro", "$ dollar", "¥ yen", "° degrees", "• bullet", "– dash", "— long dash", "‘ opening quote", "’ closing quote",
        "“ opening double quote", "” closing double quote", "¿ upside down question mark", "¡ upside down exclamation mark",
        "≠ not equal", "≈ about equal", "½ one half", "¼ one quarter", "¾ three quarters", "© copyright", "® registered", "™ trademark",
        "§ section", "✓ tick", "→ arrow", "æ a e together", "œ o e together", "ø o with a slash", "ß sharp s", "ł l with a slash", "ð eth", "þ thorn",
    ).associate { it.substringBefore(' ') to it.substringAfter(' ') }

    private val marks = mapOf(
        '\u0300' to "grave", '\u0301' to "acute", '\u0302' to "circumflex", '\u0303' to "tilde", '\u0304' to "long",
        '\u0308' to "with two dots", '\u030A' to "with a ring", '\u030C' to "with a hook", '\u0327' to "cedilla",
    )

    fun of(face: String): String {
        if (face.length != 1) return face
        val c = face[0]
        if (c.isUpperCase()) return "Capital " + of(face.lowercase()).let { if (it.length == 1) it.uppercase() else it }
        signs[face]?.let { return it.replaceFirstChar(Char::uppercase).takeUnless { c.isLetter() } ?: it }
        val parts = Normalizer.normalize(face, Normalizer.Form.NFD)
        return if (parts.length == 2) "${parts[0]} ${marks[parts[1]] ?: return face}" else face
    }

    /** Put on everything that only types, so not on Send or on the buttons of a card. */
    const val KEY = "key"

    /**
     * Compose cannot say "this is a key of a keyboard", so this adds it to what Compose tells Android. With that, TalkBack
     * types when the finger lifts, the way blind people type on every other keyboard, instead of asking for a double tap.
     */
    fun markKeys(compose: View) {
        val own = ViewCompat.getAccessibilityDelegate(compose) ?: return
        if (own is Marker) return
        ViewCompat.setAccessibilityDelegate(compose, Marker(own))
    }

    private class Marker(private val own: AccessibilityDelegateCompat) : AccessibilityDelegateCompat() {
        private var provider: AccessibilityNodeProviderCompat? = null

        override fun getAccessibilityNodeProvider(host: View): AccessibilityNodeProviderCompat? =
            provider ?: own.getAccessibilityNodeProvider(host)?.let(::Provider)?.also { provider = it }

        override fun onInitializeAccessibilityEvent(host: View, event: AccessibilityEvent) = own.onInitializeAccessibilityEvent(host, event)
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) = own.onInitializeAccessibilityNodeInfo(host, info)
    }

    private class Provider(private val own: AccessibilityNodeProviderCompat) : AccessibilityNodeProviderCompat() {
        private fun mark(info: AccessibilityNodeInfoCompat?) = info?.apply { if (viewIdResourceName == KEY) isTextEntryKey = true }

        override fun createAccessibilityNodeInfo(id: Int) = mark(own.createAccessibilityNodeInfo(id))
        override fun findFocus(focus: Int) = mark(own.findFocus(focus))
        override fun findAccessibilityNodeInfosByText(text: String, id: Int) = own.findAccessibilityNodeInfosByText(text, id)?.onEach(::mark)
        override fun performAction(id: Int, action: Int, arguments: android.os.Bundle?) = own.performAction(id, action, arguments)
        override fun addExtraDataToAccessibilityNodeInfo(id: Int, info: AccessibilityNodeInfoCompat, key: String, arguments: android.os.Bundle?) =
            own.addExtraDataToAccessibilityNodeInfo(id, info, key, arguments)
    }
}
