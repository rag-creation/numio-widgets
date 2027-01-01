package com.rr.numio.widgets

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** How long until (or since) the day a countdown is for. */
data class Countdown(
    /** Whole days: 0 = today, 1 = tomorrow, below 0 = in the past */
    val days: Int,
    /** Minutes until the day begins, rounded up. Only used on the last day. */
    val minutes: Int,
    val title: String,
    /** What to say on the day itself */
    val greeting: String,
    /** Counts up from the day, so there is no last day and no greeting */
    val since: Boolean = false
) {
    val isToday get() = days == 0 && !since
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
        days < 0 || since -> "since $title"
        else -> "to $title"
    }

    companion object {
        /** Always the next celebration, so the widget never gets old */
        const val NEXT = "next"
        const val NEW_YEAR = "newyear"
        const val CHRISTMAS = "christmas"
        /** All that are not a date */
        val PRESETS = listOf(NEXT, NEW_YEAR, CHRISTMAS)
        const val LONGEST_TITLE = 24

        fun of(look: Look, now: Long = Now.millis(), zone: ZoneId = ZoneId.systemDefault()): Countdown {
            val time = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
            val today = time.toLocalDate()
            val next = if (look.day == NEXT) next(today) else null
            val since = look.since && look.day !in PRESETS
            val day = if (since) (date(look) ?: today).coerceAtMost(today) else next?.day ?: target(look, today)
            val left = ChronoUnit.MILLIS.between(Instant.ofEpochMilli(now), day.atStartOfDay(zone).toInstant())
            val title = next?.name ?: when (look.day) { NEW_YEAR -> "New Year"; CHRISTMAS -> "Christmas"; else -> look.title.trim() }
                .ifEmpty { if (since) day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)) else "" }
            return Countdown(
                days = ChronoUnit.DAYS.between(today, day).toInt(),
                minutes = ((left + 59_999) / 60_000).toInt(),
                title = title,
                greeting = when {
                    look.day == NEW_YEAR || next?.name == "New Year" -> "Happy New Year ${day.year}"
                    next != null -> "Happy ${next.name}"
                    look.day == CHRISTMAS -> "Happy Christmas"
                    else -> title.ifEmpty { "Today is the day" }
                },
                since = since
            )
        }

        private class Celebration(val name: String, val day: LocalDate)

        /** The next one, today included. Only days that can be worked out without the internet. */
        private fun next(today: LocalDate): Celebration = listOf(today.year, today.year + 1).flatMap { year ->
            listOf(
                Celebration("New Year", LocalDate.of(year, 1, 1)),
                Celebration("Valentine's Day", LocalDate.of(year, 2, 14)),
                Celebration("Easter", easter(year)),
                Celebration("Halloween", LocalDate.of(year, 10, 31)),
                Celebration("Christmas", LocalDate.of(year, 12, 25))
            )
        }.first { !it.day.isBefore(today) }

        /** Easter Sunday in the Gregorian calendar, by the method of Meeus, Jones and Butcher. */
        internal fun easter(year: Int): LocalDate {
            val a = year % 19; val b = year / 100; val c = year % 100
            val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
            val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
            val n = h + l - 7 * ((a + 11 * h + 22 * l) / 451) + 114
            return LocalDate.of(year, n / 31, n % 31 + 1)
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
