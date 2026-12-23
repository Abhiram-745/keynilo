package app.safetykeyboard.keyboard

/** What a key offers when it is held down. The first one is chosen by just letting go. */
object Alternates {
    private val all: Map<String, List<String>> = listOf(
        "q 1", "w 2 ŵ", "e 3 é è ê ë ē", "r 4", "t 5 þ", "y 6 ŷ ÿ ý", "u 7 ú ù û ü ū", "i 8 í ì î ï ī", "o 9 ó ò ô ö õ ø œ", "p 0",
        "a @ á à â ä æ ã å", "s # ß š", "d £ ð", "f _", "g &", "h -", "j +", "k (", "l ) ł",
        "z * ž", "x \"", "c ' ç č ć", "v :", "b ;", "n ! ñ ń", "m ?",
        // What people reach for at the end of a sentence, so that the full stop key is enough on its own.
        ". , ? ! … : ; -",
        ", ;", "? ¿", "! ¡", "' ’ ‘", "- – —", "\" “ ”", "£ € $ ¥", "( [ {", ") ] }", "/ \\", "0 °", "1 ½ ¼", "3 ¾", "= ≠ ≈", "* •",
    ).associate { line -> line.split(" ").let { it.first() to it.drop(1) } }

    /** For the key as it looks now: a capital letter offers capitals. */
    fun of(face: String): List<String> {
        all[face]?.let { return it }
        val small = all[face.lowercase()] ?: return emptyList()
        return small.map { if (it.uppercase().length == 1) it.uppercase() else it }
    }
}
