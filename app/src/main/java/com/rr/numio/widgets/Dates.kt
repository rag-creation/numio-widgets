package com.rr.numio.widgets

import android.text.format.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The days and months on the widgets, in the phone's language. */
object Dates {
    /**
     * [pattern] is how the date looks in English: "EEE", "EEEE", "MMM", "MMMM", or a day with a month like "d MMM".
     * Each language has its own words for it, its own order, and its own form of the month when that stands alone.
     */
    fun of(pattern: String, at: Date = Now.date(), locale: Locale = Locale.getDefault()): String {
        val own = when {
            locale.language == "en" -> pattern
            pattern == "MMM" || pattern == "MMMM" -> pattern.replace('M', 'L')
            ' ' in pattern -> DateFormat.getBestDateTimePattern(locale, pattern.replace(" ", ""))
            else -> pattern
        }
        // Short names end with a dot in many languages, which only takes room here
        return SimpleDateFormat(own, locale).format(at).replace(DOT, "")
    }

    fun capitals(pattern: String, at: Date = Now.date(), locale: Locale = Locale.getDefault()) = of(pattern, at, locale).uppercase(locale)

    private val DOT = Regex("(?<=\\p{L})\\.")

    /** For letters that were drawn by hand, and go from A to Z only: the phone's language if they are enough for its whole year, or else English. */
    fun plain(): Locale {
        val mine = Locale.getDefault()
        if (mine.language == known?.first?.language) return known!!.second
        val start = 1_767_614_400_000L      // 5 January 2026, a Monday
        val day = 86_400_000L
        val words = (0 until 7).map { capitals("EEEE", Date(start + it * day), mine) } + (0 until 12).map { capitals("d MMMM", Date(start + it * 30 * day), mine) }
        val fits = words.all { s -> s.all { it in 'A'..'Z' || it in '0'..'9' || it == ' ' } }
        return (if (fits) mine else Locale.ENGLISH).also { known = mine to it }
    }

    @Volatile private var known: Pair<Locale, Locale>? = null
}
