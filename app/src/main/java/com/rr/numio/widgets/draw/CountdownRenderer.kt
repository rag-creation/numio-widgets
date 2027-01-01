package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Countdown
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Days until a day you look forward to:
 *  - Fireworks: one more in the sky each day of the last ten
 *  - Pookalam: a flower carpet that gets one more ring each day of the last ten, like at Onam
 *  - Flip board: like the boards in old stations
 *  - Words
 *  - High score: like the end of an old game. Counting up, there is a new level every 30 days
 */
object CountdownRenderer {

    private const val TURN = 2 * PI.toFloat()

    fun render(context: Context, width: Int, height: Int, look: Look, small: Boolean = false, left: Countdown = Countdown.of(look)): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        c.save()
        if (look.card) {
            board.drawCard(fill(look.backPaint))
            c.clipPath(board.cardPath())
        }
        val ink = if (look.card) inkOn(look.back) else Look.CREAM
        if (look.style == "fireworks") fireworks(c, board, look.first, ink, left, inside = !look.card)     // may reach the edges of a card
        if (look.card) board.fitInside(round = look.style == "pookalam" && small)
        when (look.style) {
            "pookalam" -> pookalam(context, board, look, left, ink, small)
            "flip" -> flip(context, board, look, left, ink, small)
            "words" -> words(context, board, look, left, ink, small)
            "score" -> score(context, board, look, left, ink, small)
            else -> sky(context, board, left, ink, small)
        }
        c.restore()
        return board.bitmap
    }

    /** How far the last ten days have come: 1 on the first of them, 10 the day before, 11 on the day. Counting up, all ten are there. */
    private fun steps(left: Countdown) = if (left.since) 10 else if (left.days < 0) 1 else (11 - left.days).coerceIn(1, 11)

    /** Centred lines, as big as fits in a [w] × [h] box around (x, y). */
    private fun block(c: Canvas, p: Paint, lines: List<String>, x: Float, y: Float, w: Float, h: Float, last: Int? = null) {
        lines.forEach { fitWidth(p, it, w) }
        val step = min(p.textSize * 1.02f, h / lines.size)
        p.textSize = min(p.textSize, step / 1.02f)
        val normal = p.color
        lines.forEachIndexed { i, s ->
            p.color = if (i == lines.lastIndex && last != null) last else normal
            c.drawText(s, x, y - step * lines.size / 2f + step * (i + 0.76f), p)
        }
    }

    /** "Happy New Year 2027" as Happy / New Year / 2027: short words share a line. */
    private fun lines(text: String): List<String> {
        val out = mutableListOf<String>()
        for (word in text.split(" ").filter { it.isNotEmpty() }) {
            if (out.isNotEmpty() && out.last().length + word.length < 8) out[out.lastIndex] = "${out.last()} $word" else out += word
        }
        return out
    }

    // ── Fireworks ───────────────────────────────────────────────────────────
    /** Where each one opens (parts of the width and height) and how big it is */
    private val SKY = listOf(
        Triple(0.72f, 0.2f, 62f), Triple(0.24f, 0.26f, 50f), Triple(0.49f, 0.13f, 36f), Triple(0.9f, 0.45f, 38f),
        Triple(0.09f, 0.5f, 34f), Triple(0.5f, 0.34f, 48f), Triple(0.86f, 0.76f, 30f), Triple(0.13f, 0.8f, 32f),
        Triple(0.33f, 0.06f, 26f), Triple(0.95f, 0.07f, 30f), Triple(0.62f, 0.95f, 26f)
    )

    private fun fireworks(c: Canvas, board: Board, accent: Int, ink: Int, left: Countdown, inside: Boolean) {
        val dark = ink == Look.CREAM
        val others = if (dark) listOf(0xFFFF7A5C, 0xFF6FD3D6, 0xFFF2A7BE, 0xFFFFE9B0) else listOf(0xFFC0392B, 0xFF1F3A8A, 0xFF4A3B73, 0xFF24452F)
        val colours = listOf(accent) + others.map { it.toInt() }
        val rnd = Random(11)
        val star = fill(faint(ink, 120))
        repeat(26) { c.drawCircle(rnd.nextFloat() * board.w, rnd.nextFloat() * board.h, 0.8f + rnd.nextFloat(), star) }
        SKY.take(steps(left)).forEachIndexed { i, (x, y, r) ->
            // Those behind the text are far away and dim, so it stays readable
            val behind = y > 0.3f
            if (behind) c.saveLayerAlpha(null, 85)
            // Without a card there is no edge that could hide a part of it, so all of it stays inside
            val room = r * 1.25f
            val bx = if (inside) (x * board.w).coerceIn(room, board.w - room) else x * board.w
            val by = if (inside) (y * board.h).coerceIn(room, board.h - room) else y * board.h
            burst(c, bx, by, r, colours[i % colours.size], Random(40 + i), dark)
            if (behind) c.restore()
        }
    }

    private fun burst(c: Canvas, x: Float, y: Float, r: Float, color: Int, rnd: Random, dark: Boolean) {
        if (dark) c.drawCircle(x, y, r * 1.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(x, y, r * 1.2f, faint(color, 70), faint(color, 0), Shader.TileMode.CLAMP)
        })
        val tip = ColorUtils.blendARGB(color, if (dark) 0xFFFFFFFF.toInt() else INK, 0.4f)
        val n = 18
        for (i in 0 until n) {
            val a = TURN * i / n + (rnd.nextFloat() - 0.5f) * 0.12f
            val far = r * (if (i % 2 == 0) 1f else 0.72f) * (0.92f + rnd.nextFloat() * 0.12f)
            val fall = far * far * 0.0016f                      // the ends drop a little
            val ex = x + far * cos(a); val ey = y + far * sin(a) + fall
            val ray = fill(faint(color, 210)).apply { style = Paint.Style.STROKE; strokeWidth = r * 0.035f + 0.7f; strokeCap = Paint.Cap.ROUND }
            c.drawPath(Path().apply {
                moveTo(x + far * 0.3f * cos(a), y + far * 0.3f * sin(a))
                quadTo(x + far * 0.7f * cos(a), y + far * 0.7f * sin(a) + fall * 0.2f, ex, ey)
            }, ray)
            c.drawCircle(ex, ey, r * 0.045f + 0.8f, fill(tip))
        }
    }

    private fun sky(context: Context, board: Board, left: Countdown, ink: Int, small: Boolean) {
        val c = board.canvas
        val x = board.w / 2f
        if (left.isToday) {
            val p = text(context, R.font.dmserif_display, 92f, ink, Paint.Align.CENTER, shadow = ink == Look.CREAM)
            block(c, p, lines(left.greeting), x, board.h * 0.61f, board.w - 48f, board.h * 0.68f)
            return
        }
        val tall = board.h > 380f
        val p = text(context, R.font.dmserif_display, if (small) 210f else if (tall) 200f else 158f, ink, Paint.Align.CENTER, shadow = ink == Look.CREAM)
        fitWidth(p, left.number, board.w - 50f)
        if (small) { c.drawText(left.number, x, middle(p, board.h / 2f), p); return }
        c.drawText(left.number, x, middle(p, board.h - if (tall) 190f else 140f), p)
        val n = text(context, R.font.dmserif_display, if (board.wide) 40f else 32f, ink, Paint.Align.CENTER, shadow = ink == Look.CREAM)
        val note = "${left.unit} ${left.rest}"
        fitWidth(n, note, board.w - 44f)
        c.drawText(note, x, board.h - if (tall) 62f else 36f, n)
    }

    // ── Pookalam ────────────────────────────────────────────────────────────
    /** Marigold, orange, white, red, leaf, pink, purple */
    private val FLOWERS = listOf(0xFFFFC21A, 0xFFF0701E, 0xFFFFF8EA, 0xFFC92A2A, 0xFF5E9C48, 0xFFE86A9A, 0xFF7B3FA0).map { it.toInt() }

    private fun pookalam(context: Context, board: Board, look: Look, left: Countdown, ink: Int, small: Boolean) {
        val c = board.canvas
        val named = !small
        val cx: Float; val cy: Float; val r: Float
        when {
            named && board.wide -> { cx = 148f; cy = board.h / 2f; r = 132f }
            named && board.h > 380f -> { cx = board.w / 2f; cy = board.h * 0.42f; r = 136f }
            named -> { cx = board.w / 2f; cy = 126f; r = 110f }
            else -> { cx = board.w / 2f; cy = board.h / 2f; r = 140f }
        }
        c.save()
        c.translate(cx, cy)
        c.scale(r / 140f, r / 140f)
        val shown = steps(left).coerceAtMost(10)
        // The first ring is in the middle and the carpet grows outwards
        for (i in 9 downTo 0) ring(c, i, i < shown, ink)
        c.drawCircle(0f, 0f, 47f, fill(look.first))
        val on = inkOn(look.first)
        if (left.isToday) petals(c, on) else {
            val p = text(context, R.font.anton, 62f, on, Paint.Align.CENTER)
            fitWidth(p, left.number, 74f)
            c.drawText(left.number, 0f, middle(p, 0f), p)
        }
        c.restore()
        if (!named) return
        val shadow = look.needsShadow
        val note = if (left.isToday) left.greeting else "${left.unit} ${left.rest}"
        if (board.wide) {
            val p = text(context, R.font.dmserif_display, 62f, ink, Paint.Align.CENTER, shadow)
            block(c, p, lines(note), (292f + board.w - 20f) / 2f, board.h / 2f, board.w - 312f, 230f)
        } else {
            val p = text(context, R.font.dmserif_display, if (board.h > 380f) 40f else 31f, ink, Paint.Align.CENTER, shadow)
            fitWidth(p, note, board.w - 40f)
            c.drawText(note, cx, board.h - if (board.h > 380f) 54f else 27f, p)
        }
    }

    /** Ring [i] from the middle. One that hasn't been laid yet is only a chalk line. */
    private fun ring(c: Canvas, i: Int, laid: Boolean, ink: Int) {
        val step = 9.2f
        val near = 47f + i * step; val far = near + step
        if (!laid) {
            c.drawCircle(0f, 0f, far - 1f, fill(faint(ink, 46)).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f })
            return
        }
        val color = FLOWERS[(i * 3 + 1) % FLOWERS.size]
        val next = FLOWERS[(i * 3 + 4) % FLOWERS.size]
        c.drawCircle(0f, 0f, far, fill(color))
        val n = if (i < 3) 16 else if (i < 6) 24 else 32
        for (k in 0 until n) {
            c.save()
            c.rotate(360f * k / n + if (i % 2 == 0) 0f else 180f / n)
            val half = near * PI.toFloat() / n
            when (i % 3) {
                0 -> c.drawPath(Path().apply {                                   // pointed petals
                    moveTo(-half, -near); quadTo(-half * 0.7f, -far + 1f, 0f, -far); quadTo(half * 0.7f, -far + 1f, half, -near); close()
                }, fill(next))
                1 -> c.drawCircle(0f, -(near + far) / 2f, step * 0.33f, fill(next))
                else -> c.drawPath(Path().apply { moveTo(-half, -near); lineTo(0f, -far + 0.8f); lineTo(half, -near); close() }, fill(next))
            }
            c.restore()
        }
        // Loose petals make the edge a little rough, like real flowers
        val rnd = Random(i)
        repeat(n) {
            val a = rnd.nextFloat() * TURN; val r = far - rnd.nextFloat() * 3f
            c.drawCircle(r * cos(a), r * sin(a), 1.1f, fill(ColorUtils.blendARGB(color, 0xFFFFFFFF.toInt(), rnd.nextFloat() * 0.5f)))
        }
    }

    private fun petals(c: Canvas, ink: Int) {
        for (k in 0 until 8) {
            c.save(); c.rotate(45f * k)
            c.drawOval(RectF(-7f, -38f, 7f, -9f), fill(ink)); c.restore()
        }
    }

    // ── Flip board ──────────────────────────────────────────────────────────
    private fun flip(context: Context, board: Board, look: Look, left: Countdown, ink: Int, small: Boolean) {
        val c = board.canvas
        val x = board.w / 2f
        if (left.isToday) {
            val rows = left.greeting.uppercase(Locale.getDefault()).split(" ").filter { it.isNotEmpty() }
            if (rows.all { row -> row.length <= 10 && row.all { it.code in 33..0x24F } }) {
                val longest = rows.maxOf { it.length }
                val th = min((board.h - 60f) / rows.size, (board.w - 48f) / longest / 0.68f) * 0.94f
                rows.forEachIndexed { i, row -> flaps(context, c, row, x, board.h / 2f + (i - (rows.size - 1) / 2f) * th * 1.07f, th, board.w - 40f, look.first) }
            } else block(c, text(context, R.font.anton, 90f, ink, Paint.Align.CENTER, look.needsShadow), lines(left.greeting), x, board.h / 2f, board.w - 48f, board.h - 60f)
            return
        }
        val tall = board.h > 380f
        val th = if (small) 210f else if (tall) 200f else 158f
        flaps(context, c, left.number, x, if (small) board.h / 2f else if (tall) board.h * 0.4f else 118f, th, board.w - 48f, look.first)
        if (small) return
        val p = text(context, R.font.anton, if (board.wide) 38f else 31f, ink, Paint.Align.CENTER, look.needsShadow).apply { letterSpacing = 0.05f }
        val note = "${left.unit} ${left.rest}".uppercase(Locale.getDefault())
        fitWidth(p, note, board.w - 50f)
        c.drawText(note, x, board.h - if (tall) 74f else 40f, p)
    }

    /** One row of flaps, centred on (x, y), [h] tall or less if it would be wider than [w]. */
    private fun flaps(context: Context, c: Canvas, s: String, x: Float, y: Float, h: Float, w: Float, color: Int) {
        fun wide(ch: Char) = if (ch == ':') 0.24f else 0.68f
        val gap = 0.045f
        val total = s.sumOf { wide(it).toDouble() }.toFloat() + gap * (s.length - 1)
        val th = min(h, w / total)
        val on = inkOn(color)
        val dark = ColorUtils.blendARGB(color, 0xFF000000.toInt(), 0.12f)
        var left = x - total * th / 2f
        for (ch in s) {
            val tw = wide(ch) * th
            val p = text(context, R.font.anton, th * 0.72f, on, Paint.Align.CENTER)
            fitWidth(p, ch.toString(), tw * 0.86f)
            if (ch == ':') {
                for (d in listOf(-0.14f, 0.14f)) c.drawCircle(left + tw / 2f, y + d * th, th * 0.055f, fill(color))
            } else {
                val box = RectF(left, y - th / 2f, left + tw, y + th / 2f)
                val round = th * 0.09f
                c.drawRoundRect(box, round, round, fill(color, shadow = true))
                c.save(); c.clipRect(left, y - th / 2f, left + tw, y)
                c.drawRoundRect(box, round, round, fill(dark)); c.restore()
                c.drawText(ch.toString(), left + tw / 2f, middle(p, y), p)
                // The slit between the two halves, with the hinges
                c.drawRect(left, y - th * 0.009f, left + tw, y + th * 0.009f, fill(ColorUtils.blendARGB(color, 0xFF000000.toInt(), 0.45f)))
                for (side in listOf(left, left + tw - th * 0.035f)) c.drawRect(side, y - th * 0.05f, side + th * 0.035f, y + th * 0.05f, fill(ColorUtils.blendARGB(color, 0xFF000000.toInt(), 0.45f)))
            }
            left += tw + gap * th
        }
    }

    // ── High score ──────────────────────────────────────────────────────────
    private const val LEVEL = 30

    private fun score(context: Context, board: Board, look: Look, left: Countdown, ink: Int, small: Boolean) {
        val c = board.canvas
        val shadow = look.needsShadow
        val x = board.w / 2f
        val accent = if (look.card) seenOn(look.first, look.back) else look.first
        fun pixels(size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER) = text(context, R.font.press_start, size, color, align, shadow)
        if (left.isToday) {
            val rows = lines(left.greeting.uppercase(Locale.getDefault()))
            block(c, pixels(58f, ink).apply { rows.forEach { fitWidth(this, it, board.w - 56f) }; textSize *= 0.9f }, rows, x, board.h / 2f, board.w - 56f, board.h * 0.66f, accent)
            return
        }
        val number = pixels(if (small) 150f else if (board.h > 380f) 130f else 104f, ink)
        fitWidth(number, left.number, board.w - if (small) 40f else 56f)
        if (small) { c.drawText(left.number, x, middle(number, board.h / 2f), number); return }

        val levels = look.levels && left.since
        val head = left.unit + if (left.days < 0 || left.since) (if (left.title.isBlank()) " ago" else " since") else if (left.title.isBlank()) " to go" else " to"
        val small1 = pixels(24f, accent)
        fitWidth(small1, head.uppercase(Locale.ENGLISH), board.w - 80f)
        c.drawText(head.uppercase(Locale.ENGLISH), x, 62f, small1)
        val name = board.h - if (levels) 100f else 48f
        if (left.title.isNotBlank()) {
            val t = pixels(24f, ink)
            val title = left.title.uppercase(Locale.getDefault())
            fitWidth(t, title, board.w - 72f)
            c.drawText(title, x, name, t)
        }
        val room = name - 28f - 70f
        while (digitHeight(number) > room * 0.8f) number.textSize *= 0.96f
        c.drawText(left.number, x, middle(number, 70f + room / 2f), number)
        if (!levels) return
        val days = -left.days
        val edge = 40f
        val p = pixels(14f, ink, Paint.Align.LEFT)
        val level = "LEVEL ${days / LEVEL + 1}"; val next = "NEXT ${(days / LEVEL + 1) * LEVEL}"
        fitWidth(p, "$level  $next", board.w - edge * 2)
        c.drawText(level, edge, board.h - 66f, p)
        p.textAlign = Paint.Align.RIGHT
        c.drawText(next, board.w - edge, board.h - 66f, p)
        val step = (board.w - edge * 2 + 5f) / 10f
        // The first one is there from the start of a level, so the bar is never empty
        val done = days % LEVEL * 10 / LEVEL + 1
        for (i in 0 until 10) c.drawRect(edge + i * step, board.h - 56f, edge + (i + 1) * step - 5f, board.h - 38f, if (i < done) fill(accent, shadow) else fill(faint(ink, 50)))
    }

    // ── Words ───────────────────────────────────────────────────────────────
    private fun words(context: Context, board: Board, look: Look, left: Countdown, ink: Int, small: Boolean) {
        val shadow = look.needsShadow
        if (left.isToday) {
            val all = lines(left.greeting)
            wordLines(context, board, all.mapIndexed { i, s -> s to if (i == all.lastIndex) look.first else ink }, null, ink, shadow)
            return
        }
        val hours = left.isLastDay && left.minutes >= 60
        val n = if (hours) left.minutes / 60 else if (left.isLastDay) left.minutes else kotlin.math.abs(left.days)
        val number = if (n <= 99) Words.number(n).mapIndexed { i, s -> if (i == 0) Words.capital(s) else s } else listOf("$n")
        val unit = if (hours && n == 1) "hour" else left.unit
        val more = if (hours && left.minutes % 60 > 0) "and ${left.minutes % 60} min " else ""
        wordLines(context, board, number.map { it to ink } + (unit to look.first), if (small) null else more + left.rest, ink, shadow)
    }
}
