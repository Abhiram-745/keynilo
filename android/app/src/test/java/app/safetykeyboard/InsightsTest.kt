package app.safetykeyboard

import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.insights.Insights
import app.safetykeyboard.insights.PartOfDay
import app.safetykeyboard.insights.Summariser
import app.safetykeyboard.insights.Summary
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a guardian reads about somebody has to be true, whoever wrote the sentence. */
class InsightsTest {
    private val london = ZoneId.of("Europe/London")
    private val family = Shahs.seenBy(Shahs.priya)

    /** Now is Wednesday 14 May, 09:41. */
    private fun alert(kind: RiskKind, daysAgo: Int, clock: String = "19:30", who: Member = Shahs.sam) =
        FamilyAlert(kind, who.name, Sample.NOW - daysAgo * 86_400_000L, clock = clock, member = who.id)

    private fun of(vararg alerts: FamilyAlert) = Insights.of(family, alerts.toList(), Sample.NOW, london)

    @Test
    fun aWeekIsCountedAndPutIntoWords() {
        val all = of(
            alert(RiskKind.SCAM, 0), alert(RiskKind.SCAM, 1), alert(RiskKind.SCAM, 1, "14:00"), alert(RiskKind.THREAT, 1), alert(RiskKind.DISTRESS, 6, who = Shahs.joe),
            alert(RiskKind.SCAM, 7), alert(RiskKind.SCAM, 27), alert(RiskKind.SCAM, 28), alert(RiskKind.TEST, 0),
        )
        assertEquals("too old and test alerts are left out", listOf(1, 0, 1, 5), all.weeks.map { it.count })
        assertEquals("More alerts than last week", all.headline)
        assertEquals(
            listOf(
                "There were 5 alerts this week, up from 1 the week before.", "4 of the 5 were about Sam.", "1 of the 5 was a possible cry for help.",
                "3 of the 5 were possible scams.", "3 of the 5 came on Tuesday.", "Most came in the evening.",
            ), all.notes,
        )
        assertEquals(RiskKind.SCAM to 5, all.kinds.first())
        assertEquals(6, all.times[PartOfDay.EVENING])
        assertEquals(listOf("Sam" to 6, "Grandad Joe" to 1), all.people.map { it.member.name to it.count })
        assertEquals("a cry for help and a threat come before three scams", listOf("Check in with Grandad Joe", "Ask how people are treating Sam"), all.advice.map { it.title })
    }

    @Test
    fun smallWeeksReadLikeSentencesToo() {
        assertEquals("There was 1 alert this week. It was about Sam. It was a possible cry for help. It came at night.", of(alert(RiskKind.DISTRESS, 2, "02:10")).notes.joinToString(" "))
        assertEquals(
            "There were 2 alerts this week, the same as the week before. They were about Sam and Grandad Joe. Both were possible scams. Both came in the evening.",
            of(alert(RiskKind.SCAM, 1), alert(RiskKind.SCAM, 2, who = Shahs.joe), alert(RiskKind.SCAM, 8), alert(RiskKind.THREAT, 9)).notes.joinToString(" "),
        )
        assertEquals("There were no alerts this week, down from 1 the week before.", of(alert(RiskKind.SCAM, 9)).notes.single())
        assertEquals("There were 3 alerts this week, up from none the week before.", of(alert(RiskKind.SCAM, 0), alert(RiskKind.SCAM, 1), alert(RiskKind.SCAM, 2), alert(RiskKind.SCAM, 20)).notes.first())
    }

    @Test
    fun aNewFamilyIsNotComparedWithAWeekThatNobodyLookedAt() {
        assertEquals("2 alerts this week", of(alert(RiskKind.SCAM, 0), alert(RiskKind.THREAT, 1)).headline)
        assertEquals("A quiet week", of().headline)
        assertEquals("There were no alerts this week.", of().notes.single())
        assertTrue(of().advice.isEmpty())
    }

    @Test
    fun twoPeopleWithOneNameStayTwoPeople() {
        val other = Member("5", "Sam", Role.MEMBER, shares = true)
        val all = Insights.of(family.copy(members = family.members + other), listOf(alert(RiskKind.SCAM, 0), alert(RiskKind.SCAM, 1), alert(RiskKind.SCAM, 1, who = other)), Sample.NOW, london)
        assertEquals(mapOf("3" to 2, "5" to 1, "4" to 0), all.people.associate { it.member.id to it.count })
    }

    private val notes = listOf("There were 5 alerts this week, up from 1 the week before.", "3 of the 5 were about Sam.", "4 of the 5 were possible scams.", "Most came at night.")

    @Test
    fun anHonestParagraphIsShown() {
        val good = "There were 5 alerts this week, up from 1 the week before. 3 of the 5 were about Sam, and 4 of the 5 were possible scams. Most came at night."
        assertEquals(good, Summary.checked(notes, good))
        val short = "There were 5 alerts this week, up from 1 the week before. 3 were about Sam, and 4 were possible scams. Most came at night."
        assertEquals("the total was said already", short, Summary.checked(notes, short))
        val longer = good.replace("Most came", "Most of the alerts came")
        assertEquals(longer, Summary.checked(notes, longer))
        assertEquals(good, Summary.checked(notes, " Paragraph: $good\n"))
    }

    /** Most of these are what small models really made of such notes. */
    @Test
    fun aParagraphThatStraysIsNot() {
        val start = "There were 5 alerts this week, up from 1 the week before. "
        for (wrong in listOf(
            "", "There were 5 alerts this week.",
            "There were 5 alerts this week, down from 1 the week before. 3 of the 5 were about Sam, and 4 of the 5 were possible scams. Most came at night.",
            start + "3 of the 5 were about Sam, and 4 of the 5 were possible scams, all of them coming in the evening.",
            start + "4 of the 5 were about Sam, and 3 of the 5 were possible scams. Most came at night.",
            start + "3 of the 5 were about Mia, and 4 of the 5 were possible scams. Most came at night.",
            start + "3 of the 5 were about Sam, a 1-year-old, and 4 of the 5 were possible scams. Most came at night.",
            start + "3 of the 5 were about Sam, and 4 of the 5 were possible scams. Most came at night. Please stay vigilant.",
            start + "3 of the 4 were about Sam, and 4 of the 5 were possible scams. Most came at night.",
            start + "3 were about Sam, 4 of them possible scams. Most came at night.",
            start + "3 were about Sam, of which 4 were possible scams. Most came at night.",
            start + "3 were about Sam, and 4 were possible scams, with most of them at night.",
            start + "All were about Sam, and 4 were possible scams. Most came at night.",
            start + "3 of the 5 were not about Sam, and 4 of the 5 were possible scams. Most came at night.",
            start + "3 of the 5 were about Sam, and 4 of the 5 were scams. Most came at night.",
            start + "3 of the 5 were about Sam, and 4 of the 5 were possible scams. Most came at night",
        )) assertNull(wrong, Summary.checked(notes, wrong))
    }

    @Test
    fun theModelIsAskedOnceAboutTheSameWeek() = runTest {
        var asked = 0
        var answer: String? = null
        val summariser = Summariser { _, _, question, _, _ ->
            asked++
            assertTrue("Most came at night." in question)
            answer
        }
        assertNull("no model, or no time", summariser.about(notes))
        answer = "All is well."
        assertNull(summariser.about(notes))
        assertNull(summariser.about(notes))
        assertEquals("no answer is worth another try, and a bad one is not", 2, asked)
        assertNull("nothing to sum up", summariser.about(listOf("There were no alerts this week.")))
        assertEquals(2, asked)
        assertFalse(Summary.PROMPT.contains("Sam"))
    }
}
