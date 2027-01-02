package com.rr.numio.widgets

import androidx.activity.compose.setContent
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
import org.junit.Assert.assertNotEquals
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
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WidgetsTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun looksSurviveSaving() {
        val look = Look(Kind.TYPE, "tall", first = 0xFF123456.toInt(), second = -1, back = 5, card = false, seeThrough = true,
            layout = "badge", outline = true, shape = Look.SHAPE_LEAF, south = true, moonName = false, glow = true, cool = true, apps = listOf("a.b", "c.d"), oneColour = false, hours = Look.HOURS_24, seconds = false)
        assertEquals(look, Look.fromJson(look.toJson()))
        assertNull(Look.fromJson("rubbish"))
        assertNull(Look.fromJson(null))
        // A design that no longer exists falls back instead of crashing
        assertEquals("sketch", Look.fromJson("""{"kind":"POSTER","style":"gone"}""")?.style)
    }

    /** The clock with a second hand, drawn by Android's own clock from what is sent to the home screen. */
    @Test @Config(sdk = [31, 35]) fun secondHandClock() {
        val out = File("build/previews").apply { mkdirs() }
        val base = Look(Kind.CLOCK, "loop", first = 0xFF191815.toInt(), back = Look.CREAM)
        assertTrue(base.ticks && !base.copy(seconds = false).ticks)
        for ((n, l) in listOf("card" to base, "clear" to base.copy(card = false, first = Look.AMBER), "circle" to base.copy(shape = Look.SHAPE_CIRCLE), "flower" to base.copy(shape = Look.SHAPE_FLOWER)))
            for ((w, h) in listOf(350 to 350, 350 to 521, 900 to 1000)) {
                val activity = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
                val root = WidgetUpdater.views(context, l, w, h).apply(activity, android.widget.FrameLayout(activity))
                activity.setContentView(root, android.view.ViewGroup.LayoutParams(w, h))
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(30))
                root.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
                root.layout(0, 0, w, h)
                val pic = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); root.draw(Canvas(pic))
                File(out, "tick_${android.os.Build.VERSION.SDK_INT}_${n}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
                // The ring really reaches the edges, so the clock isn't smaller than its card
                if (n == "clear") { val y = h / 2; assertTrue("$w $h", (0 until w / 8).any { pic.getPixel(it, y) ushr 24 > 200 }) }
                activity.finish()
            }
        // The wheel shows the right pose, upright and alone, at every second. The app's own drawing is the example.
        val activity = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        val side = 300
        val sheet = Bitmap.createBitmap(10 * side, 6 * side, Bitmap.Config.ARGB_8888)
        val root = WidgetUpdater.views(context, base, side, side).apply(activity, android.widget.FrameLayout(activity))
        activity.setContentView(root, android.view.ViewGroup.LayoutParams(side, side))
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(30))
        val exact = android.view.View.MeasureSpec.makeMeasureSpec(side, android.view.View.MeasureSpec.EXACTLY)
        root.measure(exact, exact); root.layout(0, 0, side, side)
        fun set(id: Int, field: String, value: Float) = android.widget.AnalogClock::class.java.getDeclaredField(field).apply { isAccessible = true }.setFloat(root.findViewById(id), value)
        for (s in 0..59) {
            for (id in listOf(R.id.widget_clock, R.id.widget_faces, R.id.widget_men)) { set(id, "mSeconds", s.toFloat()); set(id, "mMinutes", 9f + s / 60f); set(id, "mHour", 10f + 9f / 60f) }
            val pic = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888); root.draw(Canvas(pic))
            Canvas(sheet).drawBitmap(pic, s % 10 * side.toFloat(), s / 10 * side.toFloat(), null)
            val at = java.util.Calendar.getInstance().apply { set(2026, 11, 25, 10, 9, s) }.timeInMillis
            val example = Now.at(at) { WidgetUpdater.render(context, base, side, side) }
            var wrong = 0
            for (y in 0 until side step 2) for (x in 0 until side step 2)
                if (kotlin.math.abs(android.graphics.Color.green(pic.getPixel(x, y)) - android.graphics.Color.green(example.getPixel(x, y))) > 150) wrong++
            assertTrue("second $s: $wrong points differ", wrong < 120)
        }
        File(out, "wheel_${android.os.Build.VERSION.SDK_INT}.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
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

    /** A tap on Mute changes the ringer there and back, and the picture shows it. */
    @Test fun muteAndCamera() {
        val out = File("build/previews").apply { mkdirs() }
        val audio = context.getSystemService(android.media.AudioManager::class.java)
        val mute = Look.default(Kind.MUTE)
        fun looks() = listOf("card" to mute, "circle" to mute.copy(shape = Look.SHAPE_CIRCLE), "flower" to mute.copy(shape = Look.SHAPE_FLOWER), "leaf" to mute.copy(shape = Look.SHAPE_LEAF),
            "clear" to mute.copy(card = false, first = Look.CREAM), "see" to mute.copy(seeThrough = true), "amber" to mute.copy(first = Look.AMBER, back = Look.DARK),
            "tiny" to mute.copy(zoom = Look.SMALLEST), "smaller" to mute.copy(zoom = 0.6f, card = false, first = Look.CREAM), "tinyfill" to mute.copy(zoom = 0.5f, shape = Look.SHAPE_FILL),
            "same" to mute.copy(first = Look.CREAM), "fill" to mute.copy(shape = Look.SHAPE_FILL))
        fun save(name: String, look: Look) = WidgetUpdater.render(context, look, 200, 260).let { p -> File(out, "$name.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) }; p }
        audio.ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL
        val on = looks().associate { (n, l) -> n to save("button_${n}_on", l) }
        LookStore.save(context, 50, mute)
        val tap = Intent().putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 50)
        MuteReceiver().onReceive(context, tap)
        assertEquals(android.media.AudioManager.RINGER_MODE_VIBRATE, audio.ringerMode)
        for ((n, l) in looks()) assertFalse(n, save("button_${n}_off", l).sameAs(on[n]))
        MuteReceiver().onReceive(context, tap)
        assertEquals(android.media.AudioManager.RINGER_MODE_NORMAL, audio.ringerMode)
        for ((n, l) in looks()) save("button_${n}_camera", l.copy(kind = Kind.CAMERA, style = "camera", action = "photo"))
        assertTrue(WidgetUpdater.camera(Look.default(Kind.CAMERA)).action != WidgetUpdater.camera(Look.default(Kind.CAMERA).copy(action = "video")).action)
        // A saved choice stays, and a new widget starts with the first one
        assertEquals("video", Look.fromJson(Look.default(Kind.CAMERA).copy(action = "video").toJson())?.action)
        assertEquals(Sound.ALL, Look.fromJson("""{"kind":"MUTE"}""")?.action)
        assertEquals(Sound.ALL, Look.fromJson("""{"kind":"MUTE","action":"ringtone"}""")?.action)
        assertEquals(0.5f, Look.fromJson(mute.copy(zoom = 0.5f).toJson())?.zoom)
        assertEquals(1f, Look.fromJson("""{"kind":"MUTE"}""")?.zoom)
        for ((a, _) in Sound.CHOICES) assertEquals(a, Look.fromJson(mute.copy(action = a).toJson())?.action)
    }

    /** Mute turns off what was chosen, and brings back exactly what was there before. */
    @Test fun muteBringsBackWhatWasThere() {
        val audio = context.getSystemService(android.media.AudioManager::class.java)
        val music = android.media.AudioManager.STREAM_MUSIC
        val rings = android.media.AudioManager.RINGER_MODE_NORMAL; val vibrates = android.media.AudioManager.RINGER_MODE_VIBRATE
        fun music() = if (audio.isStreamMute(music)) 0 else audio.getStreamVolume(music)
        fun check(what: String, ringer: Int, volume: Int, ringerOff: Int, volumeOff: Int, volumeBack: Int = volume) {
            audio.adjustStreamVolume(music, android.media.AudioManager.ADJUST_UNMUTE, 0)
            audio.ringerMode = ringer; audio.setStreamVolume(music, volume, 0)
            assertFalse(what, Sound.isMuted(context, what))
            Sound.toggle(context, what)
            assertTrue(what, Sound.isMuted(context, what))
            assertEquals("$what ringer off", ringerOff, audio.ringerMode); assertEquals("$what music off", volumeOff, music())
            Sound.toggle(context, what)
            assertFalse(what, Sound.isMuted(context, what))
            assertEquals("$what ringer back", ringer, audio.ringerMode); assertEquals("$what music back", volumeBack, music())
        }
        check(Sound.ALL, rings, 6, vibrates, 0)
        check(Sound.ALL, vibrates, 6, vibrates, 0)   // stays on vibrate, at work for example
        check(Sound.RINGTONE, rings, 6, vibrates, 6)
        check(Sound.MEDIA, rings, 6, rings, 0)
        check(Sound.MEDIA, vibrates, 6, vibrates, 0)
        // Turned down by hand before: a tap still brings some sound
        audio.ringerMode = vibrates; audio.setStreamVolume(music, 0, 0)
        assertTrue(Sound.isMuted(context, Sound.ALL))
        Sound.toggle(context, Sound.ALL)
        assertTrue(music() > 0); assertEquals(vibrates, audio.ringerMode)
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

    @Test fun countsDownCorrectly() {
        val zone = java.time.ZoneId.of("Asia/Dubai")
        val year = Look.default(Kind.COUNTDOWN).copy(day = Countdown.NEW_YEAR)
        fun at(look: Look, time: String) = Countdown.of(look, java.time.LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli(), zone)
        fun said(look: Look, time: String) = at(look, time).let { "${it.number} ${it.unit} ${it.rest}" }
        assertEquals("8 days to New Year", said(year, "2026-12-24T18:56:30"))
        assertEquals("2 days to New Year", said(year, "2026-12-30T23:59:59"))
        assertEquals("24:00 hours to New Year", said(year, "2026-12-31T00:00:00"))
        assertEquals("1:00 hours to New Year", said(year, "2026-12-31T23:00:00"))
        assertEquals("59 minutes to New Year", said(year, "2026-12-31T23:01:00"))
        assertEquals("1 minute to New Year", said(year, "2026-12-31T23:59:40"))
        assertEquals("Happy New Year 2027", at(year, "2027-01-01T00:00:00").also { assertTrue(it.isToday) }.greeting)
        assertEquals("364 days to New Year", said(year, "2027-01-02T09:00:00"))
        // A day of your own: every year, or only once
        val own = year.copy(day = "2024-02-29", title = "Leap")
        assertEquals("28 days to Leap", said(own, "2027-01-31T10:00:00"))
        assertEquals("1 day since Leap", said(own.copy(day = "2027-02-28", yearly = false), "2027-03-01T10:00:00"))
        assertEquals("Leap", at(own, "2028-02-29T10:00:00").also { assertTrue(it.isToday) }.greeting)
        // A damaged date must not crash the widget
        at(year.copy(day = "nonsense"), "2027-01-01T00:00:00")
        assertEquals(own, Look.fromJson(own.toJson()))
    }

    /** After one celebration comes the next, and a widget saved before this keeps its day. */
    @Test fun nextCelebration() {
        val zone = java.time.ZoneId.of("Asia/Dubai")
        val look = Look.default(Kind.COUNTDOWN)
        fun at(day: String, l: Look = look) = Countdown.of(l, java.time.LocalDate.parse(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), zone)
        for ((day, want) in listOf("2026-12-25" to "Happy Christmas", "2027-01-01" to "Happy New Year 2027", "2027-02-14" to "Happy Valentine's Day",
            "2027-03-28" to "Happy Easter", "2027-10-31" to "Happy Halloween", "2027-12-25" to "Happy Christmas", "2028-01-01" to "Happy New Year 2028")) {
            assertTrue(day, at(day).isToday); assertEquals(want, at(day).greeting)
        }
        for ((day, want) in listOf("2026-12-26" to "6 days to New Year", "2027-01-02" to "43 days to Valentine's Day", "2027-02-15" to "41 days to Easter",
            "2027-03-29" to "216 days to Halloween", "2027-11-01" to "54 days to Christmas", "2028-02-29" to "47 days to Easter"))
            at(day).let { assertEquals(want, "${it.number} ${it.unit} ${it.rest}") }
        for ((year, day) in listOf(2024 to "2024-03-31", 2025 to "2025-04-20", 2026 to "2026-04-05", 2027 to "2027-03-28", 2028 to "2028-04-16", 2038 to "2038-04-25"))
            assertEquals(day, Countdown.easter(year).toString())
        assertEquals(look, Look.fromJson(look.toJson()))
        val old = org.json.JSONObject(look.toJson()).apply { remove("day") }.toString()
        assertEquals(Countdown.NEW_YEAR, Look.fromJson(old)!!.day)

        val out = File("build/previews").apply { mkdirs() }
        for ((style, _) in Look.styles(Kind.COUNTDOWN)) for ((n, day) in listOf("before" to "2027-01-02", "today" to "2027-02-14", "long" to "2027-03-29")) for ((w, h) in listOf(350 to 350, 350 to 521, 700 to 300))
            File(out, "next_${style}_${n}_${w}x$h.png").outputStream().use {
                com.rr.numio.widgets.draw.CountdownRenderer.render(context, w, h, look.copy(style = style), false, at(day)).compress(Bitmap.CompressFormat.PNG, 100, it)
            }
    }

    /** Counting up: never a greeting or a last day, and never the same day next year. */
    @Test fun daysSince() {
        val zone = java.time.ZoneId.of("Asia/Dubai")
        val look = Look.default(Kind.COUNTDOWN, "score").copy(day = "2026-09-03", title = "my new job", since = true)
        fun at(day: String, l: Look = look) = Countdown.of(l, java.time.LocalDate.parse(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), zone)
        fun said(day: String, l: Look = look) = at(day, l).let { "${it.number} ${it.unit} ${it.rest}" }
        assertEquals("120 days since my new job", said("2027-01-01"))
        assertEquals("1 day since my new job", said("2026-09-04"))
        assertEquals("0 days since my new job", said("2026-09-03")); assertFalse(at("2026-09-03").isToday)
        assertEquals("0 days since my new job", said("2026-09-02"))          // the clock of the phone was set back
        assertEquals("365 days since 3 Sep 2026", said("2027-09-03", look.copy(title = "")))
        assertEquals(look, Look.fromJson(look.toJson()))
        // With a celebration it is a normal countdown
        assertEquals("43 days to Valentine's Day", said("2027-01-02", look.copy(day = Countdown.NEXT)))
        // Saved before there was this choice
        val old = org.json.JSONObject(Look.default(Kind.COUNTDOWN).toJson()).apply { listOf("since", "levels", "bars", "slant").forEach { remove(it) } }.toString()
        assertEquals(Look.default(Kind.COUNTDOWN), Look.fromJson(old))

        val out = File("build/previews").apply { mkdirs() }
        for ((style, _) in Look.styles(Kind.COUNTDOWN)) for ((n, day) in listOf("first" to "2026-09-03", "120" to "2027-01-01", "1410" to "2030-07-14")) for ((w, h) in listOf(350 to 350, 350 to 521, 700 to 300, 150 to 236))
            File(out, "since_${style}_${n}_${w}x$h.png").outputStream().use {
                com.rr.numio.widgets.draw.CountdownRenderer.render(context, w, h, look.copy(style = style, levels = n != "1410"), w == 150, at(day)).compress(Bitmap.CompressFormat.PNG, 100, it)
            }
    }

    @Test fun retroClocks() {
        // A whole wall at the full hour, and each minute another brick goes
        val wall = (0 until 60).map { com.rr.numio.widgets.draw.RetroClocks.brick(it) }
        assertEquals(60, wall.toSet().size)
        assertTrue(wall.all { (x, y) -> x in 0..11 && y in 0..4 })
        // He never has to jump from one side to the other, also from one hour to the next
        for (m in 0..60) assertTrue(kotlin.math.abs(com.rr.numio.widgets.draw.RetroClocks.place(m % 60) - com.rr.numio.widgets.draw.RetroClocks.place((m + 1) % 60)) <= 1)
        val out = File("build/previews").apply { mkdirs() }
        fun save(name: String, look: Look, h: Int, m: Int, size: Pair<Int, Int>, small: Boolean = false): Bitmap {
            val now = java.util.Calendar.getInstance().apply { set(2027, 0, 1, h, m, 0) }
            val pic = com.rr.numio.widgets.draw.ClockRenderer.render(context, size.first, size.second, look, small, now)
            File(out, "retro_$name.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return pic
        }
        val sizes = listOf(350 to 350, 350 to 521, 740 to 350, 740 to 160, 350 to 236)
        for (style in listOf("segments", "led", "pocket", "bricks")) {
            val look = Look.default(Kind.CLOCK, style).copy(hours = Look.HOURS_12, dated = true)
            for (size in sizes) save("${style}_${size.first}x${size.second}", look, 9, 41, size)
            save("${style}_one", look, 12, 45, 150 to 236, small = true)
            val minutes = (40..43).map { save("${style}_m$it", look, 23, it, 350 to 521) }
            for (i in 1..3) assertFalse("$style minute $i", minutes[i].sameAs(minutes[i - 1]))
        }
        val s = Look.default(Kind.CLOCK, "segments").copy(hours = Look.HOURS_24)
        for (bars in listOf("thin", "normal", "bold")) for (slant in listOf(false, true)) {
            save("bars_${bars}_${slant}_wide", s.copy(bars = bars, slant = slant, first = Look.AMBER), 20, 8, 740 to 350)
            save("bars_${bars}_${slant}_tall", s.copy(bars = bars, slant = slant, first = 0xFF6FD3D6.toInt()), 20, 8, 350 to 521)
        }
        save("segments_light", s.copy(back = Look.CREAM, first = 0xFF191815.toInt()), 13, 57, 350 to 521)
        save("pocket_dark", Look.default(Kind.CLOCK, "pocket").copy(first = 0xFF191815.toInt()), 6, 30, 740 to 350)
        save("pocket_red", Look.default(Kind.CLOCK, "pocket").copy(first = Look.STAR_RED), 6, 30, 350 to 521)
        for (m in listOf(0, 1, 59)) save("bricks_at$m", Look.default(Kind.CLOCK, "bricks"), 11, m, 350 to 350)
    }

    @Test fun drawCountdowns() {
        val out = File("build/previews").apply { mkdirs() }
        val zone = java.time.ZoneId.systemDefault()
        val times = listOf("far" to "2026-09-01T10:00", "week" to "2026-12-24T19:00", "hours" to "2026-12-31T06:26", "last" to "2026-12-31T23:18", "today" to "2027-01-01T08:00")
        for ((style, _) in Look.styles(Kind.COUNTDOWN)) for ((name, time) in times) {
            val look = Look.default(Kind.COUNTDOWN, style).copy(day = Countdown.NEW_YEAR)
            val left = Countdown.of(look, java.time.LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli(), zone)
            for ((w, h) in listOf(350 to 521, 350 to 350, 700 to 300, 160 to 160)) {
                val pic = com.rr.numio.widgets.draw.CountdownRenderer.render(context, w, h, look, w == 160, left)
                File(out, "count_${style}_${name}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            // Your own words in other languages, on the wallpaper and in a flower
            val own = left.copy(title = "അമ്മയുടെ പിറന്നാൾ", greeting = "അമ്മയുടെ പിറന്നാൾ")
            for ((n, l) in listOf(look.copy(card = false), look.copy(shape = Look.SHAPE_FLOWER)).withIndex()) {
                val pic = com.rr.numio.widgets.draw.CountdownRenderer.render(context, 350, 350, l, false, own)
                File(out, "count_${style}_${name}_own$n.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun photosAreCopiedSafely() {
        val big = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF336699.toInt()) }
        val bytes = java.io.ByteArrayOutputStream().also { big.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
        val name = Photos.add(context) { bytes.inputStream() }!!
        val copy = Photos.load(context, name, 5000)!!
        assertEquals(Photos.LONG_SIDE, copy.width); assertEquals(933, copy.height, 1)
        val file = File(File(context.noBackupFilesDir, "photos"), name)
        assertTrue(file.isFile)

        // Not a photo, gone, or a trick name: no crash, nothing shown
        assertNull(Photos.add(context) { "hello".byteInputStream() })
        assertNull(Photos.add(context) { null })
        assertNull(Photos.load(context, "gone.jpg", 100)); assertNull(Photos.load(context, "../x.jpg", 100))
        WidgetUpdater.render(context, Look.default(Kind.PHOTO).copy(photos = listOf("gone.jpg")), 300, 300)

        // Tidying keeps photos in use and fresh ones, and removes old unused ones
        val spare = Photos.add(context) { bytes.inputStream() }!!
        val spareFile = File(file.parentFile, spare)
        val look = Look.default(Kind.PHOTO, "stamp").copy(photos = listOf(name), hourly = true)
        LookStore.save(context, 77, look)
        assertEquals(look, LookStore.get(context, 77))
        Photos.tidy(context)
        assertTrue(file.exists() && spareFile.exists())
        Photos.tidy(context, System.currentTimeMillis() + 2 * 86_400_000L)
        assertTrue(file.exists()); assertFalse(spareFile.exists())
        LookStore.remove(context, intArrayOf(77))
    }

    private fun assertEquals(expected: Int, actual: Int, off: Int) = assertTrue("$actual", kotlin.math.abs(expected - actual) <= off)

    /** Photos taken with the phone held upright are stored sideways, with a note to turn them. */
    @Test fun sidewaysPhotosAreTurned() {
        val wide = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF0000FF.toInt()) }
        Canvas(wide).drawRect(0f, 0f, 200f, 200f, android.graphics.Paint().apply { color = 0xFFFF0000.toInt() })
        val f = File(context.cacheDir, "side.jpg")
        f.outputStream().use { wide.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        android.media.ExifInterface(f.path).apply { setAttribute(android.media.ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
        val copy = Photos.load(context, Photos.add(context) { f.inputStream() }!!, 5000)!!
        assertEquals(200, copy.width); assertEquals(400, copy.height)
        // The left half is on top now
        assertTrue(android.graphics.Color.red(copy.getPixel(100, 50)) > 200)
        assertTrue(android.graphics.Color.blue(copy.getPixel(100, 350)) > 200)
    }

    @Test fun photosTakeTurns() {
        val zone = java.time.ZoneId.of("Asia/Dubai")
        val t = java.time.LocalDateTime.of(2026, 12, 24, 23, 30).atZone(zone).toInstant().toEpochMilli()
        val look = Look.default(Kind.PHOTO).copy(photos = listOf("a", "b", "c"))
        assertEquals(Photos.now(look, 1, t, zone), Photos.now(look, 1, t - 3_600_000, zone))
        assertTrue(Photos.now(look, 1, t, zone) != Photos.now(look, 1, t + 3_600_000, zone))
        assertTrue(Photos.now(look.copy(hourly = true), 1, t, zone) != Photos.now(look.copy(hourly = true), 1, t - 3_600_000, zone))
        assertEquals(3, Photos.now(look, 3, t, zone).toSet().size)
        assertEquals(emptyList<String>(), Photos.now(look.copy(photos = emptyList()), 1, t, zone))
    }

    @Test fun drawPhotoFrames() {
        val out = File("build/previews").apply { mkdirs() }
        val moon = Photos.add(context) { context.resources.openRawResource(R.drawable.moon_photo) }!!
        for ((style, _) in Look.styles(Kind.PHOTO)) for ((name, look) in listOf(
            "scene" to Look.default(Kind.PHOTO, style), "moon" to Look.default(Kind.PHOTO, style).copy(photos = listOf(moon), title = "Our moon"),
            "clear" to Look.default(Kind.PHOTO, style).copy(card = false, first = 0xFF4C7DFF.toInt(), shape = Look.SHAPE_LEAF)))
            for ((w, h) in listOf(350 to 521, 350 to 350, 740 to 370, 160 to 236)) {
                val pic = WidgetUpdater.render(context, look, w, h, small = w == 160)
                File(out, "photo_${style}_${name}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
    }

    /** A rough rub over a blob on a busy background must give its real shape. */
    @Test fun findsTheEdge() {
        val out = File("build/previews").apply { mkdirs() }
        val w = 480; val h = 360; val rnd = kotlin.random.Random(3)
        val truth = BooleanArray(w * h) { val x = it % w; val y = it / w
            (x - 240) * (x - 240) / 6400f + (y - 130) * (y - 130) / 4900f < 1 || (y > 170 && kotlin.math.abs(x - 240) < 60 + (y - 170) * 0.5f) }
        val rgb = IntArray(w * h) { i -> val x = i % w; val y = i / w; val n = rnd.nextInt(-14, 15)
            fun c(r: Int, g: Int, b: Int) = (255 shl 24) or ((r + n).coerceIn(0, 255) shl 16) or ((g + n).coerceIn(0, 255) shl 8) or (b + n).coerceIn(0, 255)
            if (truth[i]) (if (y < 165) c(190, 130, 95) else if ((x / 16 + y / 16) % 2 == 0) c(40, 55, 95) else c(90, 100, 120))
            else if (y / 40 % 3 == 0) c(215, 190, 70) else c(205, 95, 105) }
        val rub = BooleanArray(w * h) { val x = it % w; val y = it / w
            (x - 246) * (x - 246) + (y - 136) * (y - 136) < 68 * 68 || (y > 160 && kotlin.math.abs(x - 235) < 66 + (y - 170) * 0.42f) }
        val none = BooleanArray(w * h)
        val began = System.nanoTime()
        val a = FrontFinder(w, h, rgb).find(rub, none, none)
        println("Edge found in ${(System.nanoTime() - began) / 1_000_000} ms")
        fun match(f: (Int) -> Boolean): Float { var both = 0; var any = 0; for (i in truth.indices) { if (truth[i] && f(i)) both++; if (truth[i] || f(i)) any++ }; return both / any.toFloat() }
        val rough = match { rub[it] }; val found = match { a[it] > 0.5f }
        assertTrue("rub $rough, found $found", found > 0.96f && found > rough + 0.05f)
        val pic = Bitmap.createBitmap(IntArray(w * h) { if (a[it] > 0.5f) rgb[it] else 0xFF78C88C.toInt() }, w, h, Bitmap.Config.ARGB_8888)
        File(out, "edge.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // Rubbing out wins, nothing rubbed gives nothing, and rubbing everything is fine too
        val back = BooleanArray(w * h) { it % w < 240 }
        val half = FrontFinder(w, h, rgb).find(rub, none, back)
        assertTrue(half.indices.none { back[it] && half[it] > 0f })
        assertTrue(FrontFinder(w, h, rgb).find(none, none, none).all { it == 0f })
        FrontFinder(w, h, rgb).find(BooleanArray(w * h) { true }, none, none)
        FrontFinder(1, 1, intArrayOf(5)).find(booleanArrayOf(true), booleanArrayOf(true), booleanArrayOf(false))

        val row = Bitmap.createBitmap(1300, 900, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        com.rr.numio.widgets.draw.TubeDigits.Style.entries.forEachIndexed { r, st ->
            for (d in 0..9) for ((k, tall) in listOf(150f, 90f).withIndex()) Canvas(row).run {
                translate(10f + (d + k * 10) * 64f, 10f + r * 175f); drawPath(com.rr.numio.widgets.draw.TubeDigits.outline('0' + d, 34f, tall, st), android.graphics.Paint(1))
            }
        }
        File(out, "tube_digits.png").outputStream().use { row.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // The date finds a free place, gets shorter to fit, or is written on top when there is none
        val plain = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF33503F.toInt()) }
        val plainName = Photos.add(context) { java.io.ByteArrayInputStream(java.io.ByteArrayOutputStream().also { plain.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()) }!!
        for ((n, sides) in listOf("middle" to (150f to 280f), "right" to (190f to 400f), "tight" to (120f to 330f), "all" to (0f to 400f), "far" to (320f to 400f))) {
            val mask = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
            Canvas(mask).drawRect(sides.first, 0f, sides.second, 600f, android.graphics.Paint().apply { color = 0xFFD9A066.toInt() })
            val l = Look.default(Kind.PHOTO, "clock").copy(layout = "depth", photos = listOf(plainName), fronts = mapOf(plainName to Photos.addFront(context, mask)!!), scene = false, first = Look.CREAM, font = "frame", dated = true, place = 0.5f)
            for ((pw, ph) in listOf(350 to 521, 740 to 370)) File(out, "date_${n}_${pw}x$ph.png").outputStream().use { WidgetUpdater.render(context, l, pw, ph).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        // Someone cut out already needs no painting
        val man = com.rr.numio.widgets.draw.People.front()
        val manName = Photos.add(context) { java.io.ByteArrayInputStream(java.io.ByteArrayOutputStream().also { man.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()) }!!
        val ready = Look.default(Kind.PHOTO, "clock").copy(layout = "depth", photos = listOf(manName), first = Look.CREAM, font = "tube", size = 1f, place = 0f)
        assertTrue(Photos.isCutOut(manName) && Photos.unpainted(ready).isEmpty())
        for ((n, l) in listOf("grow" to ready, "date" to ready.copy(dated = true), "frame" to ready.copy(font = "frame", size = 0.9f), "two" to ready.copy(twoRows = true, font = "round")))
            for ((pw, ph) in listOf(350 to 521, 350 to 350, 740 to 370)) File(out, "ready_${n}_${pw}x$ph.png").outputStream().use { WidgetUpdater.render(context, l, pw, ph).compress(Bitmap.CompressFormat.PNG, 100, it) }

        // And the clock really goes behind it
        val png = java.io.ByteArrayOutputStream().also { Bitmap.createBitmap(rgb, w, h, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
        val photo = Photos.add(context) { png.inputStream() }!!
        val front = Photos.addFront(context, Bitmap.createBitmap(FrontFinder(w, h, rgb).picture(a), w, h, Bitmap.Config.ARGB_8888))!!
        val look = Look.default(Kind.PHOTO, "clock").copy(layout = "depth", photos = listOf(photo), fronts = mapOf(photo to front), first = Look.CREAM)
        assertEquals(look, Look.fromJson(look.toJson()))
        for ((n, l) in listOf("one" to look, "two" to look.copy(twoRows = true, place = 0.5f, font = "round"), "low" to look.copy(place = 1f, size = 0.5f), "none" to look.copy(fronts = emptyMap()),
            "alone" to look.copy(scene = false, font = "tube", dated = true, size = 1f), "long" to look.copy(font = "tube", size = 1f, place = 0f), "hollow" to look.copy(scene = false, font = "hollow", twoRows = true), "moon" to look.copy(photos = emptyList()), "grow" to look.copy(photos = emptyList(), font = "tube", place = 0f, size = 1f, dated = true), "grow2" to look.copy(photos = emptyList(), font = "inline", place = 0f, size = 1f, scene = false)))
            for ((pw, ph) in listOf(350 to 521, 350 to 350, 740 to 370, 160 to 160)) {
                val p = WidgetUpdater.render(context, l, pw, ph)
                File(out, "depth_${n}_${pw}x$ph.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        LookStore.save(context, 78, look)
        Photos.tidy(context, System.currentTimeMillis() + 2 * 86_400_000L)
        assertTrue(Photos.load(context, front, 100) != null)
        LookStore.remove(context, intArrayOf(78))
    }

    /** Rubs over the photo like a finger would, presses Done, and gets the shape back. */
    @Test @Config(sdk = [35], qualifiers = "w411dp-h914dp-night-xhdpi") fun paintingScreenWorks() {
        val out = File("build/previews").apply { mkdirs() }
        val b = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            drawColor(0xFFCF6A74.toInt()); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.color = 0xFFE0C04A.toInt(); for (y in 0..7) drawRect(0f, y * 100f, 600f, y * 100f + 30f, p)
            p.color = 0xFF2B4C7E.toInt(); drawOval(150f, 420f, 450f, 1000f, p)
            p.color = 0xFF8A5A3C.toInt(); drawOval(215f, 220f, 385f, 460f, p)
        }
        val bytes = java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
        val photo = Photos.add(context) { bytes.inputStream() }!!
        var got: String? = "nothing yet"
        val a = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        a.setContent { com.rr.numio.widgets.ui.WidgetsTheme { com.rr.numio.widgets.ui.FrontPainter(photo, null, onBack = { got = "back" }) { got = it } } }
        fun wait(n: Int = 40) = repeat(n) { Thread.sleep(40); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(40)) }
        val v = a.window.decorView
        fun shot(name: String) { val pic = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(pic)); File(out, "screen_$name.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        var clock = android.os.SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float, y: Float, down: Long) { clock += 12; android.view.MotionEvent.obtain(down, clock, action, x, y, 0).let { v.dispatchTouchEvent(it); it.recycle() } }
        fun drag(vararg at: Pair<Float, Float>, lift: Boolean = true) {
            val down = clock
            touch(android.view.MotionEvent.ACTION_DOWN, at[0].first, at[0].second, down)
            for (i in 1 until at.size) for (s in 1..8) touch(android.view.MotionEvent.ACTION_MOVE,
                at[i - 1].first + (at[i].first - at[i - 1].first) * s / 8f, at[i - 1].second + (at[i].second - at[i - 1].second) * s / 8f, down)
            if (lift) touch(android.view.MotionEvent.ACTION_UP, at.last().first, at.last().second, down)
        }
        wait()
        val x = v.width / 2f; val y = v.height * 0.46f; val u = v.width / 600f
        drag(x to y - 60 * u, x to y + 60 * u, x - 60 * u to y + 170 * u, x - 90 * u to y + 330 * u, x + 90 * u to y + 330 * u, x + 60 * u to y + 170 * u, x to y + 200 * u, x to y + 330 * u)
        wait(100)
        shot("paint")
        assertEquals("nothing yet", got)
        for ((n, page) in listOf<Pair<String, @androidx.compose.runtime.Composable () -> Unit>>(
            "place" to { com.rr.numio.widgets.ui.ClockPlace(Look.default(Kind.PHOTO, "clock").copy(layout = "depth", font = "tube", dated = true)) {} })) {
            val b2 = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
            b2.setContent { com.rr.numio.widgets.ui.WidgetsTheme { page() } }
            wait(10)
            val v2 = b2.window.decorView; val pic = Bitmap.createBitmap(v2.width, v2.height, Bitmap.Config.ARGB_8888); v2.draw(Canvas(pic))
            File(out, "screen_$n.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b2.finish()
        }
        drag(v.width - 100f to 70f)
        // The cut-out is saved on another thread, which takes longer on a busy machine
        for (i in 1..400) { wait(1); if (got != "nothing yet") break }
        val mask = Photos.load(context, got ?: "", 5000)
        assertTrue("got $got", mask != null)
        fun solid(px: Int, py: Int) = mask!!.getPixel(px * mask.width / 600, py * mask.height / 800) ushr 24
        assertTrue("face ${solid(300, 330)}, body ${solid(300, 650)}, sky ${solid(60, 80)}", solid(300, 330) > 200 && solid(300, 650) > 200 && solid(60, 80) < 50)
        a.finish()
    }

    /** A person without a background keeps the see-through parts; a normal PNG becomes a normal photo. */
    @Test fun cutOutsStayCutOut() {
        val out = File("build/previews").apply { mkdirs() }
        fun png(b: Bitmap) = java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.color = 0xFF2B4C7E.toInt(); drawOval(150f, 640f, 750f, 1500f, p)
            p.color = 0xFF8A5A3C.toInt(); drawOval(310f, 250f, 590f, 680f, p)
            p.color = 0xFF1C1410.toInt(); drawArc(290f, 200f, 610f, 620f, 180f, 180f, true, p)
        }
        val name = Photos.add(context) { png(b).inputStream() }!!
        assertTrue(Photos.isCutOut(name))
        val copy = Photos.load(context, name, 5000)!!
        assertTrue(copy.hasAlpha() && copy.getPixel(2, 2) ushr 24 == 0)
        assertEquals(600, copy.width, 4)                    // the empty space around it is gone
        assertEquals(-1, Photos.onWhite(copy).getPixel(2, 2))
        val plain = Photos.add(context) { png(Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF336699.toInt()) }).inputStream() }!!
        assertFalse(Photos.isCutOut(plain))
        val look = Look.default(Kind.PHOTO, "clock").copy(layout = "behind", photos = listOf(name))
        for ((n, l) in listOf("clear" to look.copy(card = false, first = Look.CREAM), "card" to look.copy(font = "serif"), "whole" to look.copy(card = false, photos = listOf(plain)), "moon" to look.copy(photos = emptyList())))
            for ((w, h) in listOf(350 to 521, 350 to 350, 740 to 300, 160 to 160)) {
                val pic = WidgetUpdater.render(context, l, w, h)
                File(out, "behind_${n}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
    }

    @Test fun drawPhotoClocks() {
        val out = File("build/previews").apply { mkdirs() }
        // A stand-in for a photo of a person: bright, with a dark figure in the middle
        val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            drawColor(0xFFE8D9BE.toInt())
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.color = 0xFF2B4C7E.toInt(); drawOval(150f, 640f, 750f, 1500f, p)
            p.color = 0xFF8A5A3C.toInt(); drawOval(310f, 250f, 590f, 640f, p)
            p.color = 0xFF1C1410.toInt(); drawArc(290f, 200f, 610f, 620f, 180f, 180f, true, p)
        }
        val bytes = java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        val name = Photos.add(context) { bytes.inputStream() }!!
        val at = java.time.LocalDateTime.of(2026, 12, 24, 21, 18).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val thin = java.time.LocalDateTime.of(2026, 12, 24, 11, 11).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun one(name: String, look: Look, w: Int = 350, h: Int = 521) = Now.at(at) { WidgetUpdater.render(context, look, w, h) }
            .let { pic -> File(out, "pclock_$name.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val base = Look.default(Kind.PHOTO, "clock").copy(photos = listOf(name), card = false)
        // Every drawn digit, short and tall
        for ((font, _) in com.rr.numio.widgets.draw.PhotoRenderer.FONTS.filter { it.first in com.rr.numio.widgets.draw.PhotoRenderer.GROWING }) {
            val style = com.rr.numio.widgets.draw.TubeDigits.style(font)!!
            val page = Bitmap.createBitmap(1300, 520, Bitmap.Config.ARGB_8888)
            val c = Canvas(page).apply { drawColor(0xFF1D1D25.toInt()) }; val ink = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = -1 }
            for ((row, h) in listOf(170f, 290f).withIndex()) "0123456789:".forEachIndexed { i, ch ->
                c.save(); c.translate(15f + i * 116f, 15f + row * 190f); c.drawPath(com.rr.numio.widgets.draw.TubeDigits.outline(ch, 58f, h, style), ink); c.restore()
            }
            File(out, "tubes_$font.png").outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        for ((font, _) in com.rr.numio.widgets.draw.PhotoRenderer.FONTS) one("font_$font", base.copy(font = font))
        for ((pattern, _) in com.rr.numio.widgets.draw.PhotoRenderer.PATTERNS) {
            one("pattern_$pattern", base.copy(pattern = pattern, first = 0xFFFF7A5C.toInt()))
            one("pattern_${pattern}_card", base.copy(pattern = pattern, card = true, font = "serif"), 350, 350)
        }
        for ((key, _) in com.rr.numio.widgets.draw.PhotoRenderer.CLOCKS) {
            val look = Look.default(Kind.PHOTO, "clock").copy(layout = key, photos = listOf(name))
            for ((n, l, t) in listOf(Triple("card", look, at), Triple("clear", look.copy(card = false), at), Triple("thin", look.copy(card = false), thin)))
                for ((w, h) in listOf(350 to 521, 350 to 350, 740 to 300, 160 to 160)) {
                    val pic = Now.at(t) { WidgetUpdater.render(context, l, w, h) }
                    File(out, "pclock_${key}_${n}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
        }
    }

    @Test fun quotesTakeTurns() {
        val zone = java.time.ZoneId.of("Asia/Dubai")
        val day = java.time.LocalDateTime.of(2026, 12, 24, 23, 59).atZone(zone).toInstant().toEpochMilli()
        val two = Look.default(Kind.QUOTE).copy(texts = listOf("one", " ", "two"), authors = listOf("A", "", "B"))
        val a = Quotes.today(two, day, zone); val b = Quotes.today(two, day + 60_000, zone)
        assertEquals(setOf(Quote("one", "A"), Quote("two", "B")), setOf(a, b))
        assertEquals(a, Quotes.today(two, day - 80_000_000, zone))
        assertEquals("Your words here", Quotes.today(two.copy(texts = listOf("", "  ")), day, zone).text)
        assertEquals("“Don’t” – she said…", Quotes.typeset(" \"Don't\"  - she said... "))
        val look = two.copy(texts = listOf("Say \"hi\"\nto അമ്മ 💛", ""), authors = listOf("Me", ""))
        assertEquals(look, Look.fromJson(look.toJson()))
    }

    /** Short, long, one very long word, Malayalam and emoji, with and without a name, in the sizes a launcher can give. */
    @Test fun drawQuotes() {
        val out = File("build/previews").apply { mkdirs() }
        val long = "The river does not hurry, and still every evening it carries the whole sky home with it, one small wave after another, asking for nothing"
        val words = listOf("own" to null, "short" to Quote("Hi"), "named" to Quote("Begin again", "Anna K."), "long" to Quote(long, "An old boatman with a long name"),
            "word" to Quote("Incomprehensibilities"), "ml" to Quote("നിലാവുള്ള രാത്രി പുഴ പാടുന്നു", "അമ്മ"), "emoji" to Quote("Tea ☕ first, then the world 🌍"))
        for ((style, _) in Look.styles(Kind.QUOTE)) {
            val look = Look.default(Kind.QUOTE, style)
            for ((name, q) in words) for ((w, h) in listOf(740 to 370, 370 to 370, 350 to 521, 740 to 236)) {
                val l = if (q == null) look else look.copy(texts = listOf(q.text), authors = listOf(q.by))
                val pic = WidgetUpdater.render(context, l, w, h)
                File(out, "quote_${style}_${name}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            for ((n, c) in listOf(0xFF191815, 0xFFF1EEE6, 0xFF7FB069, 0xFF1F3A8A).withIndex()) {
                val pic = WidgetUpdater.render(context, look.copy(first = c.toInt(), back = if (n == 0) Look.CREAM else Look.DARK), 740, 370)
                File(out, "quote_${style}_colour${n}.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        for ((key, _) in com.rr.numio.widgets.draw.QuoteRenderer.PATTERNS) {
            val pic = WidgetUpdater.render(context, Look.default(Kind.QUOTE, "big").copy(layout = key, card = false), 740, 370)
            File(out, "quote_pattern_$key.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun drawStars() {
        val out = File("build/previews").apply { mkdirs() }
        val star = Look.default(Kind.STAR)
        for ((style, _) in Look.styles(Kind.STAR)) {
            val s = star.copy(style = style)
            for ((name, look) in listOf("card" to s, "sky" to s.copy(card = false), "plain" to s.copy(card = false, time = false),
                "water" to s.copy(card = false, layout = "water"), "flower" to s.copy(shape = Look.SHAPE_FLOWER)))
                for ((w, h) in listOf(350 to 521, 350 to 350, 700 to 300, 160 to 160)) {
                    val pic = WidgetUpdater.render(context, look, w, h, small = w == 160)
                    File(out, "star_${style}_${name}_${w}x$h.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            // Any minute, and any colour, must draw
            for (m in 0..59 step 7) Now.at(1798113600000L + m * 60_000L) { WidgetUpdater.render(context, s.copy(first = -1), 90, 120) }
        }
        assertEquals(star.copy(time = false, layout = "water"), Look.fromJson(star.copy(time = false, layout = "water").toJson()))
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

    private fun giveIcon() = org.robolectric.Shadows.shadowOf(context.packageManager)
        .setApplicationIcon(context.packageName, context.getDrawable(R.mipmap.ic_launcher))

    /** This app stands in for the user's apps: it is the only one with an icon in the test. */
    @Test fun askBar() {
        val out = File("build/previews").apply { mkdirs() }
        val me = context.packageName
        assertEquals(emptyList<String>(), Apps.installed(context, listOf("not.on.this.phone")))
        assertEquals(Apps.MOST, Apps.installed(context, List(6) { me }).size)
        giveIcon()
        val blue = Look(Kind.ASK, "pill", first = 0xFFA8C8E8.toInt(), back = 0xFF131C2B.toInt())
        for ((style, _) in Look.styles(Kind.ASK)) for (n in listOf(0, 3, 4)) for ((name, look) in listOf(
            "solid" to blue, "see" to blue.copy(seeThrough = true), "none" to blue.copy(card = false), "normal" to blue.copy(oneColour = false))) {
            val pic = WidgetUpdater.render(context, look.copy(style = style, apps = List(n) { me }), 750, 236)
            File(out, "ask_${style}_${n}_$name.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // Without a readable icon there is a letter, with one the icon is drawn
        org.robolectric.Shadows.shadowOf(context.packageManager).setApplicationIcon(me, null)
        val letter = WidgetUpdater.render(context, blue.copy(apps = List(3) { me }), 750, 236)
        File(out, "ask_letter.png").outputStream().use { letter.compress(Bitmap.CompressFormat.PNG, 100, it) }
        giveIcon()
        assertFalse(letter.sameAs(WidgetUpdater.render(context, blue.copy(apps = List(3) { me }), 750, 236)))
        val narrow = WidgetUpdater.render(context, blue.copy(apps = List(4) { me }), 480, 120)
        File(out, "ask_narrow.png").outputStream().use { narrow.compress(Bitmap.CompressFormat.PNG, 100, it) }
        for ((style, _) in Look.styles(Kind.ASK)) {
            val pick = WidgetUpdater.render(context, Look(Kind.ASK, style, apps = List(3) { me }), 600, 130)
            File(out, "pick_ASK_$style.png").outputStream().use { pick.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // The tap areas must sit where the icons are drawn
        assertEquals(0.125f, com.rr.numio.widgets.draw.AskRenderer.CELL)
        assertEquals(0.02f, com.rr.numio.widgets.draw.AskRenderer.END)
        val root = WidgetUpdater.views(context, blue, 750, 236).apply(context, android.widget.FrameLayout(context))
        listOf(R.id.ask_app_1, R.id.ask_app_2).forEach { root.findViewById<android.view.View>(it).visibility = android.view.View.VISIBLE }
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(200, android.view.View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1000, 200)
        assertEquals(730, root.findViewById<android.view.View>(R.id.ask_app_1).left)
        assertEquals(980, root.findViewById<android.view.View>(R.id.ask_app_2).right)
    }

    /** A tap opens the settings, unless an app is picked that is still on the phone. */
    @Test fun tapOpensAnApp() {
        val me = context.packageName
        for (kind in Kind.entries) {
            val look = Look.default(kind)
            assertEquals("a tap stays as it was", "", look.opens)
            // Saved by an older version, without this choice
            val old = org.json.JSONObject(look.toJson()).apply { remove("opens") }.toString()
            assertEquals(look, Look.fromJson(old))
            assertEquals(null, WidgetUpdater.opened(context, look))
            val picked = look.copy(opens = me)
            assertEquals(if (kind.canOpen) me else "", Look.fromJson(picked.toJson())!!.opens)
            assertEquals(if (kind.canOpen) me else null, WidgetUpdater.opened(context, picked)?.component?.packageName)
            assertEquals(null, WidgetUpdater.opened(context, look.copy(opens = "not.on.this.phone")))
        }
    }

    /** Pictures of the real screens, to look at. */
    @Test @Config(sdk = [35], qualifiers = "w411dp-h2400dp-xhdpi") fun screens() = screens(night = false)

    @Test @Config(sdk = [35], qualifiers = "w411dp-h914dp-night-xhdpi") fun screensDark() = screens(night = true)

    private fun screens(night: Boolean) {
        // Like a phone with animations turned off. Something that sways forever would never let the test go on.
        android.provider.Settings.Global.putFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val out = File("build/previews").apply { mkdirs() }
        LookStore.save(context, 7, Look(Kind.ASK, "pill", first = 0xFFA8C8E8.toInt(), back = 0xFF131C2B.toInt(), apps = List(3) { context.packageName }))
        giveIcon()
        fun shot(name: String, type: Class<out android.app.Activity>, new: Look? = null, wait: Int = 60, tab: Float? = null, at: Float = 0.962f) {
            val intent = Intent(context, type).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 7)
            if (new != null) intent.putExtra(com.rr.numio.widgets.ui.EditActivity.NEW, new.toJson())
            val a = org.robolectric.Robolectric.buildActivity(type, intent).setup().get()
            // The previews are drawn on other threads: give them time to arrive
            repeat(wait) { Thread.sleep(50); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50)) }
            val v = a.window.decorView
            // Another tab of the settings, [tab] parts of the width from the left
            if (tab != null) {
                val now = android.os.SystemClock.uptimeMillis()
                for (what in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP))
                    android.view.MotionEvent.obtain(now, now + 20 * what, what, v.width * tab, v.width * at, 0).let { v.dispatchTouchEvent(it); it.recycle() }
                repeat(wait) { Thread.sleep(50); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50)) }
            }
            val pic = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            Canvas(pic).apply { drawColor(0xFF24405E.toInt()); v.draw(this) }
            File(out, "screen_$name.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            a.finish()
        }
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, 73)
            .putExtra(BatteryManager.EXTRA_SCALE, 100).putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_DISCHARGING))
        if (night) {
            shot("home_dark", com.rr.numio.widgets.ui.MainActivity::class.java)
            shot("edit_next", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN, "words"))
            shot("edit_countdown", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN, "pookalam").copy(day = "2027-08-25", title = "Onam"))
            shot("edit_quote", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.QUOTE, "big").copy(texts = listOf("Make small things every day", "Follow the moon")))
            val mine = context.resources.openRawResource(R.drawable.moon_photo).readBytes()
            val names = List(3) { Photos.add(context) { mine.inputStream() }!! }
            shot("edit_photo", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.PHOTO, "stamp").copy(photos = names, title = "Full moon"))
            shot("edit_depth", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.PHOTO, "clock").copy(layout = "depth", photos = names.take(1)))
            shot("edit_type_dark", com.rr.numio.widgets.ui.EditActivity::class.java, Look(Kind.TYPE, "tall"))
            shot("edit_star", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.STAR))
            shot("edit_echo", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CLOCK, "echo").copy(back = 0xFF14213A.toInt()))
            shot("edit_own", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN).copy(day = "2027-11-01", title = "my birthday", card = false))
            shot("tab_day_colour", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN).copy(card = false), wait = 30, tab = 0.55f)
            shot("tab_day_shape", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN), wait = 30, tab = 0.53f)
            shot("tab_mute_size", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.MUTE), wait = 30, tab = 0.29f)
            shot("tab_mute_colour", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.MUTE), wait = 30, tab = 0.5f)
            shot("tab_echo_colour", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CLOCK, "echo"), wait = 30, tab = 0.6f)
            shot("tab_echo_more", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CLOCK, "echo"), wait = 30, tab = 0.8f)
            shot("tab_star_more", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.STAR), wait = 30, tab = 0.79f)
            for ((n, app) in listOf("settings" to "", "app" to context.packageName, "gone" to "not.on.this.phone"))
                shot("tap_$n", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.BATTERY).copy(opens = app), wait = 30, tab = 0.8f)
            shot("edit_ask", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.ASK).copy(apps = List(1) { context.packageName }), wait = 30)
            shot("edit_battery", com.rr.numio.widgets.ui.EditActivity::class.java, Look(Kind.BATTERY, "cell", first = 0xFFFF7A5C.toInt(), card = false), wait = 30)
            shot("edit_segments", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CLOCK, "segments").copy(dated = true), wait = 40, tab = 0.8f)
            shot("edit_pocket", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CLOCK, "pocket"), wait = 40)
            shot("edit_since", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN, "score").copy(day = "2026-09-03", title = "my new job", since = true), wait = 40)
            // The app's own theme wins over the phone's
            com.rr.numio.widgets.ui.ThemeChoice.set(context, com.rr.numio.widgets.ui.ThemeChoice.LIGHT)
            shot("about_light", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 30, tab = 0.922f, at = 0.083f)
            shot("tab_day_light", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN), wait = 30, tab = 0.75f)
            File(out, "screen_about_light.png").let { f ->
                val page = android.graphics.BitmapFactory.decodeFile(f.path).let { it.getPixel(4, it.height / 2) }
                assertEquals("light page on a dark phone", 0xFFF6F4EE.toInt(), page)
            }
            com.rr.numio.widgets.ui.ThemeChoice.set(context, com.rr.numio.widgets.ui.ThemeChoice.PHONE)
            shot("about", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 30, tab = 0.922f, at = 0.083f)
            // With bigger text, like many phones have
            org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
            shot("big_colour", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.STAR).copy(card = false), wait = 30, tab = 0.45f, at = 0.98f)
            shot("big_mute", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.MUTE))
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
            // On its side there must be room for the options too
            if (night) {
                org.robolectric.RuntimeEnvironment.setQualifiers("+w840dp-h390dp-land")
                shot("land_home", com.rr.numio.widgets.ui.MainActivity::class.java)
                org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
                shot("land_home_big", com.rr.numio.widgets.ui.MainActivity::class.java)
                org.robolectric.RuntimeEnvironment.setFontScale(1f)
                shot("land_clocks", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 40, tab = 0.33f, at = 0.045f)
                shot("land_type", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.TYPE))
                shot("land_day", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN))
                shot("land_quote", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.QUOTE))
                org.robolectric.RuntimeEnvironment.setQualifiers("+w800dp-h1280dp-port")
                shot("tablet_home", com.rr.numio.widgets.ui.MainActivity::class.java)
                org.robolectric.RuntimeEnvironment.setQualifiers("+w411dp-h914dp-port")
            }
            // A made-up language with longer words: every text must come from strings.xml, and still fit
            org.robolectric.RuntimeEnvironment.setQualifiers("+en-rXA")
            assertNotEquals("Widgets", context.getString(R.string.widgets))
            shot("long_home", com.rr.numio.widgets.ui.MainActivity::class.java)
            shot("long_clocks", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 40, tab = 0.33f, at = 0.19f)
            shot("long_about", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 30, tab = 0.922f, at = 0.083f)
            shot("long_battery", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.BATTERY))
            shot("long_star", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.STAR), wait = 30, tab = 0.5f)
            shot("long_day", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN))
            shot("long_mute", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.MUTE))
            shot("long_photo", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.PHOTO, "clock").copy(layout = "depth", photos = names.take(1)))
            shot("long_quote", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.QUOTE, "big"))
            shot("long_ask", com.rr.numio.widgets.ui.AskActivity::class.java)
            org.robolectric.RuntimeEnvironment.setQualifiers("+ml")
            assertEquals("മലയാളം", context.getString(R.string.language_name))
            shot("ml_home", com.rr.numio.widgets.ui.MainActivity::class.java)
            shot("ml_about", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 30, tab = 0.922f, at = 0.083f)
            shot("ml_battery", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.BATTERY))
            shot("ml_day", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.COUNTDOWN))
            shot("ml_mute", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.MUTE))
            // Bigger and with a clock in a photo, where there is the least room
            org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
            shot("ml_big_home", com.rr.numio.widgets.ui.MainActivity::class.java)
            shot("ml_big_photo", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.PHOTO, "clock").copy(layout = "depth"))
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
            shot("ml_type", com.rr.numio.widgets.ui.EditActivity::class.java, Look(Kind.TYPE, "pixel"))
            shot("ml_segments", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CLOCK, "segments").copy(dated = true), wait = 30, tab = 0.9f)
            shot("ml_quote", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.QUOTE, "big"))
            org.robolectric.RuntimeEnvironment.setQualifiers("+en-rUS")
            shot("edit_mute", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.MUTE))
            for (k in listOf(Kind.ALARM, Kind.CALC, Kind.TIDE)) shot("edit_$k", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(k))
            shot("edit_camera", com.rr.numio.widgets.ui.EditActivity::class.java, Look.default(Kind.CAMERA))
            shot("edit_moon", com.rr.numio.widgets.ui.EditActivity::class.java, Look(Kind.MOON, "photo", card = false, glow = true, moonName = false))
        } else {
            shot("ask", com.rr.numio.widgets.ui.AskActivity::class.java)
            shot("home", com.rr.numio.widgets.ui.MainActivity::class.java, wait = 300)
            shot("edit_type", com.rr.numio.widgets.ui.EditActivity::class.java, com.rr.numio.widgets.ui.Showcase.of(com.rr.numio.widgets.ui.Group.CLOCKS).first { it.look.style == "pixel" && it.look.kind == Kind.TYPE }.look, wait = 200)
        }
    }

    /** Dates follow the phone's language, and stay as they were in English. */
    @Test fun datesInThePhonesLanguage() {
        val before = Locale.getDefault()
        val day = java.util.GregorianCalendar(2027, 9, 6, 10, 48).time    // Wednesday, 6 October
        fun say(tag: String, vararg patterns: String) = patterns.map { Dates.of(it, day, Locale.forLanguageTag(tag)) }
        for (tag in listOf("en-US", "en-GB", "en-AE")) assertEquals(listOf("Wed", "Wednesday", "Oct", "October", "6 Oct", "6 October"), say(tag, "EEE", "EEEE", "MMM", "MMMM", "d MMM", "d MMMM"))
        // The month alone, and with a day, have another ending in Polish
        assertEquals(listOf("środa", "październik", "6 października"), say("pl", "EEEE", "MMMM", "d MMMM"))
        assertEquals("ŚRODA", Dates.capitals("EEEE", day, Locale.forLanguageTag("pl")))
        try {
            val out = File("build/previews").apply { mkdirs() }
            for (tag in listOf("en", "pl", "de", "ml", "hi", "ar", "ja")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                // The Sketch letters are drawn by hand and have no accents: English there
                assertEquals(tag, "en", Dates.plain().language)
                Now.at(day.time) {
                    val looks = Look.styles(Kind.POSTER).map { Look(Kind.POSTER, it.first) } + listOf("tall", "block", "choko", "pixel", "mono").map { Look(Kind.TYPE, it) } +
                        listOf("side", "badge").map { Look(Kind.TYPE, "tall", layout = it) } + listOf("tearoff", "pill").map { Look.default(Kind.DATE, it) } +
                        listOf("orbit", "quiet", "pocket").map { Look.default(Kind.CLOCK, it) } + Look.default(Kind.CLOCK, "segments").copy(dated = true) + Look.default(Kind.PHOTO, "stamp")
                    val cell = 300; val across = 6
                    val sheet = Bitmap.createBitmap(cell * 2 * across, cell * ((looks.size * 2 + across * 2 - 1) / (across * 2) + 1) , Bitmap.Config.ARGB_8888)
                    Canvas(sheet).apply {
                        drawColor(0xFF465660.toInt())
                        var x = 0; var y = 0
                        for (l in looks) for (w in if (l.kind == Kind.POSTER) listOf(560) else if (l.style in listOf("segments", "pocket", "pill")) listOf(270, 560) else listOf(270)) {
                            if (x + w + 20 > sheet.width) { x = 0; y += cell }
                            drawBitmap(WidgetUpdater.render(context, l, w, 270, false), x + 15f, y + 15f, null); x += w + 30
                        }
                    }
                    File(out, "dates_$tag.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    /** The date beside a wide Segments clock stays away from the edge, also with two digits. */
    @Test fun segmentsDateFits() {
        val look = Look.default(Kind.CLOCK, "segments").copy(dated = true, card = false)
        val out = File("build/previews").apply { mkdirs() }
        for (month in 0 until 12) for ((w, h) in listOf(740 to 350, 740 to 236, 560 to 270)) {
            val pic = Now.at(java.util.GregorianCalendar(2026, month, 28, 20, 48).timeInMillis) { WidgetUpdater.render(context, look, w, h, false) }
            for (x in w - w / 60 until w) for (y in 0 until h) assertTrue("month $month, $w x $h", pic.getPixel(x, y) ushr 24 < 8)
            if (month == 4 && h != 236) Now.at(java.util.GregorianCalendar(2026, month, 28, 20, 48).timeInMillis) { WidgetUpdater.render(context, look.copy(card = true), w, h, false) }
                .let { p -> File(out, "segments_date_$w.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
    }

    /** The wall in the app must show every design, and nothing twice. */
    @Test fun wallShowsEveryDesign() {
        val shown = com.rr.numio.widgets.ui.Group.entries.drop(1).flatMap { com.rr.numio.widgets.ui.Showcase.of(it) }.distinct()
        for (kind in Kind.entries) for ((style, _) in Look.designs(kind))
            assertTrue("$kind $style is missing", shown.any { it.look.kind == kind && it.look.style == style })
        for (g in com.rr.numio.widgets.ui.Group.entries.drop(1)) com.rr.numio.widgets.ui.Showcase.of(g).let { l -> assertEquals(l.size, l.map { it.key }.toSet().size) }
        // The first page is only a taste: every kind once, but not much more
        val first = com.rr.numio.widgets.ui.Showcase.blocks.flatMap { it.shows }
        assertTrue("${first.size}", first.size in 15..25)
        assertEquals(first.size, first.map { it.key }.toSet().size)
        val kinds = (first + com.rr.numio.widgets.ui.Showcase.heroes.map { it.show }).map { it.look.kind }.toSet()
        assertEquals(Kind.entries.toSet(), kinds)
    }

    /** A dark thing cut out of a light wall must not keep a light line around it. */
    @Test fun noLightLineAroundDarkThings() {
        val w = 300; val h = 300
        // Drawn four times too big and made smaller, so the edge is mixed like in a real photo
        val big = Bitmap.createBitmap(w * 4, h * 4, Bitmap.Config.ARGB_8888)
        Canvas(big).apply { drawColor(0xFFF0E6D2.toInt()); drawCircle(600f, 600f, 380f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A1450.toInt() }) }
        val rgb = IntArray(w * h).also { Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(big, w * 2, h * 2, true), w, h, true).getPixels(it, 0, w, 0, 0, w, h) }
        val rub = BooleanArray(w * h) { val x = it % w - 154; val y = it / w - 146; x * x + y * y < 92 * 92 }
        rub[5 * w + 5] = true
        val finder = FrontFinder(w, h, rgb); val none = BooleanArray(w * h)
        val pic = finder.picture(finder.find(rub, none, none))
        // On a black wallpaper nothing may be brighter than the thing itself
        var worst = 0
        for (p in pic) { val a = p ushr 24; worst = maxOf(worst, (p shr 16 and 255) * a / 255) }
        assertTrue("brightest red $worst", worst < 45)
        val area = pic.count { it ushr 24 > 127 }
        assertTrue("area $area", area in 26500..29500)         // pi * 95 * 95 = 28353
        assertEquals(0, pic[5 * w + 5] ushr 24)
    }

    @Test fun askBarColoursStayVisible() {
        val ink = 0xFF191815.toInt()
        assertEquals(Look.CREAM, com.rr.numio.widgets.draw.seenOn(ink, Look.DARK))      // black on black
        assertEquals(ink, com.rr.numio.widgets.draw.seenOn(Look.CREAM, -1))             // cream on white
        assertEquals(Look.AMBER, com.rr.numio.widgets.draw.seenOn(Look.AMBER, Look.DARK))
        giveIcon()
        val out = File("build/previews").apply { mkdirs() }
        for ((style, _) in Look.styles(Kind.ASK)) {
            val pic = WidgetUpdater.render(context, Look(Kind.ASK, style, first = ink, back = Look.DARK, apps = List(4) { context.packageName }), 750, 236)
            File(out, "ask_dark_$style.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Text on a badge or pill must be readable in every colour that can be picked, black included. */
    @Test fun textOnColourIsReadable() {
        val out = File("build/previews").apply { mkdirs() }
        val looks = listOf(
            Look(Kind.TYPE, "tall", second = 0xFF7A2E2A.toInt(), back = Look.AMBER, layout = "badge"),
            Look(Kind.POSTER, "bold"), Look(Kind.DATE, "pill")
        )
        for (base in looks) for ((n, colour) in listOf(0xFF191815, 0xFF1F3A8A, 0xFF7A2E2A, 0xFFFFC21A, 0xFFFFFFFF).withIndex()) {
            val first = colour.toInt()
            val pic = WidgetUpdater.render(context, base.copy(first = first), if (base.kind == Kind.POSTER) 600 else 300, 300)
            File(out, "readable_${base.kind}_$n.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // Along the rows of the badge or pill: enough of the colour, and text that stands out from it
            var clear = 0
            for (y in 0 until pic.height) {
                val row = (0 until pic.width).map { pic.getPixel(it, y) }
                if (row.count { it == first } < pic.width / 8) continue
                val from = row.indexOf(first); val to = row.lastIndexOf(first)
                clear += row.subList(from, to + 1).count {
                    it ushr 24 == 255 && androidx.core.graphics.ColorUtils.calculateContrast(it, first or (255 shl 24)) > 4
                }
            }
            assertTrue("${base.kind} in colour $n: $clear", clear > 300)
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
        fun save(name: String, look: Look, b: Battery = Battery(73, false), w: Int = if (look.kind.wide) 800 else 400, h: Int = 400, small: Boolean = false) {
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
        for (kind in Kind.entries - Kind.POSTER - Kind.QUOTE - Kind.ASK) for ((style, _) in Look.styles(kind)) {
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
        // The little man has a pose for every minute, and never leaves the card
        val loop = Look(Kind.CLOCK, "loop", first = 0xFF191815.toInt(), back = Look.CREAM, seconds = false)
        val sheet = Bitmap.createBitmap(10 * 160, 6 * 160, Bitmap.Config.ARGB_8888)
        for (m in 0..59) {
            val (x, y, w, h) = com.rr.numio.widgets.draw.LoopPoses.boxes[m]
            assertTrue("minute $m", x > -139 && y > -139 && x + w < 139 && y + h < 139)
            val at = java.util.Calendar.getInstance().apply { set(2026, 11, 25, 10, m, 0) }.timeInMillis
            Canvas(sheet).drawBitmap(Now.at(at) { WidgetUpdater.render(context, loop, 156, 156) }, m % 10 * 160f, m / 10 * 160f, null)
        }
        File(File("build/previews").apply { mkdirs() }, "loop.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val cell = Look(Kind.BATTERY, "cell", first = 0xFF191815.toInt(), back = Look.CREAM)
        for ((n, b) in listOf("73" to Battery(73, false), "low" to Battery(9, false), "charging" to Battery(48, true), "full" to Battery(100, true), "one" to Battery(1, false), "unknown" to Battery(null, false)))
            for ((w, h) in listOf(350 to 350, 350 to 521, 350 to 236, 740 to 236)) save("cell_${n}_${w}x$h", cell, b, w, h)
        // A battery from before looks the same after opening and saving it.
        // Only in an almost square space it moves a little, to the real middle
        fun pic(look: Look, w: Int, h: Int) = WidgetUpdater.render(context, look, w, h, battery = Battery(53, false))
        for ((w, h) in listOf(350 to 350, 350 to 521, 350 to 236, 740 to 236, 150 to 236)) for ((shape, _) in Look.SHAPES) for (card in listOf(true, false)) {
            val old = cell.copy(shape = shape, card = card); val new = old.picked(w.toFloat() / h)
            assertTrue("$w $h $shape", new.style in listOf("stand", "side"))
            assertTrue("$w $h $shape", pic(old, w, h).sameAs(pic(new, w, h)))
        }
        assertFalse(pic(cell.copy(style = "stand"), 350, 350).sameAs(pic(cell.copy(style = "side"), 350, 350)))
        for (style in listOf("stand", "side")) for ((w, h) in listOf(350 to 350, 350 to 521, 350 to 236, 740 to 236))
            save("way_${style}_${w}x$h", cell.copy(style = style, first = Look.CREAM, card = false), Battery(53, false), w, h)
        val symbol = Look(Kind.BATTERY, "symbol", first = 0xFF191815.toInt(), back = Look.CREAM, shape = Look.SHAPE_SQUARE)
        for ((n, b) in listOf("53" to Battery(53, false), "low" to Battery(9, false), "charging" to Battery(48, true), "full" to Battery(100, true), "unknown" to Battery(null, false)))
            save("symbol_$n", symbol, b, 236, 236)
        save("symbol_clear", symbol.copy(first = Look.CREAM, card = false), Battery(53, true), 236, 236)
        save("BATTERY_tank_low", Look(Kind.BATTERY, "tank"), Battery(12, false))
        save("BATTERY_tank_full", Look(Kind.BATTERY, "tank", back = Look.CREAM), Battery(100, true))
        save("BATTERY_petals_full", Look(Kind.BATTERY, "petals", back = Look.CREAM), Battery(100, true))
        save("BATTERY_dots_unknown", Look(Kind.BATTERY, "dots"), Battery(null, false))
    }
}
