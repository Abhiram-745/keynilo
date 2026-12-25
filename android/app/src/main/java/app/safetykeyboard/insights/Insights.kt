package app.safetykeyboard.insights

import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** A quarter of the day. [say] is how it goes on after "Most came". */
enum class PartOfDay(val title: String, val hours: String, val say: String) {
    MORNING("Morning", "6 am to noon", "in the morning"), AFTERNOON("Afternoon", "Noon to 6 pm", "in the afternoon"),
    EVENING("Evening", "6 pm to midnight", "in the evening"), NIGHT("Night", "Midnight to 6 am", "at night");

    companion object {
        fun at(hour: Int): PartOfDay = when (hour) {
            in 6..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..23 -> EVENING
            else -> NIGHT
        }
    }
}

/** Seven days, up to and including [last]. */
data class Week(val last: LocalDate, val count: Int)

/** One member, over the four weeks. [most] is the kind that came up most often, if one did. */
data class PersonInsight(val member: Member, val count: Int, val thisWeek: Int, val most: RiskKind?)

/**
 * What the alerts of a family show when they are put side by side. A guardian's phone works it out from the alerts that it has
 * already, so there is nothing in here that the guardian was not told before. It is counting and nothing else: small AI models
 * get that wrong (docs/INSIGHTS.md).
 */
data class Insights(
    /** Four weeks, oldest first. The last one ends today. */
    val weeks: List<Week>,
    /** Most frequent first. */
    val kinds: List<Pair<RiskKind, Int>>,
    val times: Map<PartOfDay, Int>,
    val people: List<PersonInsight>,
    /** True sentences about the last seven days, for people to read and for the AI to put into one paragraph. */
    val notes: List<String>,
    val advice: List<Suggestion>,
    /** False until there is an alert from before this week. Before that, "more than last week" would mean nothing. */
    val comparable: Boolean,
) {
    val total: Int get() = weeks.sumOf { it.count }
    val thisWeek: Int get() = weeks.last().count
    val weekBefore: Int get() = weeks[weeks.size - 2].count

    val headline: String get() = when {
        thisWeek == 0 -> "A quiet week"
        !comparable -> if (thisWeek == 1) "1 alert this week" else "$thisWeek alerts this week"
        thisWeek > weekBefore -> "More alerts than last week"
        thisWeek < weekBefore -> "Fewer alerts than last week"
        else -> "Much like last week"
    }

    companion object {
        const val WEEKS = 4

        fun of(family: Family, alerts: List<FamilyAlert>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Insights {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            fun day(alert: FamilyAlert) = Instant.ofEpochMilli(alert.at).atZone(zone).toLocalDate()

            /** 0 for this week, 1 for the one before. The clock of another phone may be a little fast, so tomorrow counts as today. */
            fun weeksAgo(alert: FamilyAlert) = (ChronoUnit.DAYS.between(day(alert), today).coerceAtLeast(0) / 7).toInt()

            // A test is not a risk.
            val real = alerts.filter { it.kind != RiskKind.TEST && weeksAgo(it) < WEEKS }
            val week = real.filter { weeksAgo(it) == 0 }
            val weeks = (WEEKS - 1 downTo 0).map { ago -> Week(today.minusDays(7L * ago), real.count { weeksAgo(it) == ago }) }
            val comparable = real.any { weeksAgo(it) > 0 }
            return Insights(
                weeks,
                counted(real.map { it.kind }),
                PartOfDay.entries.associateWith { part -> real.count { partOfDay(it, zone) == part } },
                family.members.filter { it.role == Role.MEMBER }.map { member ->
                    val theirs = real.filter { it.isAbout(member) }
                    PersonInsight(member, theirs.size, theirs.count { weeksAgo(it) == 0 }, top(theirs.map { it.kind })?.first)
                }.sortedByDescending { it.count },
                notes(week, weeks[WEEKS - 2].count, comparable, zone, ::day),
                Suggestion.about(week.ifEmpty { real }),
                comparable,
            )
        }

        /** Older answers of the server have no id. */
        private fun FamilyAlert.isAbout(of: Member) = if (member != null) member == of.id else name == of.name

        /** As it was on the phone of the member, who may be in another country. */
        private fun partOfDay(alert: FamilyAlert, zone: ZoneId) =
            PartOfDay.at(alert.clock?.substringBefore(':')?.toIntOrNull() ?: Instant.ofEpochMilli(alert.at).atZone(zone).hour)

        private fun <T> counted(all: List<T>): List<Pair<T, Int>> = all.groupingBy { it }.eachCount().toList().sortedByDescending { it.second }

        /** The most frequent one, if it stands out. */
        private fun <T> top(all: List<T>): Pair<T, Int>? = counted(all).let { c -> c.firstOrNull()?.takeIf { c.size == 1 || it.second > c[1].second } }

        private fun notes(week: List<FamilyAlert>, before: Int, comparable: Boolean, zone: ZoneId, day: (FamilyAlert) -> LocalDate): List<String> {
            val n = week.size
            val change = when {
                !comparable -> ""
                n > before -> ", up from ${if (before == 0) "none" else "$before"} the week before"
                n < before -> ", down from $before the week before"
                else -> ", the same as the week before"
            }
            if (n == 0) return listOf("There were no alerts this week$change.")
            if (n == 1) {
                val one = week.single()
                return listOf("There was 1 alert this week$change.", "It was about ${one.name}.", "It was ${one.kind.one()}.", "It came ${partOfDay(one, zone).say}.")
            }

            /** "All 3", "Both", "4 of the 6". */
            fun share(k: Int) = if (k < n) "$k of the $n" else if (n == 2) "Both" else "All $n"
            fun were(k: Int) = if (k == 1) "was" else "were"
            return buildList {
                add("There were $n alerts this week$change.")
                val people = counted(week.map { it.name })
                val leading = top(week.map { it.name })
                if (leading != null) add("${share(leading.second)} ${were(leading.second)} about ${leading.first}.")
                else if (people.size == 2) add("They were about ${people[0].first} and ${people[1].first}.")
                // A cry for help is always mentioned, however many scams there were.
                val cries = week.count { it.kind == RiskKind.DISTRESS }
                val most = top(week.map { it.kind })
                if (cries > 0) add("${share(cries)} ${were(cries)} ${if (cries == 1) RiskKind.DISTRESS.one() else RiskKind.DISTRESS.many()}.")
                if (most != null && most.first != RiskKind.DISTRESS && most.second > 1) add("${share(most.second)} ${were(most.second)} ${most.first.many()}.")
                val busiest = top(week.map(day))
                if (n > 3 && busiest != null && busiest.second < n && busiest.second * 2 >= n) add("${share(busiest.second)} came on ${busiest.first.dayOfWeek.name()}.")
                val time = top(week.map { partOfDay(it, zone) })
                if (time != null && time.second == n) add("${share(n)} came ${time.first.say}.")
                else if (time != null && time.second * 2 > n) add("Most came ${time.first.say}.")
            }
        }

        private fun DayOfWeek.name() = getDisplayName(TextStyle.FULL, Locale.UK)
    }
}

/** "a possible scam". */
private fun RiskKind.one(): String = when (this) {
    RiskKind.SCAM -> "a possible scam"
    RiskKind.SECRECY -> "a possible request to keep a secret"
    RiskKind.THREAT -> "a possible threat or bullying"
    RiskKind.DISTRESS -> "a possible cry for help"
    RiskKind.TEST -> "a test"
}

/** "possible scams". */
private fun RiskKind.many(): String = when (this) {
    RiskKind.SCAM -> "possible scams"
    RiskKind.SECRECY -> "possible requests to keep a secret"
    RiskKind.THREAT -> "possible threats or bullying"
    RiskKind.DISTRESS -> "possible cries for help"
    RiskKind.TEST -> "tests"
}

/** Something a guardian can do. People wrote these words, and never the AI. */
data class Suggestion(val kind: RiskKind, val title: String, val text: String) {
    companion object {
        /** Two at most. A cry for help comes first and a threat second, also when there was only one. Then whatever came most. */
        fun about(alerts: List<FamilyAlert>): List<Suggestion> = alerts.groupBy { it.kind }.toList()
            .sortedWith(compareBy<Pair<RiskKind, List<FamilyAlert>>> { listOf(RiskKind.DISTRESS, RiskKind.THREAT).indexOf(it.first).takeIf { i -> i >= 0 } ?: 2 }.thenByDescending { it.second.size })
            .take(2).map { (kind, theirs) -> about(kind, theirs.map { it.name }.distinct().singleOrNull()) }

        /** [name] is null when it is about more than one person. */
        private fun about(kind: RiskKind, name: String?): Suggestion {
            return when (kind) {
                RiskKind.DISTRESS -> Suggestion(
                    kind, "Check in ${if (name != null) "with $name" else "soon"}",
                    "A message sounded like a cry for help. It may have come from a friend. Ask how things are, and listen first. If someone is in danger, call 999.",
                )
                RiskKind.THREAT -> Suggestion(
                    kind, "Ask how people are treating ${name ?: "them"}",
                    "Let them tell you in their own time. If it is bullying or a threat, keep the messages and don’t reply. In danger, call 999.",
                )
                RiskKind.SECRECY -> Suggestion(
                    kind, "Talk about secrets",
                    "Say that no secret is too bad to tell you, and that nobody will be in trouble. Being asked to hide a chat is a common trick.",
                )
                else -> Suggestion(
                    kind, "Agree on a family rule",
                    "Before anybody pays or shares a code, they call the person or the bank on a number they already have. Real ones don’t mind waiting.",
                )
            }
        }
    }
}
