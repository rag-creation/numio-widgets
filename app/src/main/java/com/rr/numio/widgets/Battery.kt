package com.rr.numio.widgets

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/** Battery level right now. [percent] is null when the phone doesn't say. */
data class Battery(val percent: Int?, val charging: Boolean) {

    val low get() = percent != null && percent <= 15 && !charging

    fun describe(c: Context) = when {
        percent == null -> c.getString(R.string.say_battery_unknown)
        charging -> c.getString(R.string.say_battery_charging, percent)
        else -> c.getString(R.string.say_battery, percent)
    }

    companion object {
        /** Android keeps the last battery broadcast, so this is a quick look and not polling. */
        fun read(c: Context): Battery = from(
            c.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        )

        fun from(i: Intent?): Battery {
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val percent = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else null
            return Battery(
                percent,
                status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            )
        }
    }
}
