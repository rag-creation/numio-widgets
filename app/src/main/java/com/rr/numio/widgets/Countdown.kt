package com.rr.numio.widgets

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** How long until (or since) the day a countdown is for. */
data class Countdown(
    /** Whole days: 0 = today, 1 = tomorrow, below 0 = in the past */
    val days: Int,
    /** Minutes until the day begins, rounded up. Only used on the last day. */
    val minutes: Int,
    val title: String,
    /** What to say on the day itself */
    val greeting: String
) {
    val isToday get() = days == 0
    val isLastDay get() = days == 1

    /** The big number: days, then hours and minutes on the last day, then only minutes. */
    val number: String get() = when {
        !isLastDay -> kotlin.math.abs(days).toString()
        minutes >= 60 -> "%d:%02d".format(java.util.Locale.ENGLISH, minutes / 60, minutes % 60)
        else -> minutes.toString()
    }

    /** What the number counts, like "days". */
    val unit: String get() = when {
        !isLastDay -> if (days == -1) "day" else "days"
        minutes >= 60 -> "hours"
        else -> if (minutes == 1) "minute" else "minutes"
    }

    /** What comes after the unit, like "to New Year". */
    val rest: String get() = when {
        title.isBlank() -> if (days < 0) "ago" else "to go"
        days < 0 -> "since $title"
        else -> "to $title"
    }

    companion object {
        const val NEW_YEAR = "newyear"
        const val CHRISTMAS = "christmas"
        const val LONGEST_TITLE = 24

        fun of(look: Look, now: Long = Now.millis(), zone: ZoneId = ZoneId.systemDefault()): Countdown {
            val time = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
            val today = time.toLocalDate()
            val day = target(look, today)
            val left = ChronoUnit.MILLIS.between(Instant.ofEpochMilli(now), day.atStartOfDay(zone).toInstant())
            val title = when (look.day) { NEW_YEAR -> "New Year"; CHRISTMAS -> "Christmas"; else -> look.title.trim() }
            return Countdown(
                days = ChronoUnit.DAYS.between(today, day).toInt(),
                minutes = ((left + 59_999) / 60_000).toInt(),
                title = title,
                greeting = when (look.day) {
                    NEW_YEAR -> "Happy New Year ${day.year}"
                    CHRISTMAS -> "Happy Christmas"
                    else -> title.ifEmpty { "Today is the day" }
                }
            )
        }

        /** The day itself; one that comes every year is the next one, today included. */
        private fun target(look: Look, today: LocalDate): LocalDate {
            val picked = date(look) ?: LocalDate.of(2027, 1, 1)
            if (look.day != NEW_YEAR && look.day != CHRISTMAS && !look.yearly) return picked
            val here = picked.withYear(today.year)
            return if (here.isBefore(today)) picked.withYear(today.year + 1) else here
        }

        /** The picked date, or null if the saved text can't be read. */
        fun date(look: Look): LocalDate? = when (look.day) {
            NEW_YEAR -> LocalDate.of(2027, 1, 1)
            CHRISTMAS -> LocalDate.of(2026, 12, 25)
            else -> runCatching { LocalDate.parse(look.day) }.getOrNull()
        }
    }
}
