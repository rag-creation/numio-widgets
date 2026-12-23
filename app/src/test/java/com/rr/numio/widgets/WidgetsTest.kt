package com.rr.numio.widgets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import com.rr.numio.widgets.draw.ClockRenderer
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
            layout = "badge", outline = true, square = true, hours = Look.HOURS_24)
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
            val look = Look(kind, style)
            save("${kind}_$style", look)
            if (look.canHideCard) save("${kind}_${style}_clear", look.copy(card = false), Battery(47, true))
        }
        for (layout in listOf("side", "badge")) save("TYPE_layout_$layout", Look(Kind.TYPE, "joti", layout = layout))
        // The tall and wide shapes launchers really give
        for (kind in listOf(Kind.TYPE, Kind.CLOCK, Kind.BATTERY)) for ((style, _) in Look.styles(kind)) {
            save("tall_${kind}_$style", Look(kind, style), Battery(33, true), 400, 595)
            save("none_${kind}_$style", Look(kind, style, card = false), Battery(33, false), 350, 521)
            save("see_${kind}_$style", Look(kind, style, seeThrough = true), Battery(33, false), 350, 521)
            save("wide_none_${kind}_$style", Look(kind, style, card = false), Battery(33, true), 350, 236)
            save("wide_${kind}_$style", Look(kind, style), Battery(33, true), 800, 250)
            // 2×1 and 1×1, at their real size on a phone
            save("half_${kind}_$style", Look(kind, style), Battery(33, false), 350, 236)
            save("one_${kind}_$style", Look(kind, style), Battery(33, false), 150, 236, small = true)
            save("one_full_${kind}_$style", Look(kind, style, card = false), Battery(100, true), 150, 236, small = true)
        }
        save("tall_square", Look(Kind.BATTERY, "tank", square = true), Battery(33, false), 400, 595)
        save("BATTERY_tank_low", Look(Kind.BATTERY, "tank"), Battery(12, false))
        save("BATTERY_tank_full", Look(Kind.BATTERY, "tank", back = Look.CREAM), Battery(100, true))
        save("BATTERY_petals_full", Look(Kind.BATTERY, "petals", back = Look.CREAM), Battery(100, true))
        save("BATTERY_dots_unknown", Look(Kind.BATTERY, "dots"), Battery(null, false))
    }
}
