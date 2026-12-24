package com.rr.numio.widgets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import com.rr.numio.widgets.draw.ClockRenderer
import com.rr.numio.widgets.draw.DayRenderer
import com.rr.numio.widgets.draw.MoonRenderer
import com.rr.numio.widgets.draw.Words
import com.rr.numio.widgets.ui.parseHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WidgetsTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun looksSurviveSaving() {
        val look = Look(Kind.TYPE, "tall", first = 0xFF123456.toInt(), second = -1, back = 5, card = false, seeThrough = true,
            layout = "badge", outline = true, shape = Look.SHAPE_LEAF, south = true, moonName = false, glow = true, cool = true, hours = Look.HOURS_24)
        assertEquals(look, Look.fromJson(look.toJson()))
        assertNull(Look.fromJson("rubbish"))
        assertNull(Look.fromJson(null))
        // A design that no longer exists falls back instead of crashing
        assertEquals("sketch", Look.fromJson("""{"kind":"POSTER","style":"gone"}""")?.style)
    }

    @Test fun eachWidgetKeepsItsOwnLook() {
        val a = Look(Kind.POSTER, "bloom"); val b = Look(Kind.POSTER, "sadhya")
        LookStore.save(context, 1, a); LookStore.save(context, 2, b)
        LookStore.save(context, 1, a.copy(first = 7))
        assertEquals(b, LookStore.get(context, 2))
        // New ids that overlap the old ones must not mix the looks up
        LookStore.move(context, intArrayOf(1, 2), intArrayOf(2, 3))
        assertNull(LookStore.get(context, 1))
        assertEquals("bloom", LookStore.get(context, 2)?.style)
        assertEquals("sadhya", LookStore.get(context, 3)?.style)
        LookStore.remove(context, intArrayOf(2))
        assertNull(LookStore.get(context, 2))
    }

    @Test fun batteryLevel() {
        fun i(level: Int, scale: Int, status: Int) = Intent().putExtra(BatteryManager.EXTRA_LEVEL, level)
            .putExtra(BatteryManager.EXTRA_SCALE, scale).putExtra(BatteryManager.EXTRA_STATUS, status)
        assertEquals(Battery(50, true), Battery.from(i(100, 200, BatteryManager.BATTERY_STATUS_CHARGING)))
        assertTrue(Battery.from(i(15, 100, BatteryManager.BATTERY_STATUS_DISCHARGING)).low)
        assertEquals(Battery(null, false), Battery.from(null))
    }

    @Test fun timeInWords() {
        assertEquals(listOf("forty", "seven"), Words.number(47))
        assertEquals(listOf("o'clock"), Words.minutes(0))
        assertEquals(listOf("oh five"), Words.minutes(5))
        for (n in 0..99) assertTrue(Words.number(n).all { it.isNotBlank() })
    }

    /** Every minute of the day must draw, in both clock styles and all sizes. */
    @Test fun clocksDrawAllDay() {
        val day = Calendar.getInstance()
        for ((style, _) in Look.styles(Kind.CLOCK)) for (hours in listOf(Look.HOURS_12, Look.HOURS_24)) {
            for (m in 0 until 24 * 60 step 37) {
                day.set(2026, 8, 30, m / 60, m % 60)
                ClockRenderer.render(context, 60, 90, Look(Kind.CLOCK, style, hours = hours), m % 2 == 0, day)
            }
        }
    }

    /** The widest and trickiest times, to look at. */
    @Test fun drawTrickyTimes() {
        val out = File("build/previews").apply { mkdirs() }
        val at = Calendar.getInstance()
        for ((style, _) in Look.styles(Kind.CLOCK)) for ((h, m) in listOf(22 to 57, 7 to 0, 12 to 8)) {
            at.set(2026, 8, 30, h, m)
            val hours = if (h == 22) Look.HOURS_24 else Look.HOURS_12
            val back = if (h == 7) Look.CREAM else Look.DARK
            val pic = ClockRenderer.render(context, 350, 521, Look(Kind.CLOCK, style, first = if (h == 7) 0xFF4C7DFF.toInt() else Look.AMBER, back = back, hours = hours), false, at)
            val square = ClockRenderer.render(context, 300, 300, Look(Kind.CLOCK, style, hours = hours), false, at)
            File(out, "tricky_${style}_${h}_square.png").outputStream().use { square.compress(Bitmap.CompressFormat.PNG, 100, it) }
            File(out, "tricky_${style}_$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun moonMatchesKnownDates() {
        fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) = java.time.LocalDateTime.of(y, mo, d, h, mi)
            .toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
        // New moons at solar eclipses, full moons at lunar eclipses, times in UTC
        for (t in listOf(at(2024, 4, 8, 18, 21), at(2026, 8, 12, 17, 37), at(2017, 8, 21, 18, 30))) {
            val p = Moon.phase(t)
            assertTrue("new moon, was $p", minOf(p, 1 - p) < 0.003)
            assertEquals("New moon", Moon.name(p))
        }
        for (t in listOf(at(2023, 10, 28, 20, 24), at(2025, 3, 14, 6, 55), at(2025, 9, 7, 18, 9))) {
            val p = Moon.phase(t)
            assertTrue("full moon, was $p", kotlin.math.abs(p - 0.5) < 0.003)
            assertEquals(100, Moon.percentLit(p))
        }
        assertEquals("Waxing crescent", Moon.name(Moon.phase(at(2024, 4, 12, 18, 0))))
    }

    @Test fun oldSquareSettingStillWorks() {
        assertEquals(Look.SHAPE_SQUARE, Look.fromJson("""{"kind":"TYPE","style":"tall","square":true}""")?.shape)
        // A flower can't hold the tank, so it is drawn as a normal card
        assertEquals(Look.SHAPE_FILL, Look(Kind.BATTERY, "tank", shape = Look.SHAPE_FLOWER).drawnShape)
    }

    /** Every phase, and the garden through a leap year, must draw. */
    @Test fun drawMoonAndGardenThroughTime() {
        val out = File("build/previews").apply { mkdirs() }
        for ((style, _) in Look.styles(Kind.MOON)) for (d in 0 until 30 step 3) {
            val pic = MoonRenderer.render(context, 200, 200, Look.default(Kind.MOON, style), false, 1723053600000L + d * 86_400_000L)
            File(out, "phase_${style}_${10 + d}.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // Straight on a wallpaper, with and without glow and name
        val sky = Look(Kind.MOON, "photo", card = false, glow = true, cool = true, moonName = false)
        for ((name, look) in listOf("sky" to sky, "warm" to sky.copy(cool = false), "named" to sky.copy(moonName = true),
            "plain" to sky.copy(glow = false), "drawn" to sky.copy(style = "drawn"), "dots" to sky.copy(style = "dots")))
            for (d in listOf(4, 8, 15, 22)) for ((w, h) in listOf(350 to 521, 350 to 236)) {
                val pic = MoonRenderer.render(context, w, h, look, false, 1723053600000L + (d - 4) * 86_400_000L)
                File(out, "glow_${name}_${h}_${10 + d}.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
                // The light must fade out before the edge, or the widget would look like a box
                if (h == 521) for (y in 0 until h step 5)
                    assertTrue("$name reaches the edge", (pic.getPixel(0, y) ushr 24) < 8 && (pic.getPixel(w - 1, y) ushr 24) < 8)
            }
        val day = Calendar.getInstance()
        for (n in listOf(1, 8, 180, 365, 366)) {
            day.set(2028, 0, 1, 12, 0); day.set(Calendar.DAY_OF_YEAR, n)
            val pic = DayRenderer.render(context, 200, 200, Look.default(Kind.YEAR), false, day)
            File(out, "phase_year_${1000 + n}.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun wakesJustBeforeEachMinute() {
        val m = 1_000_000L * Minute.LENGTH
        // In the middle of a minute: two seconds before the next one
        assertEquals(m + 58_000, Minute.wakeAt(m + 20_000, null))
        // Woken early: prepare the coming minute and wake again for the one after
        assertEquals(m + 60_000, Minute.soon(m + 58_010))
        assertEquals(m + 118_000, Minute.wakeAt(m + 58_010, m + 60_000))
        // Woken late, or by unlocking the phone: just draw now
        assertNull(Minute.soon(m + 300))
        assertNull(Minute.soon(m + 30_000))
        assertEquals(m + 58_000, Minute.wakeAt(m + 300, null))
        // A widget saved in the last second must not miss the change
        assertEquals(m + 60_000, Minute.wakeAt(m + 59_500, null))
        // Whatever happens, the next wake-up is in the future and never skips a minute
        for (s in 0 until 60_000 step 137) {
            val now = m + s
            assertTrue(Minute.wakeAt(now, null) in (now + 1)..(m + 60_000))
            Minute.soon(now)?.let { assertTrue(Minute.wakeAt(now, it) in (it + 1)..(it + Minute.LENGTH)) }
        }
    }

    @Test fun drawsTheMinuteItIsToldTo() {
        val look = Look(Kind.TYPE, "tall", hours = Look.HOURS_24)
        val t = 1_798_000_020_000L
        fun at(time: Long) = Now.at(time) { WidgetUpdater.render(context, look, 200, 200) }
        assertTrue(at(t).sameAs(at(t + 1_000)))
        assertFalse(at(t).sameAs(at(t + Minute.LENGTH)))
        // and is back to the real time afterwards
        assertTrue(kotlin.math.abs(Now.millis() - System.currentTimeMillis()) < 1_000)
    }

    @Test fun colourCodes() {
        assertEquals(0xFFFFC21A.toInt(), parseHex("#ffc21a"))
        assertNull(parseHex("FFC21"))
        assertNull(parseHex("-12345"))
    }

    @Test fun neverAsksForInternet() {
        val asked = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toList()
        assertFalse(asked.contains(Manifest.permission.INTERNET))
        assertFalse(asked.contains(Manifest.permission.ACCESS_NETWORK_STATE))
    }

    /** Draws every design into app/build/previews, to look at after a build. */
    @Test fun drawEveryDesign() {
        val out = File("build/previews").apply { mkdirs() }
        fun save(name: String, look: Look, b: Battery = Battery(73, false), w: Int = if (look.kind == Kind.POSTER) 800 else 400, h: Int = 400, small: Boolean = false) {
            val picture = WidgetUpdater.render(context, look, w, h, small, b)
            val page = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(page).apply { drawColor(0xFF4A5A5E.toInt()); drawBitmap(picture, 0f, 0f, null) }
            // Something was really drawn, not only the empty page
            val seen = HashSet<Int>()
            for (x in 0 until w step 3) for (y in 0 until h step 3) seen += page.getPixel(x, y)
            assertTrue("$name looks empty", seen.size > 2)
            File(out, "$name.png").outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        for (kind in Kind.entries) for ((style, _) in Look.styles(kind)) {
            val look = Look.default(kind, style)
            val pick = WidgetUpdater.render(context, look, 300, 300, battery = Battery(73, false))
            File(out, "pick_${kind}_$style.png").outputStream().use { pick.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (look.canSeeThrough) for ((shape, _) in look.shapes.drop(2)) save("shape_${shape}_${kind}_$style", look.copy(shape = shape))
            save("${kind}_$style", look)
            if (look.canHideCard) save("${kind}_${style}_clear", look.copy(card = false), Battery(47, true))
        }
        for (layout in listOf("side", "badge")) save("TYPE_layout_$layout", Look(Kind.TYPE, "joti", layout = layout))
        // The tall and wide shapes launchers really give
        for (kind in Kind.entries - Kind.POSTER) for ((style, _) in Look.styles(kind)) {
            save("tall_${kind}_$style", Look.default(kind, style), Battery(33, true), 400, 595)
            save("none_${kind}_$style", Look.default(kind, style).copy(card = false), Battery(33, false), 350, 521)
            save("see_${kind}_$style", Look.default(kind, style).copy(seeThrough = true), Battery(33, false), 350, 521)
            save("wide_none_${kind}_$style", Look.default(kind, style).copy(card = false), Battery(33, true), 350, 236)
            save("wide_${kind}_$style", Look.default(kind, style), Battery(33, true), 800, 250)
            // 2×1 and 1×1, at their real size on a phone
            save("half_${kind}_$style", Look.default(kind, style), Battery(33, false), 350, 236)
            save("one_${kind}_$style", Look.default(kind, style), Battery(33, false), 150, 236, small = true)
            save("one_full_${kind}_$style", Look.default(kind, style).copy(card = false), Battery(100, true), 150, 236, small = true)
        }
        save("tall_square", Look(Kind.BATTERY, "tank", shape = Look.SHAPE_SQUARE), Battery(33, false), 400, 595)
        // The clock and its reflection, to lay over a wallpaper
        for (font in listOf("pixel", "choko", "tall", "serif")) for (layout in listOf("stacked", "water")) {
            val pic = WidgetUpdater.render(context, Look(Kind.TYPE, font, first = 0xFFC0392B.toInt(), second = -1, card = false, layout = layout), 540, 520)
            File(out, "water_${font}_$layout.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        save("water_wide", Look(Kind.TYPE, "pixel", layout = "water"), w = 700, h = 300)
        save("BATTERY_tank_low", Look(Kind.BATTERY, "tank"), Battery(12, false))
        save("BATTERY_tank_full", Look(Kind.BATTERY, "tank", back = Look.CREAM), Battery(100, true))
        save("BATTERY_petals_full", Look(Kind.BATTERY, "petals", back = Look.CREAM), Battery(100, true))
        save("BATTERY_dots_unknown", Look(Kind.BATTERY, "dots"), Battery(null, false))
    }
}
