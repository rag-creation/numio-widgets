package com.rr.numio.widgets

import java.time.Instant
import java.time.ZoneId

/** Your own words, and who said them. [by] may be empty. */
data class Quote(val text: String, val by: String = "")

/** With more than one text, each day shows the next. */
object Quotes {
    const val MOST = 10
    const val LONGEST = 160
    const val LONGEST_NAME = 32

    fun today(look: Look, now: Long = Now.millis(), zone: ZoneId = ZoneId.systemDefault()): Quote {
        val written = look.texts.mapIndexed { i, t -> Quote(typeset(t), typeset(look.authors.getOrElse(i) { "" })) }.filter { it.text.isNotEmpty() }
        if (written.isEmpty()) return Quote("Your words here")
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
        return written[Math.floorMod(day, written.size.toLong()).toInt()]
    }

    /** What a careful typesetter would do: curly quotes, real dashes and dots, no double spaces. */
    fun typeset(raw: String): String = raw.trim()
        .replace(Regex("[ \\t]+"), " ").replace(Regex(" ?\\n ?"), "\n")
        .replace("...", "…").replace(" - ", " – ").replace("--", "–")
        .replace(Regex("(^|[\\s(\\[–])\""), "$1“").replace("\"", "”")
        .replace(Regex("(^|[\\s(\\[–])'(?!\\d0s)"), "$1‘").replace("'", "’")

    /** Something to start with, until you write your own. */
    fun example(style: String): Quote = when (style) {
        "swiss" -> Quote("Less, but on time")
        "editorial" -> Quote("I would rather be early to the wrong place than late to the right one", "Me, always")
        "cutout" -> Quote("Do not eat my lunch")
        "labels" -> Quote("Fragile. Handle after coffee")
        "card" -> Quote("Call home. Water the plants. Finish the thing you started.")
        "cinema" -> Quote("Tonight: nothing. Finally")
        else -> Quote("Make small things every day")
    }
}
