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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

    /** Anything on the keys that changes while they are touched makes the home screen lose presses when typing fast. */
    @Test fun keysDoNotChangeWhenTouched() {
        val calc = android.view.LayoutInflater.from(context).inflate(R.layout.widget_calc, FrameLayout(context), false)
        for (id in listOf(R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4, R.id.key_5, R.id.key_6, R.id.key_7, R.id.key_8, R.id.key_9,
            R.id.key_10, R.id.key_11, R.id.key_12, R.id.key_13, R.id.key_14, R.id.key_15, R.id.key_16, R.id.key_17, R.id.key_18, R.id.key_19)) {
            val key = calc.findViewById<View>(id)
            assertNull(key.background); assertNull(key.foreground); assertNull(key.stateListAnimator)
        }
    }

    /** Long sums go on, and at the very end the calculator says that it is full instead of ignoring keys. */
    @Test fun longSums() {
        val many = List(12) { "123456789" }.joinToString("+")
        assertEquals("1481481468", answer(many))
        val packed = press("1".repeat(Calc.LONGEST))
        assertEquals(Calc.LONGEST, packed.typed.length); assertTrue(!packed.full)
        val more = packed.press("5")
        assertEquals(packed.typed, more.typed); assertEquals("No more room", more.outcome())
        assertEquals("No more room", Calc.fromJson(more.toJson()).outcome())
        assertTrue(!more.press("⌫").full); assertTrue(!more.press("=").full); assertEquals(Calc(), more.press("AC"))
        val look = Look.default(Kind.CALC)
        save("calc_long", CalcRenderer.render(context, 520, 600, look, press(many))); save("calc_full", CalcRenderer.render(context, 520, 600, look, more))
    }

    /** Text typed in the Ask bar waits while the apps are picked, but only once and only for that widget. */
    @Test fun askBarKeepsWhatWasTyped() {
        val draft = com.rr.numio.widgets.ui.AskActivity.Draft
        draft.keep(7, "buy milk")
        assertEquals("buy milk", draft.take(7))
        assertEquals("", draft.take(7))
        draft.keep(7, "buy milk")
        assertEquals("", draft.take(8))
        assertEquals("", draft.take(7))
        draft.keep(7, "buy milk")
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMinutes(6))
        assertEquals("", draft.take(7))
    }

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
        assertEquals(Calc.LONGEST, press("1".repeat(300)).typed.length)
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

    /** The clocks in which something moves: every size, card and hour that could go wrong. */
    @Test fun drawMovingClocks() {
        for (style in listOf("fill", "sun", "windows", "stairs", "echo", "over", "line")) {
            val base = Look.default(Kind.CLOCK, style).copy(hours = Look.HOURS_24)
            fun shot(name: String, look: Look, time: Calendar, w: Int = 350, h: Int = 350, small: Boolean = false) =
                com.rr.numio.widgets.draw.ClockRenderer.render(context, w, h, look, small, time).also { save("mc_${style}_$name", it) }
            for ((h, m) in listOf(10 to 26, 0 to 0, 6 to 5, 13 to 47, 17 to 58, 23 to 39)) shot("t%02d%02d".format(h, m), base, at(26, h, m))
            shot("wide", base, at(26, 14, 38), 740, 350); shot("low", base, at(26, 14, 38), 740, 160); shot("tall", base, at(26, 14, 38), 350, 521)
            shot("small", base, at(26, 14, 38), 150, 236, true); shot("smallsquare", base, at(26, 14, 38), 150, 150, true); shot("flat", base, at(26, 14, 38), 350, 110, true)
            shot("clear", base.copy(card = false, first = Look.AMBER), at(26, 9, 38)); shot("cleartall", base.copy(card = false, first = Look.AMBER), at(26, 9, 38), 350, 521)
            shot("see", base.copy(seeThrough = true), at(26, 9, 38)); shot("forest", base.copy(back = Look.FOREST), at(26, 9, 38)); shot("ink", base.copy(first = Look.CREAM, back = Look.BLACK), at(26, 9, 38))
            shot("cream", base.copy(first = Look.BLACK, back = Look.CREAM), at(26, 9, 38)); shot("same", base.copy(first = Look.CREAM, back = Look.CREAM), at(26, 9, 38))
            // The user's own wallpaper: golden, without a card, in red
            for ((n, sz) in listOf("tall" to (350 to 521), "wide" to (540 to 521))) com.rr.numio.widgets.draw.ClockRenderer.render(context, sz.first, sz.second, base.copy(card = false, first = 0xFFE0342B.toInt(), second = Look.CREAM), false, at(26, 11, 48)).let { pic ->
                val page = Bitmap.createBitmap(pic.width, pic.height, Bitmap.Config.ARGB_8888); Canvas(page).apply { drawColor(0xFFBFA017.toInt()); drawBitmap(pic, 0f, 0f, null) }
                save("mc_${style}_gold$n", page)
            }
            shot("circle", base.copy(shape = Look.SHAPE_CIRCLE), at(26, 9, 38)); shot("flower", base.copy(shape = Look.SHAPE_FLOWER), at(26, 9, 38)); shot("h12", base.copy(hours = Look.HOURS_12), at(26, 21, 5))
            // No two minutes may look the same
            var before: Bitmap? = null
            for (m in 0 until 60) com.rr.numio.widgets.draw.ClockRenderer.render(context, 200, 200, base, false, at(26, 8, m)).also { pic -> before?.let { assertTrue("$style $m", !it.sameAs(pic)) }; before = pic }
        }
        for (d in 0 until 5) save("mc_digits_$d", com.rr.numio.widgets.draw.ClockRenderer.render(context, 350, 350, Look.default(Kind.CLOCK, "line").copy(hours = Look.HOURS_24), false, at(26, listOf(1, 23, 4, 6, 8)[d], listOf(23, 45, 56, 57, 59)[d])))
    }

    /** Nothing of the old minutes may show between or inside the digits of the time now. */
    @Test fun echoLeavesNoPiecesBehind() {
        val red = 0xFFFF0000.toInt()
        for (look in listOf(Look.default(Kind.CLOCK, "echo").copy(first = red, back = Look.BLACK, hours = Look.HOURS_24), Look.default(Kind.CLOCK, "echo").copy(first = red, card = false, hours = Look.HOURS_24)))
            for ((w, h) in listOf(350 to 350, 740 to 350, 350 to 521)) for (m in 0 until 60) {
                val pic = com.rr.numio.widgets.draw.ClockRenderer.render(context, w, h, look, false, at(26, 12, m))
                fun isRed(p: Int) = android.graphics.Color.alpha(p) > 40 && android.graphics.Color.red(p) - android.graphics.Color.green(p) > 40
                fun isTime(p: Int) = android.graphics.Color.alpha(p) > 200 && android.graphics.Color.green(p) > 200
                val lines = (0 until h).map { y -> (0 until w).map { x -> pic.getPixel(x, y) } }
                val top = lines.indexOfFirst { row -> row.any(::isTime) }
                val lastRed = lines.indexOfLast { row -> row.any(::isRed) }
                assertTrue("12:$m at $w×$h: red to $lastRed, time from $top", lastRed in 1 until top)
            }
    }

    /** Taps switch the light on and off, and the widget follows when something else does it. */
    @Test fun flashlight() {
        val main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        fun tap() { TorchReceiver().onReceive(context, Intent()); main.idleFor(java.time.Duration.ofSeconds(1)) }
        // No flash: only a message
        tap(); assertTrue(!Torch.isOn)
        val manager = context.getSystemService(android.hardware.camera2.CameraManager::class.java)
        val back = org.robolectric.shadows.ShadowCameraCharacteristics.newCameraCharacteristics()
        org.robolectric.Shadows.shadowOf(back).apply {
            set(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE, true)
            set(android.hardware.camera2.CameraCharacteristics.LENS_FACING, android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK)
        }
        org.robolectric.Shadows.shadowOf(manager).addCamera("0", back)
        val look = Look.default(Kind.TORCH)
        val off = WidgetUpdater.render(context, look, 200, 260); save("button_torch_off", off)
        tap(); assertTrue(Torch.isOn); assertTrue(org.robolectric.Shadows.shadowOf(manager).getTorchMode("0"))
        val on = WidgetUpdater.render(context, look, 200, 260); save("button_torch_on", on); assertTrue(!on.sameAs(off))
        save("button_torch_amber", WidgetUpdater.render(context, look.copy(back = Look.AMBER), 200, 260))
        save("button_torch_clear", WidgetUpdater.render(context, look.copy(card = false, first = Look.CREAM), 200, 260))
        File("build/previews/widget_torch_preview.png").outputStream().use { WidgetUpdater.render(context, look, 300, 300).compress(Bitmap.CompressFormat.PNG, 100, it) }
        tap(); assertTrue(!Torch.isOn); assertTrue(!org.robolectric.Shadows.shadowOf(manager).getTorchMode("0"))
    }

    /** Every number comes about as often, and a roll ends on it, lying flat. */
    @Test fun diceIsFair() {
        val count = IntArray(7)
        repeat(60_000) { count[Dice.number()]++ }
        for (n in 1..6) assertTrue("$n came ${count[n]} times", count[n] in 9_500..10_500)
        for (n in 1..6) repeat(50) {
            val faces = Dice.faces(n)
            assertEquals(n, faces.last()); assertEquals(6, faces.size)
            assertTrue("$faces", faces.zipWithNext().all { (a, b) -> a != b } && faces.all { it in 1..6 })
        }
        assertEquals(450f, Dice.angle(Dice.ROLL), 0.01f)
        assertEquals(5, com.rr.numio.widgets.draw.DiceRenderer.face(450f))
        for (i in 1..Dice.ROLL) assertTrue(Dice.angle(i) > Dice.angle(i - 1))
    }

    /** A tap saves a number and shows it, and each dice keeps its own. */
    @Test fun diceRolls() {
        val manager = AppWidgetManager.getInstance(context)
        val id = org.robolectric.Shadows.shadowOf(manager).createWidget(DiceWidget::class.java, R.layout.widget_picture)
        assertEquals(5, DiceStore.get(context, id))
        val seen = mutableSetOf<Int>()
        repeat(8) {
            val over = java.util.concurrent.CountDownLatch(1)
            Dice.roll(context, id) { over.countDown() }
            assertTrue(over.await(30, java.util.concurrent.TimeUnit.SECONDS))
            assertTrue(!Dice.isRolling(id))
            val n = DiceStore.get(context, id); seen += n
            // The quick pictures of a roll don't arrive in Robolectric, so draw everything once
            val drawn = java.util.concurrent.CountDownLatch(1)
            WidgetUpdater.updateAllAsync(context) { drawn.countDown() }
            assertTrue(drawn.await(30, java.util.concurrent.TimeUnit.SECONDS))
            val shown = org.robolectric.Shadows.shadowOf(manager).getViewFor(id).findViewById<View>(R.id.widget_image)
            assertEquals("Dice, $n. Tap to roll", shown.contentDescription)
        }
        assertTrue("$seen", seen.size > 1)
        DiceStore.remove(context, intArrayOf(id))
        assertEquals(5, DiceStore.get(context, id))
    }

    /** All six moods, and a whole roll. */
    @Test fun drawDice() {
        val render = com.rr.numio.widgets.draw.DiceRenderer
        val man = Look.default(Kind.DICE); val classic = Look.default(Kind.DICE, "classic")
        val looks = listOf(man, man.copy(back = Look.DARK), man.copy(back = Look.CREAM), man.copy(card = false), man.copy(back = Look.AMBER, shape = Look.SHAPE_CIRCLE), classic, classic.copy(first = Look.BLACK, back = Look.AMBER, shape = Look.SHAPE_FLOWER))
        val sheet = Bitmap.createBitmap(6 * 300, looks.size * 300, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        looks.forEachIndexed { row, look -> for (n in 1..6) c.drawBitmap(render.render(290, 290, look, n), (n - 1) * 300f, row * 300f, null) }
        save("dice_moods", sheet)
        val roll = Bitmap.createBitmap(6 * 300, 12 * 300, Bitmap.Config.ARGB_8888)
        val faces = Dice.faces(6)
        listOf(man, classic).forEachIndexed { half, look -> for (i in 0 until Dice.ROLL) {
            val a = Dice.angle(i)
            Canvas(roll).drawBitmap(render.render(290, 290, look, faces[render.face(a)], angle = a), i % 6 * 300f, (half * 6 + i / 6) * 300f, null)
        } }
        save("dice_roll", roll)
        val big = Bitmap.createBitmap(1800, 1200, Bitmap.Config.ARGB_8888)
        listOf(man, man.copy(back = Look.CREAM), man.copy(back = Look.AMBER)).forEachIndexed { i, look -> for ((y, n) in listOf(1, 5).withIndex()) Canvas(big).drawBitmap(render.render(590, 590, look, n), i * 600f, y * 600f, null) }
        save("dice_big", big)
        save("dice_wide", render.render(700, 330, man, 1)); save("dice_tall", render.render(330, 560, man, 6)); save("dice_one", render.render(150, 200, man, 4, small = true))
        // Straight on the wallpaper nothing may be cut off, not even while he jumps
        for (n in 1..6) for (hop in listOf(0f, 12f)) noneAtTheEdge("$n $hop", render.render(300, 300, man.copy(card = false), n, hop = hop))
        for (i in 0 until 90 step 5) for (look in listOf(man, classic)) noneAtTheEdge("${look.style} $i", render.render(300, 300, look.copy(card = false), 6, angle = i.toFloat()))
        File("build/previews/widget_dice_preview.png").outputStream().use { render.render(300, 300, man, 5).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun noneAtTheEdge(name: String, pic: Bitmap) {
        for (i in 0 until pic.width) for ((x, y) in listOf(i to 0, i to pic.height - 1, 0 to i, pic.width - 1 to i))
            assertEquals("$name at $x,$y", 0, android.graphics.Color.alpha(pic.getPixel(x, y)))
    }

    /** The app icon as Android draws it, and its one-colour version. */
    @Test fun appIcon() {
        for ((name, id) in listOf("icon" to R.drawable.ic_launcher_widgets, "icon_mono" to R.drawable.ic_launcher_widgets_mono)) {
            val pic = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888)
            context.getDrawable(id)!!.apply { setBounds(0, 0, 432, 432); draw(Canvas(pic)) }
            save(name, pic)
            // Launchers may cut off everything outside the middle circle
            for (x in 0 until 432) for (y in 0 until 432) if (android.graphics.Color.alpha(pic.getPixel(x, y)) > 0)
                assertTrue("$name $x $y", kotlin.math.hypot(x - 216.0, y - 216.0) < 144)
        }
    }

    /** For the widget list of the launcher, copied to res/drawable-nodpi. */
    @Test fun drawPreviews() {
        val out = File("build/previews").apply { mkdirs() }
        val alarm = Now.at(at(25, 22, 42).timeInMillis) { AlarmRenderer.render(context, 300, 300, Look.default(Kind.ALARM).copy(hours = Look.HOURS_24), at(26, 6, 30).timeInMillis) }
        for ((n, pic) in listOf("alarm" to alarm, "calc" to CalcRenderer.render(context, 520, 600, Look.default(Kind.CALC), press("12×8")),
            "tide" to TideRenderer.render(context, 600, 300, Look.default(Kind.TIDE), 0, at(25, 14, 0))))
            File(out, "widget_${n}_preview.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun drawTide() {
        for ((style, _) in Look.styles(Kind.TIDE)) for (hour in listOf(0, 4, 7, 12, 16, 20, 23)) for ((w, h) in listOf(740 to 350, 350 to 350, 740 to 160))
            save("tide_${style}_${"%02d".format(hour)}_${w}x$h", TideRenderer.render(context, w, h, Look.default(Kind.TIDE, style), if (hour == 0) 0 else hour * 97, at(25, hour, 20)))
        save("tide_amber", TideRenderer.render(context, 740, 350, Look.default(Kind.TIDE).copy(first = Look.AMBER, back = Look.DARK), 1234, at(25, 12, 0)))
    }
}
