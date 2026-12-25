package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.NextAlarm
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** When the phone's next alarm rings. */
object AlarmRenderer {

    fun render(context: Context, width: Int, height: Int, look: Look, at: Long?, small: Boolean = false): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        if (look.card) {
            board.drawCard(fill(look.backPaint))
            board.fitInside(round = false)
        }
        val ink = if (look.card) inkOn(look.back) else look.first
        val main = if (look.card) seenOn(look.first, look.back) else look.first
        val shadow = look.needsShadow && inkOn(ink) == INK
        val h24 = look.is24(context)
        val time = if (at == null) "No alarm" else SimpleDateFormat(if (h24) "HH:mm" else "h:mm", Locale.ENGLISH).format(Date(at))
        val half = if (at == null || h24) "" else SimpleDateFormat("a", Locale.ENGLISH).format(Date(at)).uppercase(Locale.ENGLISH)
        val day = if (at == null) "" else NextAlarm.day(at)
        val wait = if (at == null) "" else NextAlarm.wait(at, Now.millis())

        /** [after] comes behind it, less than half as big: AM or PM. */
        fun write(s: String, x: Float, y: Float, size: Float, room: Float, color: Int, align: Paint.Align, after: String = "") {
            if (s.isEmpty()) return
            val p = text(context, R.font.inter_tight, size, color, Paint.Align.LEFT, shadow)
            val a = text(context, R.font.inter_tight, size * 0.4f, color, Paint.Align.LEFT, shadow)
            fun gap() = if (after.isEmpty()) 0f else p.textSize * 0.12f + a.measureText(after)
            while (p.measureText(s) + gap() > room && p.textSize > 8f) { p.textSize *= 0.96f; a.textSize *= 0.96f }
            val start = if (align == Paint.Align.CENTER) x - (p.measureText(s) + gap()) / 2f else x
            val base = middle(p, y)
            c.drawText(s, start, base, p)
            if (after.isNotEmpty()) c.drawText(after, start + p.measureText(s) + p.textSize * 0.12f, base, a)
        }
        val quiet = faint(ink, 0xB0)
        if (board.wide) {
            // The bell clock first, and everything after it
            // Smaller on 2×1, where the time needs the room
            val narrow = board.w < 600f
            val x = if (narrow) 176f else 236f; val room = board.w - x - if (narrow) 30f else 40f
            clock(c, if (narrow) 98f else 130f, 154f, if (narrow) 0.92f else 1.25f, main, shadow, at != null)
            if (small || at == null) write(time, x, 150f, 120f, room, ink, Paint.Align.LEFT, half)
            else {
                write(time, x, 112f, 124f, room, ink, Paint.Align.LEFT, half)
                val long = "$day, $wait"
                val p = text(context, R.font.inter_tight, 48f, quiet, Paint.Align.LEFT)
                write(if (wait.isNotEmpty() && p.measureText(long) <= room) long else day, x, 216f, 48f, room, quiet, Paint.Align.LEFT)
            }
            return board.bitmap
        }
        c.translate(board.w / 2f - 150f, board.h / 2f - 150f)
        // Fewer lines come lower, so that everything together stays in the middle
        c.translate(0f, if (at == null) (if (small) 26f else 34f) else if (!small && wait.isEmpty()) 14f else 0f)
        if (small) {
            clock(c, 150f, 80f, 0.78f, main, shadow, at != null)
            write(time, 150f, 178f, 96f, 244f, ink, Paint.Align.CENTER, half)
            write(day, 150f, 248f, 46f, 220f, quiet, Paint.Align.CENTER)
        } else {
            clock(c, 150f, 78f, 0.66f, main, shadow, at != null)
            write(time, 150f, 164f, 84f, 236f, ink, Paint.Align.CENTER, half)
            write(day, 150f, 222f, 27f, 230f, ink, Paint.Align.CENTER)
            write(wait, 150f, 256f, 25f, 200f, quiet, Paint.Align.CENTER)
        }
        return board.bitmap
    }

    /** A little alarm clock around (x, y), about 120 units wide. Its bells hang still when no alarm is on. */
    private fun clock(c: Canvas, x: Float, y: Float, size: Float, color: Int, shadow: Boolean, on: Boolean) {
        val p = fill(color, shadow).apply { style = Paint.Style.STROKE; strokeWidth = 11f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        c.save(); c.translate(x, y); c.scale(size, size)
        c.drawCircle(0f, 0f, 44f, p)
        if (on) { c.drawLine(0f, -22f, 0f, 2f, p); c.drawLine(0f, 2f, 16f, 12f, p) }
        else { c.drawLine(-14f, -14f, 14f, 14f, p); c.drawLine(14f, -14f, -14f, 14f, p) }
        c.drawArc(RectF(-62f, -62f, 62f, 62f), 213f, 34f, false, p)
        c.drawArc(RectF(-62f, -62f, 62f, 62f), 293f, 34f, false, p)
        c.drawLine(-32f, 36f, -44f, 54f, p); c.drawLine(32f, 36f, 44f, 54f, p)
        c.restore()
    }
}
