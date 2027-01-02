package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.rr.numio.widgets.Dates
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Clock designs built from plain shapes and big type, drawn on a [Board] shaped like the widget:
 *  - Dial: an analog clock with two thick hands
 *  - In the loop: a little man on the second or minute hand
 *  - Split: hours on one half, minutes on the other
 *  - Giant: an hour so big it runs off the card
 *  - Words: the time written out
 *  - Orbit: a round face with a moon going around once an hour
 *  - Quiet: thin type and lots of empty space
 * and the ones in [MovingClocks] and [RetroClocks].
 */
object ClockRenderer {

    fun render(
        context: Context, width: Int, height: Int, look: Look, small: Boolean = false,
        now: Calendar = Now.calendar()
    ): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val card = look.card
        // The pocket game is a thing by itself, so it has no card under it
        if (card && look.style != "pocket") {
            board.drawCard(fill(look.backPaint))
            board.fitInside(round = look.style == "dial" || look.style == "orbit" || look.style == "loop")
        }
        val face = Face(context, board, now, look.is24(context), look.first,
            back = look.back, ink = if (card) inkOn(look.back) else Look.CREAM, shadow = look.needsShadow,
            card = card, small = small, look = look)
        when (look.style) {
            "loop" -> loop(face)
            "split" -> split(face)
            "giant" -> giant(face)
            "words" -> words(face)
            "orbit" -> orbit(face)
            "quiet" -> quiet(face)
            "fill" -> MovingClocks.fill(face)
            "sun" -> MovingClocks.sun(face)
            "over" -> MovingClocks.over(face)
            "line" -> MovingClocks.line(face)
            "windows" -> MovingClocks.windows(face)
            "echo" -> MovingClocks.echo(face)
            "stairs" -> MovingClocks.stairs(face)
            "segments" -> RetroClocks.segments(face)
            "led" -> RetroClocks.led(face)
            "pocket" -> RetroClocks.pocket(face)
            "bricks" -> RetroClocks.bricks(face)
            else -> dial(face)
        }
        return board.bitmap
    }

    internal fun loopFor(context: Context, look: Look, small: Boolean) = LoopRenderer(context,
        man = if (look.card) seenOn(look.first, look.back) else look.first, ink = if (look.card) inkOn(look.back) else Look.CREAM,
        face = if (look.card) look.back else inkOn(look.first), shadow = look.needsShadow, small = small)

    /** Only the card of a clock that Android itself keeps moving. */
    fun card(width: Int, height: Int, look: Look): Bitmap =
        Board(width, height, look.drawnShape).apply { if (look.card) drawCard(fill(look.backPaint)) }.bitmap

    /** How much of the card that clock fills. */
    fun fit(look: Look) = when {
        !look.card -> 1f
        look.drawnShape == Look.SHAPE_FLOWER -> 0.8f
        else -> 0.92f
    }

    /** The parts of that clock: the dial, then the hour and minute hand, and with [fixed] the second hand, all pointing up. */
    fun parts(context: Context, side: Int, look: Look, small: Boolean, fixed: Boolean): List<Bitmap> {
        val loop = loopFor(context, look, small)
        return (listOf(loop::dial, loop::hourHand, loop::minuteHand) + if (fixed) listOf(loop::fixedMan) else emptyList()).map { draw ->
            Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also {
                val c = Canvas(it)
                c.translate(side / 2f, side / 2f); c.scale(side / 300f, side / 300f)
                draw(c)
            }
        }
    }

    internal class Face(
        val context: Context, val board: Board, val now: Calendar, val h24: Boolean, val color: Int,
        val back: Int, val ink: Int, val shadow: Boolean, val card: Boolean, val small: Boolean, val look: Look
    ) {
        val c get() = board.canvas
        val w get() = board.w
        val h get() = board.h
        val hour: Int = now.get(Calendar.HOUR_OF_DAY).let { if (h24) it else (it + 11) % 12 + 1 }
        val minute: Int = now.get(Calendar.MINUTE)
        val hh = hour.toString().padStart(2, '0')
        val mm = minute.toString().padStart(2, '0')
        fun date(pattern: String): String = Dates.of(pattern, now.time)
        fun type(font: Int, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER) =
            text(context, font, size, color, align, shadow)
    }

    // ── Dial ────────────────────────────────────────────────────────────────
    private fun dial(f: Face) = with(f) {
        c.translate(w / 2f, h / 2f)
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val x = sin(a).toFloat() * 122f; val y = -cos(a).toFloat() * 122f
            if (i % 3 == 0) c.drawCircle(x, y, 8f, fill(ink, shadow))
            else if (!small) c.drawCircle(x, y, 4f, fill(faint(ink, 130), shadow))
        }
        if (!small) {
            val p = type(R.font.anton, 28f, color)
            c.drawText(date("d"), 0f, middle(p, 72f), p)
        }
        fun hand(degrees: Float, length: Float, width: Float, color: Int) {
            c.save()
            c.rotate(degrees)
            c.drawLine(0f, 0f, 0f, -length, fill(color, shadow).apply {
                style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND
            })
            c.restore()
        }
        hand((hour % 12) * 30f + minute * 0.5f, 56f, 22f, ink)
        hand(minute * 6f, 92f, 14f, color)
        c.drawCircle(0f, 0f, 15f, fill(color))
        c.drawCircle(0f, 0f, 5.5f, fill(if (card) back else INK))
    }

    // ── In the loop ─────────────────────────────────────────────────────────
    private fun loop(f: Face) = with(f) {
        c.translate(w / 2f, h / 2f)
        // The other shapes are already made smaller by the board. Here the ring needs its own room, as in fit().
        if (look.card && look.drawnShape in listOf(Look.SHAPE_FILL, Look.SHAPE_SQUARE)) c.scale(0.92f, 0.92f)
        loopFor(context, look, small).all(c, hour, minute, if (look.ticks) now.get(Calendar.SECOND) else null)
    }

    // ── Split ───────────────────────────────────────────────────────────────
    private fun split(f: Face) = with(f) {
        val a = if (board.wide) RectF(0f, 0f, w / 2f, h) else RectF(0f, 0f, w, h / 2f)
        val b = if (board.wide) RectF(w / 2f, 0f, w, h) else RectF(0f, h / 2f, w, h)
        val half = Path().apply { addRect(a, Path.Direction.CW); op(board.cardPath(), Path.Op.INTERSECT) }
        c.drawPath(half, fill(color))
        // The hours sit on their own colour, so only the minutes need a shadow
        val p = text(context, R.font.anton, 200f, inkOn(color), Paint.Align.CENTER)
        fitWidth(p, "88", a.width() - 60f)
        while (digitHeight(p) > a.height() - 44f) p.textSize *= 0.96f
        c.drawText(hh, a.centerX(), middle(p, a.centerY() + if (board.wide) 0f else 4f), p)
        p.color = ink
        if (shadow) p.setShadowLayer(4f, 1f, 2f, SHADOW)
        c.drawText(mm, b.centerX(), middle(p, b.centerY() - if (board.wide) 0f else 4f), p)
    }

    // ── Giant ───────────────────────────────────────────────────────────────
    private fun giant(f: Face) = with(f) {
        val text = hour.toString()
        c.save()
        c.clipPath(board.cardPath())
        val m = text(context, R.font.anton, if (small) 104f else 72f, back, Paint.Align.CENTER)
        val bw = m.measureText("88") + 40f; val bh = digitHeight(m) + 36f
        val badge = RectF(w - bw - 18f, h - bh - 18f, w - 18f, h - 18f)
        // One digit is taller than the card, so its foot runs off the bottom edge.
        // Two digits stay clear of the minutes, or 20, 22 and 23 would look the same.
        val above = text.length == 2 && !board.wide
        val p = type(R.font.anton, 460f, color, Paint.Align.LEFT)
        fitWidth(p, text, if (board.wide) w * 0.62f else w - 26f)
        val tallest = if (above) badge.top - 44f else h * 1.05f
        // Without a card there is no edge to run off, so the whole digit is shown
        while (digitHeight(p) > if (card) tallest else minOf(tallest, h - 48f)) p.textSize *= 0.97f
        val top = if (above) 28f else if (!card) (h - digitHeight(p)) / 2f else maxOf(26f, h - digitHeight(p) * 0.94f)
        c.drawText(text, 20f, top + digitHeight(p), p)
        c.restore()
        // Minutes in a badge on top, always readable
        c.drawRoundRect(badge, 30f, 30f, fill(ink))
        m.color = inkOn(ink)
        c.drawText(mm, badge.centerX(), middle(m, badge.centerY()), m)
    }

    // ── Words ───────────────────────────────────────────────────────────────
    private fun words(f: Face) = with(f) {
        val lines = Words.number(hour).mapIndexed { i, s -> (if (i == 0) Words.capital(s) else s) to ink } + Words.minutes(minute).map { it to color }
        wordLines(context, board, lines, // The words are English, so the date is too
            if (small) null else SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH).format(now.time), ink, shadow)
    }

    // ── Orbit ───────────────────────────────────────────────────────────────
    private fun orbit(f: Face) = with(f) {
        c.translate(w / 2f, h / 2f)
        c.drawCircle(0f, 0f, 118f, fill(faint(ink, 70)).apply { style = Paint.Style.STROKE; strokeWidth = 4f })
        c.drawCircle(0f, 0f, 84f, fill(color, shadow))
        val on = inkOn(color)
        val p = text(context, R.font.baloo2_extrabold, 74f, on, Paint.Align.CENTER)
        fitWidth(p, "$hour:$mm", if (small) 146f else 136f)
        c.drawText("$hour:$mm", 0f, middle(p, if (small) 0f else -8f), p)
        if (!small) {
            val d = text(context, R.font.baloo2_extrabold, 22f, on, Paint.Align.CENTER)
            val day = date("EEE") + " " + date("d")
            fitWidth(d, day, 124f)
            c.drawText(day, 0f, 44f, d)
        }
        val a = Math.toRadians(minute * 6.0)
        c.drawCircle(sin(a).toFloat() * 118f, -cos(a).toFloat() * 118f, 17f, fill(ink, shadow))
    }

    // ── Quiet ───────────────────────────────────────────────────────────────
    private fun quiet(f: Face) = with(f) {
        val light = Typeface.create("sans-serif-light", Typeface.NORMAL)
        val p = fill(ink, shadow).apply { typeface = light; textSize = 130f; textAlign = Paint.Align.LEFT }
        if (small) {
            fitWidth(p, "88", 200f)
            p.textAlign = Paint.Align.CENTER
            val gap = digitHeight(p) * 0.68f
            c.drawText(hh, w / 2f, middle(p, h / 2f - gap), p)
            p.color = color
            c.drawText(mm, w / 2f, middle(p, h / 2f + gap), p)
            return@with
        }
        fitWidth(p, "88:88", min(w, 420f) - 68f)
        val left = 34f
        c.drawText("$hour:$mm", left - 4f, h - 40f, p)
        val d = fill(faint(ink, 190), shadow).apply { typeface = Typeface.create("sans-serif", Typeface.NORMAL); textSize = 27f }
        val name = Paint(d).apply { color = this@with.color; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        fitWidth(name, date("EEEE"), w - 2 * left); fitWidth(d, date("d MMMM"), w - 2 * left)
        c.drawText(date("EEEE"), left, 62f, name)
        c.drawText(date("d MMMM"), left, 97f, d)
    }
}
