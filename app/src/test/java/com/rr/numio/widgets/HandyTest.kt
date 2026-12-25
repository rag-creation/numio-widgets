package com.rr.numio.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.rr.numio.widgets.draw.AlarmRenderer
import com.rr.numio.widgets.draw.CalcRenderer
import com.rr.numio.widgets.draw.TideRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Calendar
import kotlin.math.abs
import kotlin.random.Random

/** The calculator, the next alarm and TIDE. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class HandyTest {
    private val context get() = RuntimeEnvironment.getApplication()

    private fun save(name: String, pic: Bitmap) {
        val page = Bitmap.createBitmap(pic.width, pic.height, Bitmap.Config.ARGB_8888)
        Canvas(page).apply { drawColor(0xFF4A5A5E.toInt()); drawBitmap(pic, 0f, 0f, null) }
        File(File("build/previews").apply { mkdirs() }, "$name.png").outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Presses keys, separated by spaces, or one by one when there are none. */
    private fun press(keys: String, from: Calc = Calc()): Calc {
        var calc = from; var i = 0
        while (i < keys.length) {
            val key = Calc.KEYS.first { keys.startsWith(it, i) }
            calc = calc.press(key); i += key.length
        }
        return calc
    }

    private fun answer(keys: String) = press("$keys=").outcome().replace('–', '-')

    @Test fun sums() {
        for ((keys, right) in listOf(
            "2+3" to "5", "0.1+0.2" to "0.3", "1÷3" to "0.333333333333333", "2÷3" to "0.666666666666667", "1÷3×3" to "1",
            "2+3×4" to "14", "-2×3" to "-6", "2×-3" to "-6", "5÷2" to "2.5", "10-4-3" to "3", "100÷10÷5" to "2", "7-10" to "-3",
            "50%" to "0.5", "50+10%" to "50.1", "2×3%" to "0.06",
            "9007199254740993-9007199254740992" to "1", "99999999×99999999" to "9999999800000001",
            "10000000000000×1000000000000" to "1E25", "1÷10000000" to "1E-7", ".5+.5" to "1", "007" to "7", "1.50" to "1.5",
            "1000000×0.001" to "1000", "19.99×3" to "59.97", "-5" to "-5", "0×5" to "0", "0.000001×1" to "0.000001"
        )) assertEquals(keys, right, answer(keys))
        // The bracket key opens and closes, and = closes what is still open
        assertEquals("20", answer("()2+3()×4"))
        assertEquals("14", answer("2×()3+4"))
        assertEquals("14", answer("2()3+4"))
        assertEquals("(2+3)×4", press("()2+3()4").sum())
    }

    @Test fun keysFixTypingMistakes() {
        assertEquals("5–", press("5+-").sum())
        assertEquals("5+", press("5×-+").sum())
        assertEquals("1.23", press("1.2.3").sum())
        assertEquals("", press("+").sum()); assertEquals("", press("%").sum()); assertEquals("", press("÷").sum())
        assertEquals("5%", press("5%%").sum())
        assertEquals("5%×2", press("5%2").sum())
        assertEquals("5", press("05").sum())
        assertEquals("0.5", press("0.5").sum())
        assertEquals("1", press("12⌫").sum())
        assertEquals("", press("⌫⌫").sum())
        assertEquals("", press("12+3=AC").sum())
        // = with nothing to work out changes nothing
        assertEquals(press("5+"), press("5+="))
        assertEquals(Calc(), press("="))
        // No answer is shown that only repeats what is typed
        assertEquals("", press("12").outcome()); assertEquals("", press("12.").outcome())
        assertEquals("15", press("12+3").outcome())
    }

    @Test fun carriesOnFromTheAnswer() {
        assertEquals("8", press("2+3=+3=").outcome())
        assertEquals("5+3", press("2+3=+3").sum())
        // With all its digits, not only the ones that can be seen
        assertEquals("1", press("1÷3=×3=").outcome())
        assertEquals("–3", press("7-10=").outcome()); assertEquals("–6", press("7-10=×2=").outcome())
        // A number starts again
        assertEquals("4", press("2+3=4").sum())
        assertEquals("0.", press("2+3=.").sum())
        // Pressing = again does nothing, and the answer goes away in one ⌫
        assertEquals(press("2+3="), press("2+3=="))
        assertEquals("2+", press("2+3=⌫").sum())
        assertEquals("", press("2+3=+⌫⌫").sum())
        assertEquals("0.05", press("2+3=%=").outcome())
    }

    @Test fun impossibleSums() {
        val wrong = press("5÷0=")
        assertTrue(wrong.error)
        assertEquals("", press("5÷0").outcome())
        // The next key just goes on
        assertEquals("1", press("⌫5=", wrong).outcome())
        // Growing forever ends in a message, not in a full memory
        var big = press("999999999×999999999=")
        repeat(400) { big = big.press("×"); repeat(9) { big = big.press("9") }; big = big.press("=") }
        assertTrue(big.error)
        assertTrue(press("1".repeat(200)).typed.length <= 40)
    }

    /** Fingers do strange things: nothing may crash, and what is stored comes back the same. */
    @Test fun anyKeysInAnyOrder() {
        val random = Random(5)
        repeat(3000) {
            var calc = Calc()
            repeat(40) {
                calc = calc.press(Calc.KEYS[random.nextInt(Calc.KEYS.size)])
                calc.sum(); calc.outcome()
                assertEquals(calc, Calc.fromJson(calc.toJson()))
            }
        }
        // Against Kotlin's own whole numbers
        repeat(3000) {
            val a = random.nextLong(1, 1_000_000); val b = random.nextLong(1, 1_000_000); val c = random.nextLong(1, 1000)
            assertEquals("${a * c + b}", answer("$a×$c+$b")); assertEquals("${a - b * c}", answer("$a-$b×$c")); assertEquals("${(a - b) * c}", answer("()$a-$b()×$c"))
        }
        assertEquals(Calc(), Calc.fromJson(null)); assertEquals(Calc(), Calc.fromJson("rubbish"))
        assertEquals(Calc(), Calc.fromJson("""{"typed":"1","answer":"","result":"x"}"""))
    }

    /** The keys that are drawn and the keys that are touched must be in the same places. */
    @Test @Config(sdk = [26, 35]) fun calculatorKeysAreWhereTheyAreDrawn() {
        val look = Look.default(Kind.CALC)
        for ((w, h) in listOf(900 to 1050, 700 to 700, 1000 to 640)) {
            val activity = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
            val root = WidgetUpdater.views(context, look, w, h).apply(activity, FrameLayout(activity))
            activity.setContentView(root, ViewGroup.LayoutParams(w, h))
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            for (i in Calc.KEYS.indices) {
                val v = root.findViewById<View>(context.resources.getIdentifier("key_$i", "id", context.packageName))
                assertNotNull("key $i", v.contentDescription)
                var x = v.width / 2f; var y = v.height / 2f; var at: View = v
                while (at !== root) { x += at.left; y += at.top; at = at.parent as View }
                assertTrue("key $i across", abs(x - w * (CalcRenderer.SIDE + (i % 4 + 0.5f) * CalcRenderer.KEY_W)) < 3f)
                assertTrue("key $i down", abs(y - h * (CalcRenderer.TOP + CalcRenderer.SHOW + (i / 4 + 0.5f) * CalcRenderer.KEY_H)) < 5f)
            }
            val show = root.findViewById<View>(R.id.calc_show)
            assertTrue(abs(show.height - h * CalcRenderer.SHOW) < 3f && abs(show.top - h * CalcRenderer.TOP) < 3f)
            val pic = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); root.draw(Canvas(pic))
            save("calc_real_${android.os.Build.VERSION.SDK_INT}_${w}x$h", pic)
            activity.finish()
        }
    }

    @Test fun eachCalculatorKeepsItsOwnSum() {
        fun tap(id: Int, key: String) = CalcReceiver().onReceive(context, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(CalcReceiver.KEY, key))
        for (k in listOf("1", "2", "+", "3")) tap(71, k)
        for (k in listOf("9", "×", "9", "=")) tap(72, k)
        assertEquals("15", CalcStore.get(context, 71).outcome()); assertEquals("81", CalcStore.get(context, 72).outcome())
        CalcStore.remove(context, intArrayOf(71))
        assertEquals(Calc(), CalcStore.get(context, 71)); assertEquals("81", CalcStore.get(context, 72).outcome())
    }

    @Test fun drawCalculators() {
        val base = Look.default(Kind.CALC)
        for ((n, l) in listOf("card" to base, "dark" to base.copy(first = Look.AMBER, back = 0xFF0F0F0E.toInt()), "clear" to base.copy(card = false, first = Look.CREAM), "see" to base.copy(seeThrough = true)))
            for ((s, keys) in listOf("empty" to "", "typing" to "1250×3+75", "done" to "1250×3+75=", "long" to "123456789×987654321+55555.123-4", "wrong" to "5÷0=", "big" to "99999999999×99999999999="))
                if (n == "card" || s == "typing") save("calc_${n}_$s", CalcRenderer.render(context, 800, 930, l, press(keys)))
        save("calc_small", CalcRenderer.render(context, 420, 420, base, press("12+3")))
        save("calc_wide", CalcRenderer.render(context, 1000, 560, base, press("12+3")))
    }

    private fun at(day: Int, hour: Int, minute: Int): Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, day, hour, minute) }

    @Test fun nextAlarmInWords() {
        val now = at(25, 22, 42)
        fun day(c: Calendar) = NextAlarm.day(c.timeInMillis, now)
        assertEquals("Today", day(at(25, 23, 0))); assertEquals("Tomorrow", day(at(26, 5, 30))); assertEquals("Tomorrow", day(at(26, 23, 59)))
        assertEquals("Sunday", day(at(27, 6, 0))); assertEquals("Thursday", day(at(31, 6, 0))); assertEquals("1 Jan", day(at(32, 6, 0)))
        fun wait(c: Calendar, seconds: Int = 0) = NextAlarm.wait(c.timeInMillis, now.timeInMillis + seconds * 1000)
        assertEquals("in 6 h 48 min", wait(at(26, 5, 30))); assertEquals("in 6 h 48 min", wait(at(26, 5, 30), 40))
        assertEquals("in 18 min", wait(at(25, 23, 0))); assertEquals("in 1 h", wait(at(25, 23, 42))); assertEquals("now", wait(at(25, 22, 42)))
        assertEquals("", wait(at(27, 6, 0)))
    }

    @Test fun nextAlarmOfThePhone() {
        val manager = context.getSystemService(AlarmManager::class.java)
        assertNull(NextAlarm.time(context))
        val show = PendingIntent.getActivity(context, 1, Intent(context, com.rr.numio.widgets.ui.MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val time = System.currentTimeMillis() + 3_600_000
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(time, show), PendingIntent.getBroadcast(context, 2, Intent(context, TickReceiver::class.java), PendingIntent.FLAG_IMMUTABLE))
        assertEquals(time, NextAlarm.time(context))
        // One that is already over isn't the next one
        assertNull(Now.at(time + 1000) { NextAlarm.time(context) })
    }

    @Test fun drawNextAlarms() {
        val now = at(25, 22, 42).timeInMillis
        val base = Look.default(Kind.ALARM)
        for ((n, t) in listOf("tomorrow" to at(26, 5, 30), "late" to at(26, 22, 58), "wednesday" to at(30, 10, 45), "none" to null))
            for ((hn, hours) in listOf("12" to Look.HOURS_12, "24" to Look.HOURS_24))
                for ((w, h, small) in listOf(Triple(350, 350, false), Triple(350, 521, false), Triple(350, 236, false), Triple(740, 236, false), Triple(150, 236, true), Triple(350, 110, true)))
                    save("alarm_${n}_${hn}_${w}x$h", Now.at(now) { AlarmRenderer.render(context, w, h, base.copy(hours = hours), t?.timeInMillis, small) })
        for ((shape, _) in Look.SHAPES) save("alarm_shape_$shape", Now.at(now) { AlarmRenderer.render(context, 350, 350, base.copy(shape = shape, hours = Look.HOURS_12), at(26, 5, 30).timeInMillis) })
        save("alarm_clear", Now.at(now) { AlarmRenderer.render(context, 350, 350, base.copy(card = false, first = Look.CREAM), at(26, 5, 30).timeInMillis) })
    }

    @Test fun drawTide() {
        for ((style, _) in Look.styles(Kind.TIDE)) for (hour in listOf(0, 4, 7, 12, 16, 20, 23)) for ((w, h) in listOf(740 to 350, 350 to 350, 740 to 160))
            save("tide_${style}_${"%02d".format(hour)}_${w}x$h", TideRenderer.render(context, w, h, Look.default(Kind.TIDE, style), if (hour == 0) 0 else hour * 97, at(25, hour, 20)))
        save("tide_amber", TideRenderer.render(context, 740, 350, Look.default(Kind.TIDE).copy(first = Look.AMBER, back = Look.DARK), 1234, at(25, 12, 0)))
    }

    /** The real game screen: starts by holding, pauses when something comes in front. */
    @Test @Config(sdk = [35], qualifiers = "w411dp-h914dp-xhdpi") fun tideCanBePlayed() {
        val looper = Shadows.shadowOf(android.os.Looper.getMainLooper())
        val control = Robolectric.buildActivity(com.rr.numio.widgets.tide.TideActivity::class.java).setup()
        val v = control.get().window.decorView
        fun wait(ms: Long) = repeat((ms / 16).toInt()) { Thread.sleep(4); looper.idleFor(java.time.Duration.ofMillis(16)) }
        fun shot(name: String): Bitmap { val p = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(p)); save("tide_screen_$name", p); return p }
        fun touch(action: Int) = android.os.SystemClock.uptimeMillis().let { t -> android.view.MotionEvent.obtain(t, t, action, v.width / 2f, v.height * 0.7f, 0).also { e -> v.dispatchTouchEvent(e) } }
        wait(600); val start = shot("start")
        touch(android.view.MotionEvent.ACTION_DOWN); wait(500); val playing = shot("playing")
        println("moves: ${!start.sameAs(playing)}")
        touch(android.view.MotionEvent.ACTION_UP)
        wait(200)
        control.pause(); control.resume(); wait(100); shot("paused")
        control.pause().stop().destroy()
        // Let its last frame go by: Compose would keep waiting for it in the tests that come after
        wait(500)
    }
}
