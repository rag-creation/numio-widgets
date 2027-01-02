package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.rr.numio.widgets.Dates
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.R
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Widgets that change once a day:
 *  - Year garden: 52 seeds, and one more flower opens every week
 *  - Date, Tear-off: a page of a wall calendar
 *  - Date, Pill: weekday and day number in a capsule
 */
object DayRenderer {

    private val PETALS = intArrayOf(Look.CREAM, 0xFFF2A7BE.toInt(), 0xFFB9A3F0.toInt(), 0xFFFF7A5C.toInt())
    private const val HEART = 0xFFFFC21A.toInt()

    fun render(
        context: Context, width: Int, height: Int, look: Look, small: Boolean = false,
        now: Calendar = Now.calendar()
    ): Bitmap {
        val board = Board(width, height, look.drawnShape)
        fun date(pattern: String) = Dates.of(pattern, now.time)
        when (look.style) {
            "garden" -> {
                if (look.card) board.drawCard(fill(look.backPaint))
                garden(context, board, look, small, now)
            }
            "pill" -> pill(context, board, look.first, Dates.capitals("EEE", now.time), date("d"))
            else -> tearOff(context, board, look.first,
                month = Dates.capitals(if (small) "MMM" else "MMMM", now.time), day = date("d"),
                weekday = date(if (small) "EEE" else "EEEE"))
        }
        return board.bitmap
    }

    // ── Year garden ─────────────────────────────────────────────────────────
    private fun garden(context: Context, board: Board, look: Look, small: Boolean, now: Calendar) {
        val c = board.canvas
        val ink = if (look.card) inkOn(look.back) else Look.CREAM
        val shadow = look.needsShadow
        val day = now.get(Calendar.DAY_OF_YEAR)
        val days = now.getActualMaximum(Calendar.DAY_OF_YEAR)
        val week = ((day - 1) / 7).coerceAtMost(51)      // the last day or two belong to week 52

        // As many columns as keep the flowers evenly spaced in this widget's shape
        val pad = 40f
        val bottom = if (small) 142f else 106f
        val w = board.w - pad * 2; val h = board.h - pad - bottom
        val columns = sqrt(52 * w / h).roundToInt().coerceIn(4, 26)
        val rows = ceil(52f / columns).toInt()
        val dx = w / (columns - 1); val dy = h / (rows - 1)
        val size = (min(dx, dy) / 27.5f).coerceAtMost(1.7f)
        for (i in 0 until 52) {
            c.save()
            c.translate(pad + (i % columns) * dx, pad + (i / columns) * dy)
            c.scale(size, size)
            when {
                i > week -> c.drawCircle(0f, 0f, 3.4f, fill(faint(ink, 80)))
                i == week -> { c.scale(1.3f, 1.3f); flower(c, look.first, INK, i * 23f, shadow) }
                else -> flower(c, PETALS[(i * 7 + i / 5) % 4], HEART, i * 23f, shadow)
            }
            c.restore()
        }

        val percent = text(context, R.font.anton, if (small) 74f else 38f, ink, Paint.Align.LEFT, shadow)
        c.drawText("${day * 100 / days}%", 33f, board.h - if (small) 30f else 34f, percent)
        if (!small) {
            val left = days - day
            val p = text(context, R.font.baloo2_extrabold, 21f, faint(ink, 210), Paint.Align.RIGHT, shadow)
            c.drawText(if (left == 1) "1 day left" else "$left days left", board.w - 33f, board.h - 36f, p)
        }
    }

    private fun flower(c: Canvas, petals: Int, heart: Int, turn: Float, shadow: Boolean) {
        val p = fill(petals, shadow)
        for (i in 0 until 5) {
            c.save()
            c.rotate(turn + i * 72f)
            c.drawOval(RectF(-4.3f, -12.2f, 4.3f, -1f), p)
            c.restore()
        }
        c.drawCircle(0f, 0f, 3.4f, fill(heart))
    }

    // ── Tear-off ────────────────────────────────────────────────────────────
    private fun tearOff(context: Context, board: Board, color: Int, month: String, day: String, weekday: String) {
        val c = board.canvas
        val l = 14f; val r = board.w - 14f; val top = 26f; val end = board.h - 20f
        val header = top + (board.h * 0.22f).coerceIn(62f, 84f)
        val teeth = (((r - l) / 26f).roundToInt()).coerceAtLeast(4)
        val step = (r - l) / teeth
        val page = Path().apply {
            moveTo(l, end)
            lineTo(l, top + 28f); quadTo(l, top, l + 28f, top)
            lineTo(r - 28f, top); quadTo(r, top, r, top + 28f)
            lineTo(r, end)
            // The torn edge
            for (i in 0 until teeth) {
                val x = r - i * step
                lineTo(x - step / 2, end - 9f); lineTo(x - step, end)
            }
            close()
        }
        c.drawPath(page, fill(Look.CREAM, shadow = true))
        c.save()
        c.clipPath(page)
        c.drawRect(l, top, r, header, fill(color))
        c.restore()
        for (x in listOf(board.w * 0.3f, board.w * 0.7f)) {
            c.drawRoundRect(RectF(x - 7f, top - 18f, x + 7f, top + 18f), 7f, 7f, fill(INK))
        }
        val m = text(context, R.font.anton, 30f, inkOn(color), Paint.Align.CENTER).apply { letterSpacing = 0.1f }
        fitWidth(m, month, r - l - 40f)
        c.drawText(month, board.w / 2f, header - 12f, m)

        val name = text(context, R.font.dmserif_display, 32f, INK, Paint.Align.CENTER)
        fitWidth(name, weekday, r - l - 30f)
        c.drawText(weekday, board.w / 2f, end - 26f, name)
        val number = text(context, R.font.dmserif_display, 230f, INK, Paint.Align.CENTER)
        val room = end - 60f - header
        fitWidth(number, "28", r - l - 40f)
        while (digitHeight(number) > room - 34f) number.textSize *= 0.96f
        c.drawText(day, board.w / 2f, middle(number, header + room / 2f), number)
    }

    // ── Pill ────────────────────────────────────────────────────────────────
    private fun pill(context: Context, board: Board, color: Int, weekday: String, day: String) {
        val c = board.canvas
        val across = board.wide
        val long = if (across) board.w else board.h
        val short = min(if (across) board.h else board.w, long * 0.66f)
        val box = if (across) RectF(2f, (board.h - short) / 2f + 2f, board.w - 2f, (board.h + short) / 2f - 2f)
        else RectF((board.w - short) / 2f + 2f, 2f, (board.w + short) / 2f - 2f, board.h - 2f)
        c.drawRoundRect(box, short / 2f, short / 2f, fill(color, shadow = true))

        // The day number sits in a dark circle, or a light one on a dark pill, at the end of the pill
        val r = short / 2f - 16f
        val cx = if (across) box.right - short / 2f + 2f else box.centerX()
        val cy = if (across) box.centerY() else box.bottom - short / 2f + 2f
        val circle = seenOn(INK, color)
        c.drawCircle(cx, cy, r, fill(circle))
        val n = text(context, R.font.anton, r * 1.3f, inkOn(circle), Paint.Align.CENTER)
        fitWidth(n, "28", r * 1.4f)
        c.drawText(day, cx, middle(n, cy), n)

        // The weekday is centred in what's left, a little away from the round end
        val p = text(context, R.font.anton, short * 0.3f, inkOn(color), Paint.Align.CENTER).apply { letterSpacing = 0.05f }
        val x: Float; val y: Float
        if (across) {
            x = (box.left + cx - r) / 2f + 8f; y = cy
            fitWidth(p, "WED", (cx - r - box.left) * 0.66f)
            fitWidth(p, weekday, (cx - r - box.left) * 0.74f)
        } else {
            x = cx; y = (box.top + cy - r) / 2f + 10f
            fitWidth(p, "WED", short * 0.6f)
            fitWidth(p, weekday, short * 0.68f)
            while (digitHeight(p) > (cy - r - box.top) * 0.5f) p.textSize *= 0.96f
        }
        c.drawText(weekday, x, middle(p, y), p)
    }
}
