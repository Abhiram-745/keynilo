package app.safetykeyboard.insights

/**
 * Turns the notes of [Insights] into one paragraph, with the AI model that is on this phone already. No message goes in, because
 * a guardian's phone has none, and nothing leaves the phone.
 *
 * A model of this size makes things up when it may write what it likes: "Mia, a 1-year-old", or "decreased by 1" for four that
 * became one. So it only gets to put true sentences into better words, and [holds] looks at every word of the result.
 */
object Summary {
    /** Examples, because that is what small models learn from. They keep the order of the notes, and [holds] insists on that. */
    const val PROMPT = """Rewrite the notes as one short, warm paragraph for a parent or carer. Keep every fact exactly as it is, in the same order. Add nothing: no guesses, no advice, no new names or numbers.

Notes: There were 5 alerts this week, down from 8 the week before. 3 of the 5 were about Ben. All 5 were possible scams. Most came in the morning.
Paragraph: There were 5 alerts this week, down from 8 the week before. 3 of the 5 were about Ben, and all 5 were possible scams. Most came in the morning.

Notes: There was 1 alert this week, up from none the week before. It was about Asha. It was a possible threat or bullying. It came in the evening.
Paragraph: There was 1 alert this week, up from none the week before. It was about Asha, it was a possible threat or bullying, and it came in the evening."""

    /**
     * One line that starts as the notes do. The smallest models would answer with JSON otherwise, because that is what they learned for
     * the checks. Which words are fine is for [holds] to say, since the names differ in every family.
     */
    const val GRAMMAR = "root ::= \"There \" [^\\n{}]+"

    const val MAX_TOKENS = 160

    fun question(notes: List<String>) = "Notes: ${notes.joinToString(" ")}\nParagraph:"

    /** What the model wrote if every word of it holds, or else null. */
    fun checked(notes: List<String>, answer: String?): String? =
        answer?.trim()?.removePrefix("Paragraph:")?.removePrefix("Notes:")?.trim()?.takeIf { holds(notes.joinToString(" "), it) }

    /**
     * The numbers, names, kinds, days and times are the same ones in the same order, so none has been swapped, dropped or added.
     * Every other word is either in the notes or one of a few that only join things up, so there is no room for a guess.
     */
    internal fun holds(notes: String, answer: String): Boolean {
        // "There were 9 alerts. 5 of the 9 were about Sam" may lose its second 9, and no other number.
        val total = Regex("""\d+""").find(notes)?.value
        fun short(text: String) = if (total == null) text else text.replace(" of the $total ", " ")
        val said = words(short(answer))
        val given = words(short(notes))
        return answer.endsWith('.') && said.all { it in given || it in JOINING } && said.filter { it !in SMALL } == given.filter { it !in SMALL }
    }

    private fun words(text: String) = Regex("""[\p{L}\p{M}\p{N}]+""").findAll(text.lowercase()).map { it.value }.toList()

    /** Not "which" or "them": "5 were about Sam, 4 of them scams" says something else than "4 of the 6 were scams". */
    private val JOINING = setOf("and", "with", "also", "while", "coming", "being", "of", "the")

    /** Words that may come and go. All others in the notes say something. */
    private val SMALL = JOINING + setOf("there", "were", "was", "it", "they", "the", "a", "of", "in", "at", "on", "came", "about", "alert", "alerts")
}

/** Asks the model for the paragraph. Only the memory of the app keeps it, so it is gone when the app is, or when the notes change. */
class Summariser(private val write: suspend (system: String, grammar: String, question: String, maxTokens: Int, limitMs: Long) -> String?) {
    private var last: Pair<List<String>, String?>? = null

    /** What it said about these notes before. */
    fun known(notes: List<String>): String? = last?.takeIf { it.first == notes }?.second

    /** Null when there is no model or no time, or when it did not stick to the facts. The page then shows the notes themselves. */
    suspend fun about(notes: List<String>): String? {
        if (notes.size < 2) return null   // a week without alerts needs no AI
        last?.takeIf { it.first == notes }?.let { return it.second }
        val answer = write(Summary.PROMPT, Summary.GRAMMAR, Summary.question(notes), Summary.MAX_TOKENS, LIMIT_MS) ?: return null
        // It always says the same about the same notes, so a refused answer is remembered as well.
        return Summary.checked(notes, answer).also { last = notes to it }
    }

    private companion object {
        /** Loading takes a while on an older phone. Nobody has to wait: the notes can be read from the start. */
        const val LIMIT_MS = 60_000L
    }
}
