package com.rr.numio.widgets

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The moon's phase, worked out on the phone from the date and time.
 * Uses the main terms of Jean Meeus, "Astronomical Algorithms" (chapters 47 and 48),
 * good to about an hour, which is far finer than anyone can see.
 */
object Moon {

    /** 0 = new, 0.25 = first quarter, 0.5 = full, 0.75 = last quarter. */
    fun phase(millis: Long): Double {
        val t = (millis / 86_400_000.0 + 2440587.5 - 2451545.0) / 36525.0
        fun rad(deg: Double) = deg % 360.0 * PI / 180.0
        val d = 297.8501921 + 445267.1114034 * t                  // average moon-sun angle
        val dr = rad(d)
        val sun = rad(357.5291092 + 35999.0502909 * t)
        val moon = rad(134.9633964 + 477198.8675055 * t)
        val angle = d + 6.289 * sin(moon) - 2.100 * sin(sun) + 1.274 * sin(2 * dr - moon) +
            0.658 * sin(2 * dr) + 0.214 * sin(2 * moon) + 0.110 * sin(dr)
        return ((angle / 360.0) % 1.0 + 1.0) % 1.0
    }

    /** How much of the disc is lit, 0–100. */
    fun percentLit(phase: Double): Int = ((1 - cos(2 * PI * phase)) * 50).roundToInt()

    fun name(phase: Double): String {
        // The four named moments last about a day and a half on either side
        fun near(p: Double) = kotlin.math.abs(phase - p) < 0.034
        return when {
            near(0.0) || near(1.0) -> "New moon"
            near(0.25) -> "First quarter"
            near(0.5) -> "Full moon"
            near(0.75) -> "Last quarter"
            phase < 0.25 -> "Waxing crescent"
            phase < 0.5 -> "Waxing gibbous"
            phase < 0.75 -> "Waning gibbous"
            else -> "Waning crescent"
        }
    }
}
