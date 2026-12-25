package com.rr.numio.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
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
import com.rr.numio.widgets.draw.AskRenderer
import com.rr.numio.widgets.draw.BatteryRenderer
import com.rr.numio.widgets.draw.ButtonRenderer
import com.rr.numio.widgets.draw.ClockRenderer
import com.rr.numio.widgets.draw.CountdownRenderer
import com.rr.numio.widgets.draw.DayRenderer
import com.rr.numio.widgets.draw.LoopPoses
import com.rr.numio.widgets.draw.MoonRenderer
import com.rr.numio.widgets.draw.PhotoRenderer
import com.rr.numio.widgets.draw.PosterRenderer
import com.rr.numio.widgets.draw.QuoteRenderer
import com.rr.numio.widgets.draw.StarRenderer
import com.rr.numio.widgets.draw.TypeClockRenderer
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
                    val ready = Now.at(coming) { draw(app, tick = true, Kind.entries - Kind.MUTE) }
                    val wait = coming - System.currentTimeMillis()
                    if (wait in 1..Minute.LENGTH) Thread.sleep(wait)
                    val late = System.currentTimeMillis() - coming
                    // The phone slept, or its clock was changed: those pictures are no longer true
                    if (late in 0 until Minute.LENGTH) ready.forEach { it.show(app) }
                    else draw(app, tick = false).forEach { it.show(app) }
                    // Not drawn early: it may have been tapped while waiting
                    showSound(app, tick = true)
                }
            } finally {
                done()
            }
        }
    }

    /** Shows right away if the sound is on. Not in turn with the drawing, so that a tap never has to wait. */
    fun showSound(c: Context, tick: Boolean = false) = draw(c, tick, listOf(Kind.MUTE)).forEach { it.show(c) }

    /** A finished picture, waiting to be shown on its widget. */
    private class Drawn(val id: Int, val views: RemoteViews, val state: String?) {
        fun show(c: Context) {
            try {
                AppWidgetManager.getInstance(c).updateAppWidget(id, views)
                if (state != null) drawnFor[id] = state
            } catch (e: Exception) {
                Log.w("NumioWidgets", "Could not show widget $id", e)   // keep the others going
            }
        }
    }

    private fun draw(c: Context, tick: Boolean, kinds: List<Kind> = Kind.entries): List<Drawn> = kinds.flatMap { kind ->
        ids(c, kind).toList().mapNotNull { id ->
            val look = LookStore.get(c, id)?.takeIf { it.kind == kind } ?: Look.default(kind)
            val slow = kind == Kind.MOON || kind == Kind.YEAR || kind == Kind.DATE || kind == Kind.ASK || kind == Kind.CAMERA || kind == Kind.QUOTE || look.ticks ||
                (kind == Kind.PHOTO && look.style != "clock") ||
                // On its last day a countdown shows hours and minutes
                (kind == Kind.COUNTDOWN && !Countdown.of(look).isLastDay)
            val state = if (kind == Kind.MUTE) "${Sound.isMuted(c, look.action)}" else if (slow) SimpleDateFormat("yyyyMMddHH", Locale.ENGLISH).format(Now.date()) else null
            if (tick && state != null && drawnFor[id] == state) null
            else try {
                val (w, h) = pixels(c, id, kind)
                val views = views(c, look, w, h, isSmall(c, id, kind), dp(c, id, kind).let { (a, b) -> minOf(a, b).toFloat() })
                when (look.kind) {
                    Kind.ASK -> askTaps(c, views, id, look)
                    Kind.MUTE -> views.setOnClickPendingIntent(R.id.widget_root, muteIntent(c, id))
                    Kind.CAMERA -> views.setOnClickPendingIntent(R.id.widget_root, cameraIntent(c, id, look))
                    else -> views.setOnClickPendingIntent(R.id.widget_root, editIntent(c, id))
                }
                Drawn(id, views, state)
            } catch (e: Exception) {
                Log.w("NumioWidgets", "Could not draw widget $id", e)
                null
            }
        }
    }

    fun views(c: Context, look: Look, w: Int, h: Int, small: Boolean = false, square: Float = minOf(w, h) / c.resources.displayMetrics.density) =
        if (Build.VERSION.SDK_INT >= 31 && look.ticks) moving(c, look, w, h, small, square)
        else RemoteViews(c.packageName, if (look.kind == Kind.ASK) R.layout.widget_ask else R.layout.widget_picture).apply {
            setImageViewBitmap(R.id.widget_image, render(c, look, w, h, small))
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
            Kind.MUTE -> ButtonRenderer.render(w, h, look, Sound.isMuted(c, look.action))
            Kind.CAMERA -> ButtonRenderer.render(w, h, look, muted = false)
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
            Kind.MUTE -> (if (look.action == Sound.MEDIA) "Music and videos" else "Ringtone") + if (Sound.isMuted(c, look.action)) " muted" else " on"
            Kind.CAMERA -> if (look.action == "video") "Film a video" else "Camera"
            Kind.ASK -> "Ask or write"
            else -> time(c, look)
        }

    private fun time(c: Context, look: Look) =
        SimpleDateFormat(if (look.is24(c)) "HH:mm, EEEE d MMMM" else "h:mm a, EEEE d MMMM", Locale.getDefault()).format(Now.date())

    /** Widget size in dp (portrait: MIN_WIDTH × MAX_HEIGHT). */
    private fun dp(c: Context, id: Int, kind: Kind): Pair<Int, Int> {
        val o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id)
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: if (kind.wide) 260 else if (kind.isButton) 70 else 140
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: if (kind == Kind.ASK) 60 else if (kind.isButton) 70 else 140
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

    private fun muteIntent(c: Context, id: Int): PendingIntent = PendingIntent.getBroadcast(
        c, id,
        Intent(c, MuteReceiver::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Opens the phone's own camera app, so this app needs no camera permission. */
    fun camera(look: Look) =
        Intent(if (look.action == "video") MediaStore.INTENT_ACTION_VIDEO_CAMERA else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun cameraIntent(c: Context, id: Int, look: Look): PendingIntent =
        PendingIntent.getActivity(c, id, camera(look), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun editIntent(c: Context, id: Int): PendingIntent = PendingIntent.getActivity(
        c, id,
        Intent(c, EditActivity::class.java)
            .setData(Uri.parse("numio-widget:$id"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
