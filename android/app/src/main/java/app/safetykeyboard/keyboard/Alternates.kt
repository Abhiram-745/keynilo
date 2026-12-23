package app.safetykeyboard.keyboard

/** What a key offers when it is held down. The first one is chosen by just letting go. */
object Alternates {
    private val all: Map<String, List<String>> = listOf(
        "q 1", "w 2", "e 3 é è ê ë", "r 4", "t 5", "y 6 ÿ", "u 7 ú ù û ü", "i 8 í ì î ï", "o 9 ó ò ô ö ø", "p 0",
        "a @ á à â ä å æ", "s # ß", "d £", "f _", "g &", "h -", "j +", "k (", "l )",
        "z *", "x \"", "c ' ç", "v :", "b ;", "n ! ñ", "m ?",
        ". …", ", ;", "? ¿", "! ¡", "' ’ ‘", "- – —", "\" “ ”", "£ € $ ¥", "( [ {", ") ] }", "/ \\", "0 °", "1 ½ ¼", "3 ¾", "= ≠ ≈", "* •",
    ).associate { line -> line.split(" ").let { it.first() to it.drop(1) } }

    /** For the key as it looks now: a capital letter offers capitals. */
    fun of(face: String): List<String> {
        all[face]?.let { return it }
        val small = all[face.lowercase()] ?: return emptyList()
        return small.map { if (it.uppercase().length == 1) it.uppercase() else it }
    }
}
