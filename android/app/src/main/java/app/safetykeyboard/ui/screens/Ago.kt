package app.safetykeyboard.ui.screens

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** "Just now", "10 min", "3 hr", "Yesterday", "Sunday", "12 May". */
fun ago(time: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
    val minutes = (now - time) / 60_000
    val then: LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(then, Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min"
        days < 1 -> "${minutes / 60} hr"
        days == 1L -> "Yesterday"
        days < 7 -> then.format(DateTimeFormatter.ofPattern("EEEE", Locale.UK))
        else -> then.format(DateTimeFormatter.ofPattern("d MMM", Locale.UK))
    }
}
