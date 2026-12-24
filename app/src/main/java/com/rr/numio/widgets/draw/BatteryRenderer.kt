package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.rr.numio.widgets.Battery
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Battery widget designs, drawn on a [Board] shaped like the widget:
 *  - Tank: the whole tile fills up like a tank
 *  - Hundred dots: one dot for each percent
 *  - Petals: a flower with ten petals, one for each 10%
 *  - Ring: a thick ring around the number
 *  - Words: the level written out
 */
object BatteryRenderer {

    private const val LOW = 0xFFFF6B57.toInt()

    fun render(context: Context, width: Int, height: Int, look: Look, battery: Battery, small: Boolean = false): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas

        val color = if (battery.low) LOW else look.first
        val card = look.card
        if (card) {
            board.drawCard(fill(look.backPaint))
            board.fitInside(round = look.style == "petals" || look.style == "ring")
        }
        // On the wallpaper: light ink with a soft shadow, so it reads anywhere
        val ink = if (card) inkOn(look.back) else Look.CREAM
        when (look.style) {
            "dots" -> dots(context, board, battery, color, ink, shadow = look.needsShadow, small)
            "petals" -> petals(context, board, battery, color, ink, shadow = look.needsShadow, small)
            "ring" -> ring(context, board, battery, color, ink, shadow = look.needsShadow, small)
            "words" -> words(context, board, battery, color, ink, shadow = look.needsShadow, small)
            else -> tank(context, board, battery, color, ink, shadow = look.needsShadow, small, card)
        }
        return board.bitmap
    }

    // ── helpers ─────────────────────────────────────────────────────────────
    private fun number(b: Battery) = b.percent?.toString() ?: "--"

    // ── Tank ────────────────────────────────────────────────────────────────
    private fun tank(context: Context, board: Board, b: Battery, color: Int, ink: Int, shadow: Boolean, small: Boolean, card: Boolean) {
        val c = board.canvas; val w = board.w; val h = board.h
        val percent = b.percent ?: 0
        val y = h - 2f - (h - 4f) * percent / 100f
        val wave = if (percent in 1..99) 7f else 0f
        val liquid = Path().apply {
            moveTo(0f, y)
            // Whole waves of about 150 units each
            val waves = (w / 150f).roundToInt().coerceAtLeast(1)
            val q = w / waves / 4f
            repeat(waves) {
                rQuadTo(q, -wave * 2, q * 2, 0f)
                rQuadTo(q, wave * 2, q * 2, 0f)
            }
            lineTo(w, h); lineTo(0f, h); close()
        }
        val tile = Path().apply { addRoundRect(board.card, Board.CORNER, Board.CORNER, Path.Direction.CW) }

        // Text is drawn twice: once for the empty part, once (in a readable ink) inside the liquid
        fun label(textColor: Int, shadow: Boolean) {
            if (small) {
                // One cell: just the number, as big as it fits
                val big = text(context, R.font.anton, 190f, textColor, Paint.Align.CENTER, shadow)
                while (big.measureText(number(b)) > 232f) big.textSize *= 0.95f
                val r = android.graphics.Rect().also { big.getTextBounds("88", 0, 2, it) }
                c.drawText(number(b), w / 2f, h / 2f - r.exactCenterY(), big)
                if (b.charging) bolt(c, w / 2f, h - 42f, 46f, fill(textColor, shadow))
                return
            }
            val num = text(context, R.font.anton, 128f, textColor, Paint.Align.LEFT, shadow)
            c.drawText(number(b), 30f, 164f, num)
            if (b.percent != null) {
                val x = 30f + num.measureText(number(b)) + 8f
                c.drawText("%", x, 164f, text(context, R.font.anton, 52f, textColor, Paint.Align.LEFT, shadow))
            }
            if (b.charging) bolt(c, w - 50f, h - 52f, 44f, fill(textColor, shadow))
        }
        if (!card) {
            // No background: a thin outline still shows how much is missing
            val rim = RectF(board.card).apply { inset(3f, 3f) }
            c.drawRoundRect(rim, Board.CORNER - 3f, Board.CORNER - 3f, fill(ink, true).apply {
                style = Paint.Style.STROKE; strokeWidth = 5f
            })
        }
        label(ink, shadow)
        if (percent > 0) {
            val level = Path(liquid).apply { op(tile, Path.Op.INTERSECT) }
            c.drawPath(level, fill(color))
            c.save()
            c.clipPath(level)
            label(inkOn(color), shadow = false)
            c.restore()
        }
    }

    // ── Hundred dots ────────────────────────────────────────────────────────
    private fun dots(context: Context, board: Board, b: Battery, color: Int, ink: Int, shadow: Boolean, small: Boolean) {
        val c = board.canvas
        val lit = fill(color, shadow)
        val off = fill(faint(ink, 46))
        val percent = b.percent ?: 0
        if (board.wide) {
            dotsSideways(context, board, b, lit, off, ink, shadow)
            return
        }
        // The rows and columns spread out to fill the card
        val top = 40f; val bottom = board.h - if (small) 146f else 102f
        val dx = (board.w - 84f) / 9f; val dy = (bottom - top) / 9f
        val r = (min(dx, dy) * 0.36f).coerceAtMost(9f)
        for (i in 0 until 100) {
            val x = 42f + (i % 10) * dx
            val y = bottom - (i / 10) * dy      // fills from the bottom row up
            c.drawCircle(x, y, r, if (i < percent) lit else off)
        }
        if (small) {
            val big = text(context, R.font.anton, 96f, ink, Paint.Align.LEFT, shadow)
            c.drawText(number(b), 34f, board.h - 32f, big)
            if (b.charging) bolt(c, board.w - 54f, board.h - 68f, 56f, lit)
            return
        }
        val p = text(context, R.font.anton, 44f, ink, Paint.Align.LEFT, shadow)
        c.drawText(number(b) + if (b.percent != null) "%" else "", 34f, board.h - 30f, p)
        if (b.charging) bolt(c, board.w - 50f, board.h - 48f, 34f, lit)
    }

    /** Wide and low: the number on the left, the dots beside it, filling from the left. */
    private fun dotsSideways(context: Context, board: Board, b: Battery, lit: Paint, off: Paint, ink: Int, shadow: Boolean) {
        val c = board.canvas
        val rows = if (board.w > 700f) 5 else 10
        val columns = 100 / rows
        val top = 48f; val bottom = board.h - 48f
        val dy = (bottom - top) / (rows - 1)
        val right = board.w - 46f
        val left = if (rows == 10) right - (bottom - top) else 230f
        val dx = (right - left) / (columns - 1)
        val r = (min(dx, dy) * 0.36f).coerceAtMost(11f)
        for (i in 0 until 100) {
            c.drawCircle(left + (i / rows) * dx, bottom - (i % rows) * dy, r, if (i < (b.percent ?: 0)) lit else off)
        }
        val p = text(context, R.font.anton, 120f, ink, Paint.Align.LEFT, shadow)
        while (p.measureText(number(b)) > left - 60f) p.textSize *= 0.95f
        val box = android.graphics.Rect().also { p.getTextBounds("88", 0, 2, it) }
        c.drawText(number(b), 34f, board.h / 2f - box.exactCenterY(), p)
        if (b.charging) bolt(c, 56f, board.h - 54f, 40f, lit)
    }

    // ── Petals ──────────────────────────────────────────────────────────────
    private fun petals(context: Context, board: Board, b: Battery, color: Int, ink: Int, shadow: Boolean, small: Boolean) {
        val c = board.canvas
        // A little smaller than the card, so the petals keep clear of the edge
        c.translate(board.w / 2f, board.h / 2f)
        c.scale(0.95f, 0.95f)
        c.translate(-150f, -150f)
        val percent = b.percent ?: 0
        val petal = Path().apply {
            moveTo(150f, 92f)
            cubicTo(116f, 74f, 118f, 22f, 150f, 16f)
            cubicTo(182f, 22f, 184f, 74f, 150f, 92f)
            close()
        }
        for (i in 0 until 10) {
            c.save()
            c.rotate(i * 36f, 150f, 150f)
            c.drawPath(petal, fill(faint(ink, 40)))
            val share = ((percent - i * 10) / 10f).coerceIn(0f, 1f)
            if (share > 0f) {
                // The last petal grows from the centre
                c.scale(share, share, 150f, 92f)
                c.drawPath(petal, fill(color, shadow))
            }
            c.restore()
        }
        c.drawCircle(150f, 150f, if (small) 68f else 52f, fill(ink, shadow))
        val on = inkOn(ink)
        val size = (if (percent == 100) 46f else 54f) * if (small) 1.4f else 1f
        val p = text(context, R.font.baloo2_extrabold, size, on, Paint.Align.CENTER)
        val r = android.graphics.Rect().also { p.getTextBounds("88", 0, 2, it) }
        val cy = if (b.charging) (if (small) 138f else 142f) else 150f
        c.drawText(number(b), 150f, cy - r.exactCenterY(), p)
        if (b.charging) bolt(c, 150f, if (small) 191f else 181f, if (small) 30f else 22f, fill(on))
    }

    // ── Ring ────────────────────────────────────────────────────────────────
    private fun ring(context: Context, board: Board, b: Battery, color: Int, ink: Int, shadow: Boolean, small: Boolean) {
        val c = board.canvas
        c.translate((board.w - 300f) / 2f, (board.h - 300f) / 2f)
        val width = if (small) 34f else 28f
        val box = RectF(46f, 46f, 254f, 254f)
        val line = fill(faint(ink, 40)).apply { style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND }
        c.drawArc(box, 0f, 360f, false, line)
        val percent = b.percent ?: 0
        if (percent > 0) c.drawArc(box, -90f, 3.6f * percent, false, Paint(line).apply {
            this.color = color
            if (shadow) setShadowLayer(4f, 1f, 2f, SHADOW)
        })
        val p = text(context, R.font.anton, if (small) 108f else 88f, ink, Paint.Align.CENTER, shadow)
        fitWidth(p, number(b), 144f)
        val cy = if (b.charging) 136f else 150f
        c.drawText(number(b), 150f, middle(p, cy), p)
        if (b.charging) bolt(c, 150f, 206f, 32f, fill(color, shadow))
    }

    // ── Words ───────────────────────────────────────────────────────────────
    private fun words(context: Context, board: Board, b: Battery, color: Int, ink: Int, shadow: Boolean, small: Boolean) {
        val spoken = when (b.percent) {
            null -> listOf("Not", "known")
            100 -> listOf("One", "hundred")
            else -> Words.number(b.percent)
        }
        val lines = spoken.mapIndexed { i, w -> (if (i == 0) Words.capital(w) else w) to (if (i == 0) color else ink) }
        val note = when {
            small || b.percent == null -> null
            b.charging -> "percent, charging"
            else -> "percent"
        }
        wordLines(context, board, lines, note, ink, shadow)
    }
}
