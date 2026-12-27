package com.rr.numio.widgets

import android.animation.ValueAnimator
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import com.rr.numio.widgets.draw.DiceRenderer
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.TimeSource

/** Rolls the dice on the home screen, as a quick row of pictures. */
object Dice {
    private val chance = SecureRandom()
    private val worker = Executors.newCachedThreadPool()

    /** Widgets that are rolling now, and when others stopped */
    private val rolling = ConcurrentHashMap.newKeySet<Int>()
    private val stopped = ConcurrentHashMap<Int, Long>()

    /** Time between two pictures, and how many a roll and a jump have */
    const val STEP = 60L
    const val ROLL = 24
    private const val JUMP = 14

    /** The moving pictures are not bigger than this, the last one is as sharp as always */
    private const val SIDE = 360

    /** Every side has the same chance. */
    fun number() = chance.nextInt(6) + 1

    fun isRolling(id: Int) = id in rolling

    /** The faces that pass by. The last is [number], and the same never comes twice in a row. */
    fun faces(number: Int): List<Int> {
        val faces = mutableListOf(number)
        while (faces.size <= DiceRenderer.TURNS) faces.add(0, (1..6).filter { it != faces.first() }.let { it[chance.nextInt(it.size)] })
        return faces
    }

    /** How far it has turned at picture [i] of [ROLL]: fast first, then slower until it lies flat. */
    fun angle(i: Int): Float = (1f - i.toFloat() / ROLL).let { left -> 90f * DiceRenderer.TURNS * (1f - left * left) }

    /** Rolls, and calls [done] when it lies still. */
    fun roll(context: Context, id: Int, done: () -> Unit = {}) {
        val c = context.applicationContext
        // Taps while it rolls come in only afterwards, all at once
        val last = stopped[id]
        if ((last != null && SystemClock.elapsedRealtime() - last < 250) || !rolling.add(id)) { done(); return }
        worker.execute {
            try {
                val number = number()
                // Saved first: whatever happens to the pictures, the number stays
                DiceStore.save(c, id, number)
                try {
                    if (moves()) play(c, id, number)
                } catch (e: Exception) {
                    Log.w("NumioWidgets", "Could not roll $id", e)
                }
                WidgetUpdater.showDice(c, id)
            } finally {
                stopped[id] = SystemClock.elapsedRealtime()
                rolling.remove(id)
                done()
            }
        }
    }

    /** False for people who turned animations off. */
    private fun moves() = ValueAnimator.areAnimatorsEnabled()

    private fun play(c: Context, id: Int, number: Int) {
        val look = LookStore.get(c, id)?.takeIf { it.kind == Kind.DICE } ?: Look.default(Kind.DICE)
        val small = WidgetUpdater.isSmall(c, id, Kind.DICE)
        val (fullW, fullH) = WidgetUpdater.pixels(c, id, Kind.DICE)
        val less = minOf(1f, SIDE.toFloat() / minOf(fullW, fullH).coerceAtLeast(1))
        val w = (fullW * less).roundToInt(); val h = (fullH * less).roundToInt()
        val faces = faces(number)
        val start = TimeSource.Monotonic.markNow()
        fun passed() = start.elapsedNow().inWholeMilliseconds
        /** Shows the picture at its time, or leaves it out when its time is over. */
        fun show(at: Int, draw: () -> Bitmap) {
            if (passed() > (at + 1) * STEP) return
            val picture = draw()
            val wait = at * STEP - passed()
            if (wait > 0) Thread.sleep(wait)
            AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id, RemoteViews(c.packageName, R.layout.widget_picture).apply { setImageViewBitmap(R.id.widget_image, picture) })
        }
        for (i in 1 until ROLL) angle(i).let { a -> show(i) { DiceRenderer.render(w, h, look, faces[DiceRenderer.face(a)], small, a) } }
        // For joy
        val jumps = number == 6 && !small && look.style == "man"
        if (jumps) for (i in 0 until JUMP)
            show(ROLL + i) { DiceRenderer.render(w, h, look, 6, hop = 12f * abs(sin(i * 2f * PI.toFloat() / JUMP))) }
        val end = (ROLL + if (jumps) JUMP else 0) * STEP - passed()
        if (end > 0) Thread.sleep(end)
    }
}

/** The number each placed dice shows. */
object DiceStore {
    private fun prefs(c: Context) = c.getSharedPreferences("dice", Context.MODE_PRIVATE)

    fun get(c: Context, id: Int): Int = prefs(c).getInt("$id", EXAMPLE).coerceIn(1, 6)
    fun save(c: Context, id: Int, number: Int) = prefs(c).edit().putInt("$id", number).apply()
    fun remove(c: Context, ids: IntArray) = prefs(c).edit().apply { ids.forEach { remove("$it") } }.apply()

    /** Before the first roll, and in the app */
    const val EXAMPLE = 5
}
