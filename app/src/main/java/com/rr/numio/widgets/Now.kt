package com.rr.numio.widgets

import java.util.Calendar
import java.util.Date

/**
 * The time the widgets show. Normally that is the phone's time, but the next minute is drawn
 * a moment early, so the drawing thread can be told to work as if it were already that minute.
 */
object Now {
    private val pretend = ThreadLocal<Long>()

    fun millis(): Long = pretend.get() ?: System.currentTimeMillis()
    fun calendar(): Calendar = Calendar.getInstance().apply { timeInMillis = millis() }
    fun date() = Date(millis())

    /** Runs [block] on this thread as if it were [time]. Other threads are not affected. */
    fun <T> at(time: Long, block: () -> T): T {
        pretend.set(time)
        try {
            return block()
        } finally {
            pretend.remove()
        }
    }
}

/** When to wake up for the next minute. */
object Minute {
    const val LENGTH = 60_000L

    /** Wake this long before the minute changes, to have the new pictures ready in time. */
    const val EARLY = 2_000L

    fun next(now: Long): Long = (now / LENGTH + 1) * LENGTH

    /** The minute being prepared for, if [now] is in the last moments before it. */
    fun soon(now: Long): Long? = next(now).takeIf { it - now <= EARLY + 500 }

    /** The time for the next wake-up, always in the future. */
    fun wakeAt(now: Long, preparing: Long?): Long = when {
        // Already getting the coming minute ready: wake for the one after it
        preparing != null -> preparing + LENGTH - EARLY
        next(now) - EARLY > now + 100 -> next(now) - EARLY
        // Too late to be early (just edited a widget, say): be there at the change itself
        else -> next(now)
    }
}
