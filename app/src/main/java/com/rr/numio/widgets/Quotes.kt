package com.rr.numio.widgets

import java.time.Instant
import java.time.ZoneId

/** Your own words. With more than one text, each day shows the next. */
object Quotes {
    const val MOST = 10
    const val LONGEST = 140

    fun today(texts: List<String>, now: Long = Now.millis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val written = texts.map { it.trim() }.filter { it.isNotEmpty() }
        if (written.isEmpty()) return "Your words here"
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
        return written[Math.floorMod(day, written.size.toLong()).toInt()]
    }

    /** Something to start with, until you write your own. */
    fun example(style: String): String = when (style) {
        "neon" -> "Follow the moon"
        "cinema" -> "Tonight: chai and rain"
        "ransom" -> "Do not touch my chai"
        "lorry" -> "Go slow, someone waits at home"
        "note" -> "Call Amma today"
        else -> "Make small things every day"
    }
}
