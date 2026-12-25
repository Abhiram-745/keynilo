package app.safetykeyboard.keyboard

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.safetykeyboard.advice.Nudge

enum class Layer { Letters, Symbols, MoreSymbols, Numbers, Emoji }
enum class Shift { Off, Once, Locked }

/** One button on a card. The first one is the calm default, and is drawn strongest. */
class CardAction(val label: String, val run: () -> Unit)

/** A card above the keys. [call] adds the big phone button of the support card. */
class Card(val nudge: Nudge, val actions: List<CardAction>, val call: CardAction? = null)

/** What the keys do. The real keyboard talks to the chat app; the practice screen talks to a pretend one. */
interface Keys {
    fun type(text: String)
    fun delete()
    fun deleteWord()
    fun enter()
    fun shield()
    fun switchKeyboard()

    /** Space acts as soon as it is touched. When it turns out to be held or slid along, this brings back what was there before. */
    fun takeBackSpace() = delete()

    /** One place to the left or to the right, for a finger that slides along the space bar. */
    fun moveCursor(right: Boolean) = Unit

    /** A word in the strip was tapped, or held down. */
    fun pick(suggestion: Suggestion) = Unit
    fun hold(suggestion: Suggestion) = Unit

    /** A finger slid over the letters. The one that it [landed] on has been typed already. */
    fun glide(landed: String, path: GlidePath) = Unit
}

/** Which keys are showing. No Android classes, so the rules of shift and layers can be unit tested. */
@Stable
class KeyboardState {
    var layer by mutableStateOf(Layer.Letters)
        private set
    var shift by mutableStateOf(Shift.Off)
        private set
    var enterLabel by mutableStateOf("return")
    var card by mutableStateOf<Card?>(null)

    /** The strip above the keys. Null in boxes where words are no help, and then there is no strip. */
    var suggestions by mutableStateOf<List<Suggestion>?>(null)

    /** Whether sliding from letter to letter writes a word. */
    var glides by mutableStateOf(false)

    /** A screen reader says this when it changes, because nobody touched the word that was mended. */
    var notice by mutableStateOf("")

    /** The key left of the 0 on the number pad: a point, or a plus for phone numbers. */
    var numberExtra by mutableStateOf(".")
        private set

    /** Where the key next to the shield goes back to: the letters, or the number pad in a number box. */
    var home by mutableStateOf(Layer.Letters)
        private set

    private var lastShiftTap = 0L

    /** Goes up with every key, so that a key which is still held down knows whether it was the last one. */
    var strokes = 0
        private set

    fun struck() {
        strokes++
    }

    fun start(numbers: Boolean, enter: String, extra: String = ".") {
        numberExtra = extra
        home = if (numbers) Layer.Numbers else Layer.Letters
        layer = home
        shift = Shift.Off
        enterLabel = enter
    }

    /** Tap for one capital, tap twice quickly for caps lock, tap again to stop. */
    fun tapShift(now: Long) {
        shift = when {
            shift == Shift.Locked -> Shift.Off
            now - lastShiftTap < DOUBLE_TAP_MS -> Shift.Locked
            shift == Shift.Once -> Shift.Off
            else -> Shift.Once
        }
        lastShiftTap = now
    }

    /** Holding shift: easier than two quick taps, and the only way for people who use a screen reader. */
    fun lockShift() {
        shift = Shift.Locked
    }

    /** Shift was held down while other keys were typed, as on a computer. Letting go ends the capitals. */
    fun releaseShift() {
        shift = Shift.Off
    }

    /** Start of a sentence, as far as the text box can tell. Never undoes caps lock. */
    fun autoCapital(on: Boolean) {
        if (shift != Shift.Locked && layer == Layer.Letters) shift = if (on) Shift.Once else Shift.Off
    }

    fun toggleSymbols() {
        layer = if (layer == home) Layer.Symbols else home
    }

    fun toggleMoreSymbols() {
        layer = if (layer == Layer.Symbols) Layer.MoreSymbols else Layer.Symbols
    }

    fun openEmoji() {
        layer = Layer.Emoji
    }

    /** The text that a letter key gives right now. */
    fun face(key: String): String = if (layer == Layer.Letters && shift != Shift.Off) key.uppercase() else key

    /** Call after a key has been typed. One capital is used up, and a space or an apostrophe leaves the symbols. */
    fun typed(text: String) {
        if (shift == Shift.Once) shift = Shift.Off
        if ((layer == Layer.Symbols || layer == Layer.MoreSymbols) && (text == " " || text == "'")) layer = home
    }

    val rows: List<List<String>>
        get() = when (layer) {
            Layer.Letters, Layer.Emoji -> LETTERS
            Layer.Symbols -> SYMBOLS
            Layer.MoreSymbols -> MORE_SYMBOLS
            Layer.Numbers -> NUMBERS
        }

    /** What a screen reader says when the keys turn into other keys. */
    val pageName: String
        get() = when (layer) {
            Layer.Letters -> "Letters"
            Layer.Symbols -> "Symbols"
            Layer.MoreSymbols -> "More symbols"
            Layer.Emoji -> "Emoji"
            Layer.Numbers -> "Numbers"
        }

    /** The slim row above the keys. */
    val extras: List<String>
        get() = when (layer) {
            Layer.Letters, Layer.Emoji -> PUNCTUATION
            Layer.Symbols -> SIGNS
            Layer.MoreSymbols -> MORE_SIGNS
            Layer.Numbers -> NUMBER_SIGNS
        }

    companion object {
        private const val DOUBLE_TAP_MS = 350L
        private fun keys(vararg rows: String) = rows.map { it.split(" ") }
        val LETTERS = keys("q w e r t y u i o p", "a s d f g h j k l", "z x c v b n m")
        val SYMBOLS = keys("1 2 3 4 5 6 7 8 9 0", "- / : ; ( ) £ & @ \"", ". , ? ! ' # %")
        val MORE_SYMBOLS = keys("[ ] { } # % ^ * + =", "_ \\ | ~ < > € $ ¥ •", ". , ? ! ' ° §")
        val NUMBERS = keys("1 2 3", "4 5 6", "7 8 9")
        val PUNCTUATION = ". , ? ! ' - \" @".split(" ")
        val SIGNS = "+ = * _ € $ ~ …".split(" ")
        val MORE_SIGNS = "© ® ™ ½ ¼ ¾ ✓ →".split(" ")
        val NUMBER_SIGNS = "- * / # ( ) , :".split(" ")
        internal val EVERY_SIGN: List<String> get() = ((SYMBOLS + MORE_SYMBOLS).flatten() + PUNCTUATION + SIGNS + MORE_SIGNS + NUMBER_SIGNS).distinct()

        /** What two quick spaces mean: a full stop, if there is a word before them. */
        fun isDoubleSpace(before: CharSequence?): Boolean =
            before != null && before.length >= 2 && before.last() == ' ' && before[before.length - 2].isLetterOrDigit()
    }
}
