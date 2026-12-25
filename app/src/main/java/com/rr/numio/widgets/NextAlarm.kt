package com.rr.numio.widgets

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** The next alarm of the phone's clock app. Android tells every app, no permission needed. */
object NextAlarm {
    private fun info(c: Context) = c.getSystemService(AlarmManager::class.java).nextAlarmClock

    /** When it rings, or null if no alarm is on. */
    fun time(c: Context): Long? = info(c)?.triggerTime?.takeIf { it > Now.millis() }

    /** Today, Tomorrow, Sunday or 12 Jan. */
    fun day(at: Long, now: Calendar = Now.calendar()): String {
        val then = Calendar.getInstance().apply { timeInMillis = at }
        fun noon(c: Calendar) = (c.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 12); clear(Calendar.MINUTE); clear(Calendar.SECOND); clear(Calendar.MILLISECOND) }.timeInMillis
        // Rounded, because a day can have 23 or 25 hours
        return when (val days = Math.round((noon(then) - noon(now)) / 86_400_000.0).toInt()) {
            0 -> "Today"
            1 -> "Tomorrow"
            else -> SimpleDateFormat(if (days in 2..6) "EEEE" else "d MMM", Locale.ENGLISH).format(then.time)
        }
    }

    /** in 7 h 20 min. Empty when it is more than a day away. */
    fun wait(at: Long, now: Long = Now.millis()): String {
        val minutes = (at / Minute.LENGTH - now / Minute.LENGTH).toInt()
        val h = minutes / 60; val m = minutes % 60
        return when {
            minutes < 1 -> "now"
            h >= 24 -> ""
            h == 0 -> "in $m min"
            m == 0 -> "in $h h"
            else -> "in $h h $m min"
        }
    }

    /** Opens the app the alarm is from, or else the phone's clock app. */
    fun open(c: Context): Intent? {
        info(c)?.showIntent?.creatorPackage?.let { Apps.open(c, it) }?.let { return it }
        return c.packageManager.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
            .firstNotNullOfOrNull { Apps.open(c, it.activityInfo.packageName) }
    }
}
