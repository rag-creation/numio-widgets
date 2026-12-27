package com.rr.numio.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import com.rr.numio.widgets.draw.AlarmRenderer
import com.rr.numio.widgets.draw.AskRenderer
import com.rr.numio.widgets.draw.BatteryRenderer
import com.rr.numio.widgets.draw.ButtonRenderer
import com.rr.numio.widgets.draw.CalcRenderer
import com.rr.numio.widgets.draw.ClockRenderer
import com.rr.numio.widgets.draw.CountdownRenderer
import com.rr.numio.widgets.draw.DayRenderer
import com.rr.numio.widgets.draw.DiceRenderer
import com.rr.numio.widgets.draw.LoopPoses
import com.rr.numio.widgets.draw.MoonRenderer
import com.rr.numio.widgets.draw.PhotoRenderer
import com.rr.numio.widgets.draw.PosterRenderer
import com.rr.numio.widgets.draw.QuoteRenderer
import com.rr.numio.widgets.draw.StarRenderer
import com.rr.numio.widgets.draw.TideRenderer
import com.rr.numio.widgets.draw.TypeClockRenderer
import com.rr.numio.widgets.tide.TideActivity
import com.rr.numio.widgets.tide.TideScore
import com.rr.numio.widgets.ui.AskActivity
import com.rr.numio.widgets.ui.EditActivity
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Draws widgets and keeps them fresh. */
object WidgetUpdater {

    private val worker = Executors.newSingleThreadExecutor()

    fun provider(kind: Kind): Class<*> = when (kind) {
        Kind.POSTER -> PosterWidget::class.java
        Kind.TYPE -> TypeWidget::class.java
        Kind.CLOCK -> ClockWidget::class.java
        Kind.BATTERY -> BatteryWidget::class.java
        Kind.MOON -> MoonWidget::class.java
        Kind.YEAR -> YearWidget::class.java
        Kind.DATE -> DateWidget::class.java
        Kind.STAR -> StarWidget::class.java
        Kind.COUNTDOWN -> CountdownWidget::class.java
        Kind.PHOTO -> PhotoWidget::class.java
        Kind.QUOTE -> QuoteWidget::class.java
        Kind.MUTE -> MuteWidget::class.java
        Kind.CAMERA -> CameraWidget::class.java
        Kind.TORCH -> TorchWidget::class.java
        Kind.ALARM -> AlarmWidget::class.java
        Kind.CALC -> CalcWidget::class.java
        Kind.DICE -> DiceWidget::class.java
        Kind.TIDE -> TideWidget::class.java
        Kind.ASK -> AskWidget::class.java
    }

    fun ids(c: Context, kind: Kind): IntArray =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, provider(kind)))

    /** The kind of a widget id, or null if it isn't one of ours. */
    fun kindOf(c: Context, id: Int): Kind? {
        val p = AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider ?: return null
        if (p.packageName != c.packageName) return null
        return Kind.entries.firstOrNull { provider(it).name == p.className }
    }

    /** What each slow widget (moon, year, date) showed last, so the minute tick can leave it alone. */
    private val drawnFor = ConcurrentHashMap<Int, String>()

    /**
     * Redraw everything on a background thread; [done] is always called.
     * With [tick], widgets that change once a day are redrawn only when the hour has changed.
     */
    fun updateAllAsync(c: Context, tick: Boolean = false, done: () -> Unit = {}) {
        val app = c.applicationContext
        worker.execute {
            try {
                val now = System.currentTimeMillis()
                val coming = if (tick) Minute.soon(now) else null
                // First, so the next minute still comes even if a drawing fails
                scheduleTick(app, coming)
                if (coming == null) {
                    draw(app, tick).forEach { it.show(app) }
                } else {
                    // Draw the coming minute now, then show it the moment the clock changes
                    val ready = Now.at(coming) { draw(app, tick = true, Kind.entries - SWITCHES) }
                    val wait = coming - System.currentTimeMillis()
                    if (wait in 1..Minute.LENGTH) Thread.sleep(wait)
                    val late = System.currentTimeMillis() - coming
                    // The phone slept, or its clock was changed: those pictures are no longer true
                    if (late in 0 until Minute.LENGTH) ready.forEach { it.show(app) }
                    else draw(app, tick = false).forEach { it.show(app) }
                    // Not drawn early: it may have been tapped while waiting
                    showSwitches(app, tick = true)
                }
            } finally {
                done()
            }
        }
    }

    /** Shows right away if the sound or the light is on. Not in turn with the drawing, so that a tap never has to wait. */
    fun showSwitches(c: Context, tick: Boolean = false) = draw(c, tick, SWITCHES).forEach { it.show(c) }

    private val SWITCHES = listOf(Kind.MUTE, Kind.TORCH)

    /** Only what stands above the keys of a calculator, so that it follows quick fingers. */
    fun showCalc(c: Context, id: Int) {
        val look = LookStore.get(c, id)?.takeIf { it.kind == Kind.CALC } ?: Look.default(Kind.CALC)
        val (w, h) = pixels(c, id, Kind.CALC)
        AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id, RemoteViews(c.packageName, R.layout.widget_calc).apply { calcShow(c, this, w, h, look, CalcStore.get(c, id)) })
    }

    private fun calcShow(c: Context, views: RemoteViews, w: Int, h: Int, look: Look, calc: Calc) {
        views.setImageViewBitmap(R.id.calc_show, CalcRenderer.display(c, w, h, look, calc))
        views.setContentDescription(R.id.calc_show, describe(calc))
    }

    private fun describe(calc: Calc) = "Calculator, ${calc.sum().ifEmpty { "0" }}" + calc.outcome().let { if (it.isEmpty()) "" else if (calc.error || calc.full) ". $it" else " equals $it" }

    /** A dice that lies still, with the number it has now. */
    fun showDice(c: Context, id: Int) {
        val look = LookStore.get(c, id)?.takeIf { it.kind == Kind.DICE } ?: Look.default(Kind.DICE)
        val (w, h) = pixels(c, id, Kind.DICE)
        val number = DiceStore.get(c, id)
        AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id, RemoteViews(c.packageName, R.layout.widget_picture).apply {
            setImageViewBitmap(R.id.widget_image, DiceRenderer.render(w, h, look, number, isSmall(c, id, Kind.DICE)))
            setContentDescription(R.id.widget_image, describe(number))
        })
        drawnFor[id] = "$number"
    }

    private fun describe(dice: Int) = "Dice, $dice. Tap to roll"

    /** A finished picture, waiting to be shown on its widget. */
    private class Drawn(val id: Int, val kind: Kind, val views: RemoteViews, val state: String?) {
        fun show(c: Context) {
            try {
                AppWidgetManager.getInstance(c).updateAppWidget(id, views)
                if (state != null) drawnFor[id] = state
                // A key may have been pressed since this was drawn
                if (kind == Kind.CALC) showCalc(c, id)
                // Or the dice was rolled
                if (kind == Kind.DICE && state != "${DiceStore.get(c, id)}") showDice(c, id)
            } catch (e: Exception) {
                Log.w("NumioWidgets", "Could not show widget $id", e)   // keep the others going
            }
        }
    }

    private fun draw(c: Context, tick: Boolean, kinds: List<Kind> = Kind.entries): List<Drawn> = kinds.flatMap { kind ->
        ids(c, kind).toList().mapNotNull { id ->
            val look = LookStore.get(c, id)?.takeIf { it.kind == kind } ?: Look.default(kind)
            val slow = kind == Kind.MOON || kind == Kind.YEAR || kind == Kind.DATE || kind == Kind.ASK || kind == Kind.CAMERA || kind == Kind.CALC || kind == Kind.QUOTE || look.ticks ||
                (kind == Kind.PHOTO && look.style != "clock") ||
                // On its last day a countdown shows hours and minutes
                (kind == Kind.COUNTDOWN && !Countdown.of(look).isLastDay)
            if (kind == Kind.TORCH) Torch.watch(c)
            if (tick && kind == Kind.DICE && Dice.isRolling(id)) return@mapNotNull null
            val state = if (kind == Kind.DICE) "${DiceStore.get(c, id)}" else if (kind == Kind.TORCH) "${Torch.isOn}" else if (kind == Kind.MUTE) "${Sound.isMuted(c, look.action)}" else if (slow) SimpleDateFormat("yyyyMMddHH", Locale.ENGLISH).format(Now.date()) else null
            if (tick && state != null && drawnFor[id] == state) null
            else try {
                val (w, h) = pixels(c, id, kind)
                val views = views(c, look, w, h, isSmall(c, id, kind), dp(c, id, kind).let { (a, b) -> minOf(a, b).toFloat() })
                if (kind == Kind.DICE) state!!.toInt().let { number ->
                    views.setImageViewBitmap(R.id.widget_image, DiceRenderer.render(w, h, look, number, isSmall(c, id, kind)))
                    views.setContentDescription(R.id.widget_image, describe(number))
                }
                when (look.kind) {
                    Kind.ASK -> askTaps(c, views, id, look)
                    Kind.MUTE -> views.setOnClickPendingIntent(R.id.widget_root, switchIntent(c, id, MuteReceiver::class.java))
                    Kind.TORCH -> views.setOnClickPendingIntent(R.id.widget_root, switchIntent(c, id, TorchReceiver::class.java))
                    Kind.CALC -> calcTaps(c, views, id, w, h, look)
                    Kind.DICE -> views.setOnClickPendingIntent(R.id.widget_root, switchIntent(c, id, DiceReceiver::class.java))
                    Kind.TIDE -> views.setOnClickPendingIntent(R.id.widget_root, activity(c, id, Intent(c, TideActivity::class.java)))
                    Kind.ALARM -> views.setOnClickPendingIntent(R.id.widget_root, NextAlarm.open(c)?.let { activity(c, id, it) } ?: editIntent(c, id))
                    Kind.CAMERA -> views.setOnClickPendingIntent(R.id.widget_root, cameraIntent(c, id, look))
                    else -> views.setOnClickPendingIntent(R.id.widget_root, editIntent(c, id))
                }
                Drawn(id, kind, views, state)
            } catch (e: Exception) {
                Log.w("NumioWidgets", "Could not draw widget $id", e)
                null
            }
        }
    }

    fun views(c: Context, look: Look, w: Int, h: Int, small: Boolean = false, square: Float = minOf(w, h) / c.resources.displayMetrics.density) =
        if (Build.VERSION.SDK_INT >= 31 && look.ticks) moving(c, look, w, h, small, square)
        else RemoteViews(c.packageName, if (look.kind == Kind.ASK) R.layout.widget_ask else if (look.kind == Kind.CALC) R.layout.widget_calc else R.layout.widget_picture).apply {
            if (look.kind == Kind.CALC) {
                setImageViewBitmap(R.id.widget_image, CalcRenderer.render(c, w, h, look, null))
                calcShow(c, this, w, h, look, Calc())
            } else setImageViewBitmap(R.id.widget_image, render(c, look, w, h, small))
            setContentDescription(R.id.widget_image, describe(c, look))
        }

    fun render(c: Context, look: Look, w: Int, h: Int, small: Boolean = false, battery: Battery = Battery.read(c)): Bitmap =
        when (look.kind) {
            Kind.POSTER -> PosterRenderer.render(c, w, h, look)
            Kind.TYPE -> TypeClockRenderer.render(c, w, h, look, small)
            Kind.CLOCK -> ClockRenderer.render(c, w, h, look, small)
            Kind.BATTERY -> BatteryRenderer.render(c, w, h, look, battery, small)
            Kind.MOON -> MoonRenderer.render(c, w, h, look, small)
            Kind.YEAR, Kind.DATE -> DayRenderer.render(c, w, h, look, small)
            Kind.STAR -> StarRenderer.render(c, w, h, look, small)
            Kind.COUNTDOWN -> CountdownRenderer.render(c, w, h, look, small)
            Kind.PHOTO -> PhotoRenderer.render(c, w, h, look, small)
            Kind.QUOTE -> QuoteRenderer.render(c, w, h, look)
            Kind.MUTE -> ButtonRenderer.render(w, h, look, off = Sound.isMuted(c, look.action))
            Kind.CAMERA -> ButtonRenderer.render(w, h, look, off = false)
            Kind.TORCH -> ButtonRenderer.render(w, h, look, off = !Torch.isOn)
            Kind.ALARM -> AlarmRenderer.render(c, w, h, look, NextAlarm.time(c), small)
            Kind.CALC -> CalcRenderer.render(c, w, h, look, EXAMPLE)
            Kind.DICE -> DiceRenderer.render(w, h, look, DiceStore.EXAMPLE, small)
            Kind.TIDE -> TideRenderer.render(c, w, h, look, TideScore.best(c))
            Kind.ASK -> AskRenderer.render(c, w, h, look)
        }

    /** A clock whose hands Android moves by itself, only while they can be seen. [square] is its size in dp. */
    @RequiresApi(31)
    private fun moving(c: Context, look: Look, w: Int, h: Int, small: Boolean, square: Float) = RemoteViews(c.packageName, R.layout.widget_loop).apply {
        setImageViewBitmap(R.id.widget_image, ClockRenderer.card(w, h, look))
        val dp = TypedValue.COMPLEX_UNIT_DIP
        val size = square * ClockRenderer.fit(look)
        setViewLayoutWidth(R.id.widget_square, size, dp); setViewLayoutHeight(R.id.widget_square, size, dp)

        // The wheels are drawn for widgets up to 600 dp
        val fixed = !secondsTick() || size > 590f
        val side = minOf(w, h).coerceIn(60, 600)
        // Android makes the clock smaller to fit but never bigger, so it says it is bigger than it is
        val claimed = size * c.resources.displayMetrics.density * 1.5f
        val parts = ClockRenderer.parts(c, side, look, small, fixed)
        for ((i, name) in listOf("Dial", "HourHand", "MinuteHand", "SecondHand").withIndex()) {
            val icon = if (i < parts.size) Icon.createWithBitmap(parts[i].apply {
                density = (c.resources.displayMetrics.densityDpi * side / claimed).toInt().coerceAtLeast(1)
            }) else Icon.createWithResource(c, R.drawable.loop_none)
            setIcon(R.id.widget_clock, "set$name", icon)
            // Some phones colour their own clock hands
            setColorStateList(R.id.widget_clock, "set${name}TintList", null)
        }

        // His wheels stick out far below, so that he goes around their middle
        val loop = ClockRenderer.loopFor(c, look, small)
        for ((id, color) in listOf(R.id.widget_faces to loop.face, R.id.widget_men to loop.man)) {
            setViewVisibility(id, if (fixed) View.GONE else View.VISIBLE)
            val wheel = size * (1f + 2f * LoopPoses.WHEEL / 300f)
            setViewLayoutWidth(id, wheel, dp); setViewLayoutHeight(id, wheel, dp)
            setColorStateList(id, "setSecondHandTintList", ColorStateList.valueOf(color))
        }
    }

    /** Second hands go in steps of a second, but a phone maker can let them glide. */
    private fun secondsTick(): Boolean = runCatching {
        val system = Resources.getSystem()
        system.getInteger(system.getIdentifier("config_defaultAnalogClockSecondsHandFps", "integer", "android")) <= 1
    }.getOrDefault(true)

    /** Work that must not hold up the app, in turn with the drawing. */
    fun later(work: () -> Unit) = worker.execute { runCatching(work) }

    /** For TalkBack. */
    private fun describe(c: Context, look: Look): String =
        when (look.kind) {
            Kind.BATTERY -> Battery.read(c).describe()
            Kind.MOON -> Moon.phase(Now.millis()).let { "${Moon.name(it)}, ${Moon.percentLit(it)} percent lit" }
            Kind.YEAR -> Now.calendar().let {
                val day = it.get(java.util.Calendar.DAY_OF_YEAR)
                "Day $day of ${it.getActualMaximum(java.util.Calendar.DAY_OF_YEAR)}"
            }
            Kind.DATE -> SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Now.date())
            Kind.COUNTDOWN -> Countdown.of(look).let { if (it.isToday) it.greeting else "${it.number} ${it.unit} ${it.rest}" }
            Kind.PHOTO -> if (look.usesHours) time(c, look) else look.title.ifBlank { "Your photo" }
            Kind.QUOTE -> Quotes.today(look).let { if (it.by.isEmpty()) it.text else "${it.text}, ${it.by}" }
            Kind.MUTE -> (if (look.action == Sound.ALL) "Sound" else Sound.CHOICES.first { it.first == look.action }.second) + if (Sound.isMuted(c, look.action)) " muted" else " on"
            Kind.TORCH -> if (Torch.isOn) "Flashlight on" else "Flashlight off"
            Kind.CAMERA -> if (look.action == "video") "Film a video" else "Camera"
            Kind.ALARM -> NextAlarm.time(c)?.let { "Next alarm ${NextAlarm.day(it)} ${SimpleDateFormat(if (look.is24(c)) "HH:mm" else "h:mm a", Locale.getDefault()).format(java.util.Date(it))}" } ?: "No alarm"
            Kind.CALC -> "Calculator"
            Kind.DICE -> describe(DiceStore.EXAMPLE)
            Kind.TIDE -> "Play TIDE" + TideScore.best(c).let { if (it > 0) ", best $it metres" else "" }
            Kind.ASK -> "Ask or write"
            else -> time(c, look)
        }

    private fun time(c: Context, look: Look) =
        SimpleDateFormat(if (look.is24(c)) "HH:mm, EEEE d MMMM" else "h:mm a, EEEE d MMMM", Locale.getDefault()).format(Now.date())

    /** Widget size in dp (portrait: MIN_WIDTH × MAX_HEIGHT). */
    private fun dp(c: Context, id: Int, kind: Kind): Pair<Int, Int> {
        val o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id)
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: if (kind.wide) 260 else if (kind.isButton) 70 else if (kind == Kind.CALC) 280 else 140
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: if (kind == Kind.ASK) 60 else if (kind.isButton) 70 else if (kind == Kind.CALC) 320 else 140
        return w to h
    }

    /** About one cell wide: only the big number fits, so small text is left out. */
    fun isSmall(c: Context, id: Int, kind: Kind): Boolean = dp(c, id, kind).let { (w, h) -> minOf(w, h) < 80 }

    /** Widget size in pixels, capped so the picture stays small in memory. */
    fun pixels(c: Context, id: Int, kind: Kind): Pair<Int, Int> {
        val wide = kind.wide
        val (wDp, hDp) = dp(c, id, kind)
        val d = c.resources.displayMetrics.density
        val down = minOf(1f, 1100f / (wDp * d), (if (wide) 700f else 1100f) / (hDp * d))
        return (wDp * d * down).toInt() to (hDp * d * down).toInt()
    }

    // The widgets are pictures, so they need a redraw every minute. The alarm comes a little early, see Minute.
    // RTC (not RTC_WAKEUP) never wakes the phone: with the screen off, Android waits
    // and delivers it when the phone next wakes.
    private fun scheduleTick(c: Context, preparing: Long?) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        val tick = PendingIntent.getBroadcast(
            c, 1, Intent(c, TickReceiver::class.java).setAction(TickReceiver.TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Kind.entries.none { ids(c, it).isNotEmpty() }) {
            alarms.cancel(tick)
            return
        }
        val at = Minute.wakeAt(System.currentTimeMillis(), preparing)
        try {
            alarms.setExact(AlarmManager.RTC, at, tick)
        } catch (e: SecurityException) {
            alarms.set(AlarmManager.RTC, at, tick)
        }
    }

    /** The bar opens the typing box; each icon opens its app. */
    private fun askTaps(c: Context, views: RemoteViews, id: Int, look: Look) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val ask = Intent(c, AskActivity::class.java)
            .setData(Uri.parse("numio-ask:$id"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, id, ask, flags))
        val apps = Apps.installed(c, look.apps)
        // Used from the right end, so the areas line up with the drawn icons
        listOf(R.id.ask_app_1, R.id.ask_app_2, R.id.ask_app_3, R.id.ask_app_4).forEachIndexed { i, slot ->
            val open = apps.getOrNull(i)?.let { Apps.open(c, it) }
            views.setViewVisibility(slot, if (open == null) View.GONE else View.VISIBLE)
            if (open != null) {
                views.setOnClickPendingIntent(slot, PendingIntent.getActivity(c, id * 10 + i, open, flags))
                views.setContentDescription(slot, "Open ${Apps.name(c, apps[i])}")
            }
        }
    }

    private fun switchIntent(c: Context, id: Int, receiver: Class<out BroadcastReceiver>): PendingIntent = PendingIntent.getBroadcast(
        c, id,
        Intent(c, receiver).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Opens the phone's own camera app, so this app needs no camera permission. */
    fun camera(look: Look) =
        Intent(if (look.action == "video") MediaStore.INTENT_ACTION_VIDEO_CAMERA else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun cameraIntent(c: Context, id: Int, look: Look): PendingIntent =
        activity(c, id, camera(look))

    private fun activity(c: Context, id: Int, open: Intent): PendingIntent =
        PendingIntent.getActivity(c, id, open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** The number shown on a calculator in the app, where there is no real one yet */
    private val EXAMPLE = Calc("12×8")

    private val KEYS = intArrayOf(
        R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4, R.id.key_5, R.id.key_6, R.id.key_7, R.id.key_8, R.id.key_9,
        R.id.key_10, R.id.key_11, R.id.key_12, R.id.key_13, R.id.key_14, R.id.key_15, R.id.key_16, R.id.key_17, R.id.key_18, R.id.key_19
    )

    /** Each key types, and what stands above them opens the settings. */
    private fun calcTaps(c: Context, views: RemoteViews, id: Int, w: Int, h: Int, look: Look) {
        calcShow(c, views, w, h, look, CalcStore.get(c, id))
        views.setOnClickPendingIntent(R.id.calc_show, editIntent(c, id))
        KEYS.forEachIndexed { i, key ->
            val press = Intent(c, CalcReceiver::class.java).setData(Uri.parse("numio-calc:$id/$i"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(CalcReceiver.KEY, Calc.KEYS[i])
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            views.setOnClickPendingIntent(key, PendingIntent.getBroadcast(c, id, press, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }

    private fun editIntent(c: Context, id: Int): PendingIntent = PendingIntent.getActivity(
        c, id,
        Intent(c, EditActivity::class.java)
            .setData(Uri.parse("numio-widget:$id"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
