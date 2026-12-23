package app.safetykeyboard

import app.safetykeyboard.data.OwnWords
import app.safetykeyboard.keyboard.Suggester
import app.safetykeyboard.keyboard.Suggestion
import app.safetykeyboard.keyboard.WordList
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The judgement behind the strip above the keys, with the real word list. No phone and no model needed. */
class SuggesterTest {
    private val folder = File("src/main/assets/words")
    private val list = WordList.read { File(folder, it).inputStream() }
    private val own = mutableMapOf<String, OwnWords.Word>()
    private val words = Suggester(list) { own }

    private fun offers(before: String) = words.suggest(before, Suggester.startsSentence(before)).map { it.word }

    @Test
    fun offersTheRestOfTheWordAndTheNextOne() {
        assertEquals("tomorrow", offers("see you tomor").first())
        assertEquals("morning", offers("Good m").first())
        assertEquals("way", offers("I'm on my ").first())
        assertEquals("birthday", offers("happy ").first())
        assertEquals("a new sentence starts with a capital", listOf("I", "Hi", "Thanks"), offers("Ok. "))
        assertEquals("Hello", offers("Hell").first())
        assertTrue(offers("GOOD MOR").contains("MORNING"))
        assertTrue("and so is what everybody says", "it's" in offers("I think it") && "that's" in offers("I think that"))
        assertTrue("British spelling is offered", "colour" in offers("my favourite colou"))
        assertFalse("and the American one is left alone, not offered", "color" in offers("my favourite colo"))
        assertNull(words.fix("color", false))
    }

    @Test
    fun staysOutOfAddressesTagsAndNumbers() {
        for (text in listOf("www.goo", "@mu", "#hel", "mum@", "4t", "£5", "a1", "hello.")) assertEquals(text, emptyList<String>(), offers(text))
    }

    @Test
    fun mendsCommonSlips() {
        val slips = """teh the|adn and|hte the|yuo you|jsut just|thnaks thanks|pleasw please|tomorroe tomorrow|tommorow tomorrow|becuse because|
            peopel people|somthing something|everone everyone|goign going|hoem home|schol school|frined friend|birthdya birthday|dinenr dinner|
            mornign morning|agian again|alwyas always|realy really|knwo know|wnat want|abotu about|moeny money|mesage message|acount account|
            passwrod password|didnt didn't|wasnt wasn't|youre you're|theyre they're|shouldnt shouldn't|im I'm|dont don't|cant can't|i I|
            hopsital hospital|appointmnet appointment|monday Monday|london London|togehter together|alot a lot|seperate separate|recieve receive|
            langauge language|adress address|bussiness business|thats that's|hes he's|shes she's|theres there's|wheres where's|theyll they'll"""
        val wrong = slips.split("|").map { it.trim().split(" ", limit = 2) }.filter { (typed, meant) -> words.fix(typed, false) != meant }
        assertEquals("not mended", emptyList<List<String>>(), wrong.map { it + words.fix(it[0], false) })
        assertEquals("capitals are kept", "Thanks", words.fix("Thnaks", true))
    }

    /** Changing a word that was right is worse than missing a slip. Names, slang, dialect, and things that are on purpose. */
    @Test
    fun leavesNamesAndSlangAlone() {
        val fine = """Aoife Niamh Siobhan Priya Zainab Oluwaseun Kwame Agnieszka Jaya Tariq Llanelli Loughborough Milngavie Kirkcaldy
            lol omg ngl tbh wyd hbu ikr rizz sus bestie delulu skibidi gyatt bruv innit mandem wagwan bare peng dunno gonna wanna lemme
            summat owt nowt mardy cwtch dreich wee aye bairn dinnae cannae telly brekkie cuppa chippy yeah nah yep hiya xx xxx haha hahaha
            sooo pleaaase nooo hmm sertraline citalopram metformin ramipril ibuprofen vlog repost discord whatsapp tiktok roblox fortnite
            fuck shit crap bloody arse kms sh ed od""".split(Regex("\\s+"))
        val changed = fine.mapNotNull { w -> words.fix(w, true)?.let { "$w > $it" } }.filterNot { it.lowercase().split(" > ").toSet().size == 1 }
        assertEquals(emptyList<String>(), changed)
        assertNull("a name in the middle of a sentence", words.fix("Corry", false))
        assertNull("shouting", words.fix("TEH", false))
        assertNull("a possessive", words.fix("grandad's", false))
    }

    /** The strip must never be the one to bring these up. */
    @Test
    fun neverOffersRudeOrDarkWords() {
        val banned = Regex("^(fuck|shit|cunt|bitch|wank|nigg|suicid|rape|kill|murder|porn|nude|cocaine|heroins?$|hang$|noose)", RegexOption.IGNORE_CASE)
        val all = File(folder, "words.txt").readLines().filter { !it.endsWith("!") }.map { it.substringBefore(' ') } + File(folder, "next.txt").readLines().flatMap { it.split(' ').drop(1) }
        assertEquals(emptyList<String>(), all.filter { banned.containsMatchIn(it) })
        for (start in listOf("fuc", "shi", "suici", "kil", "I want to ", "I want to k", "going to h")) for (word in offers(start)) assertFalse("$start$word", banned.containsMatchIn(word))
    }

    @Test
    fun learntWordsAreOfferedAndLeftAlone() {
        assertTrue(words.canLearn("Zebedee-less".substringBefore('-') + "x"))
        assertFalse("a code", words.canLearn("a48213"))
        assertFalse("known already", words.canLearn("hello"))
        assertFalse("a slip that we mend", words.canLearn("alot"))
        assertFalse("a letter", words.canLearn("x"))
        own["florbina"] = OwnWords.Word("Florbina", 2)
        assertEquals(Suggestion("Florbina", Suggestion.Kind.Own), words.suggest("hi flor", false).first { it.kind == Suggestion.Kind.Own })
        own["teh"] = OwnWords.Word("teh", 2)
        assertNull("Teh is a surname and a drink", words.fix("teh", false))
    }

    @Test
    fun saysWhatSpaceWillDo() {
        val offered = words.suggest("I like teh", false)
        assertEquals(listOf(Suggestion("teh", Suggestion.Kind.Typed), Suggestion("the", Suggestion.Kind.Fix)), offered.take(2))
        assertTrue("not when the person has said no", words.suggest("I like teh", false, kept = setOf("teh")).none { it.kind == Suggestion.Kind.Fix })
        assertTrue("not when it is switched off", words.suggest("I like teh", false, fixes = false).none { it.kind == Suggestion.Kind.Fix })
    }

    @Test
    fun knowsWhereAWordCanStart() {
        for (text in listOf("", "hello ", "\n", "(", "“", "a \"", "\"", "she said \"", "#", "@", "and/", "well-", "Tom'")) assertTrue(text, Suggester.startsHere(text))
        for (text in listOf("hello", "5", ".", "ok!", "a \"word\"", ")", "ok -", "😂", "10%", "well…")) assertFalse(text, Suggester.startsHere(text))
    }

    @Test
    fun theListIsSortedAndSmall() {
        val keys = File(folder, "words.txt").readLines().map { it.substringBefore(' ').lowercase() }
        assertEquals(keys.sorted(), keys)
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(folder.listFiles()!!.sumOf { it.length() } < 800_000)
        // Every word can be found again, also the first and the last.
        for (w in listOf(keys.first(), keys.last(), keys[keys.size / 2])) assertTrue(w, words.knows(w))
        assertFalse(words.knows("zzzz"))
    }
}
