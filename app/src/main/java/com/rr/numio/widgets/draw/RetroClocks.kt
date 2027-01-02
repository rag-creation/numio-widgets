package com.rr.numio.widgets.draw

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Dates
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import kotlin.math.min

/**
 * Clocks like old alarm clocks and games:
 *  - Segments: digits of seven bars, with the bars that are off still faintly there
 *  - LED board: small square lights, like a sign in a bus
 *  - Pocket game: a little console. Someone catches falling moons and takes one step a minute
 *  - Bricks: sixty bricks, one for each minute of the hour
 */
internal object RetroClocks {

    private fun ClockRenderer.Face.main() = if (card) seenOn(color, back) else color

    /** Light around what is lit, on a dark card. On a wallpaper a dark shadow helps more. */
    private fun ClockRenderer.Face.lit(color: Int) = fill(color, shadow).apply {
        if (!shadow && ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(back, 255)) < 0.12) setShadowLayer(9f, 0f, 0f, faint(color, 150))
    }

    // ── Segments ────────────────────────────────────────────────────────────
    /** Which bars make a digit: a is the top, then clockwise to f, and g is the one in the middle. */
    private val BARS = listOf("abcdef", "bc", "abged", "abgcd", "fgbc", "afgcd", "afgedc", "abc", "abcdefg", "abcdfg")

    private class Segments(val lit: Path, val off: Path, val bounds: RectF)

    /**
     * The time as big as fits in [box]: on one line, or hours above minutes.
     * [thick] is how thick a bar is, as a part of the height of a digit.
     */
    private fun segments(hours: String, minutes: String, box: RectF, stacked: Boolean, thick: Float, slant: Boolean): Segments {
        val lean = if (slant) 0.13f else 0f
        // All sizes are parts of the height of a digit: 0.12 between two digits, 0.3 for the colon
        val fixed = if (stacked) 0.12f else 0.54f
        val digits = if (stacked) 2 else 4
        val h = min(box.height() / if (stacked) 2.18f else 1f, box.width() / (digits * 0.5f + fixed + lean))
        val dw = ((box.width() / h - fixed - lean) / digits).coerceIn(0.5f, if (stacked) 0.72f else 0.66f)
        val wide = h * (dw * digits + fixed)
        val tall = if (stacked) h * 2.18f else h
        val left = box.centerX() - wide / 2f; val top = box.centerY() - tall / 2f
        val lit = Path(); val off = Path()
        val t = h * thick

        fun digit(ch: Char, x: Float, y: Float) {
            val on = ch.digitToIntOrNull()?.let { BARS[it] } ?: ""
            val k = t / 2f; val gap = t * 0.13f
            val x0 = x + k; val x1 = x + h * dw - k
            val y0 = y + k; val y1 = y + h / 2f; val y2 = y + h - k
            fun bar(name: Char, vararg at: Pair<Float, Float>) {
                val p = Path()
                at.forEachIndexed { i, (px, py) -> val sx = px + (y1 - py) * lean; if (i == 0) p.moveTo(sx, py) else p.lineTo(sx, py) }
                p.close()
                (if (name in on) lit else off).addPath(p)
            }
            fun flat(name: Char, yy: Float) = bar(name, x0 + gap to yy, x0 + k + gap to yy - k, x1 - k - gap to yy - k, x1 - gap to yy, x1 - k - gap to yy + k, x0 + k + gap to yy + k)
            fun up(name: Char, xx: Float, a: Float, b: Float) = bar(name, xx to a + gap, xx + k to a + k + gap, xx + k to b - k - gap, xx to b - gap, xx - k to b - k - gap, xx - k to a + k + gap)
            flat('a', y0); flat('g', y1); flat('d', y2)
            up('f', x0, y0, y1); up('b', x1, y0, y1); up('e', x0, y1, y2); up('c', x1, y1, y2)
        }

        if (stacked) listOf(hours, minutes).forEachIndexed { row, s -> s.forEachIndexed { i, ch -> digit(ch, left + i * h * (dw + 0.12f), top + row * h * 1.18f) } }
        else {
            var x = left
            (hours + minutes).forEachIndexed { i, ch ->
                digit(ch, x, top)
                x += h * dw + if (i == 1) h * 0.3f else h * 0.12f
            }
            val colon = left + h * (2 * dw + 0.12f + 0.15f)
            val dot = (t * 0.55f).coerceIn(h * 0.05f, h * 0.075f)
            for (part in listOf(0.3f, 0.7f)) {
                val cx = colon + h * (0.5f - part) * lean; val cy = top + h * part
                lit.addRect(cx - dot, cy - dot, cx + dot, cy + dot, Path.Direction.CW)
            }
        }
        return Segments(lit, off, RectF(left, top, left + wide, top + tall))
    }

    /** With a 12-hour clock the first digit stays off before ten, like on a real one. */
    private val ClockRenderer.Face.hoursOff get() = if (h24) hh else hour.toString().padStart(2, ' ')

    /** In capitals, with spaces that are wide enough to see between them */
    private fun ClockRenderer.Face.day(pattern: String) = Dates.capitals(pattern, now.time).replace(' ', '\u2002')
    private fun ClockRenderer.Face.wholeDay() = day("EEE") + "\u2002" + day("d MMM")

    /** Smaller for a longer date than [english], which always has its full size. */
    private fun room(p: Paint, text: String, english: String) = fitWidth(p, text, p.measureText(english) * 1.08f)

    private fun ClockRenderer.Face.label(size: Float, color: Int, align: Paint.Align, shadow: Boolean = false) =
        text(context, R.font.inter_tight, size, color, align, shadow).apply { fontVariationSettings = "'wght' 650" }

    fun segments(f: ClockRenderer.Face) = with(f) {
        val on = main()
        val dated = look.dated && !small
        val beside = dated && w >= 520f
        val box = RectF(32f, 34f, w - 32f, h - 34f)
        if (beside) box.right -= 150f else if (dated) box.bottom -= 50f
        val s = segments(hoursOff, mm, box, stacked = !board.wide, thick = THICK[look.bars] ?: 0.125f, slant = look.slant)
        // Fainter for a light colour, which would stand out more
        c.drawPath(s.off, fill(faint(on, (26 - 13 * ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(on, 255))).toInt())))
        c.drawPath(s.lit, lit(on))
        if (beside) {
            val p = label(34f, on, Paint.Align.LEFT, shadow)
            val x = w - 164f
            fitWidth(p, "30\u2002MAY", 114f)      // the same size every day, also with two digits
            c.drawRect(x, h / 2f - 42f, x + 3f, h / 2f + 42f, fill(faint(on, 120)))
            room(p, day("d MMM"), "30\u2002MAY"); room(p, day("EEE"), "30\u2002MAY")
            c.drawText(day("EEE"), x + 20f, h / 2f - 8f, p)
            c.drawText(day("d MMM"), x + 20f, h / 2f + 32f, p)
        } else if (dated) {
            val p = label(30f, on, Paint.Align.CENTER, shadow).apply { letterSpacing = 0.06f }
            fitWidth(p, wholeDay(), w - 56f)
            c.drawText(wholeDay(), w / 2f, s.bounds.bottom + 44f, p)
        }
    }

    private val THICK = mapOf("thin" to 0.07f, "normal" to 0.125f, "bold" to 0.16f)

    // ── LED board ───────────────────────────────────────────────────────────
    private val DOTS = listOf(
        "01110 10001 10011 10101 11001 10001 01110", "00100 01100 00100 00100 00100 00100 01110",
        "01110 10001 00001 00010 00100 01000 11111", "11111 00010 00100 00010 00001 10001 01110",
        "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110",
        "00110 01000 10000 11110 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
        "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00010 01100"
    ).map { it.split(" ") }
    private val COLON = listOf("0", "0", "1", "0", "1", "0", "0")

    fun led(f: ClockRenderer.Face) = with(f) {
        val on = main()
        val lines = if (board.wide) listOf("$hour:$mm") else listOf(hoursOff, mm)
        val pad = 26f
        // Sized for the longest time, so that the lights stay where they are all day
        val longest = if (board.wide) 25 else 11
        val high = if (board.wide) 7 else 16
        val pitch = min((w - pad * 2) / (longest + 2), (h - pad * 2) / (high + 2))
        val lit = HashSet<Pair<Int, Int>>()
        var used = 0
        lines.forEachIndexed { line, s ->
            var x = 0
            for (ch in s) {
                val rows = if (ch == ':') COLON else ch.digitToIntOrNull()?.let { DOTS[it] }
                rows?.forEachIndexed { y, row -> row.forEachIndexed { i, dot -> if (dot == '1') lit += x + i to y + line * 9 } }
                x += (if (ch == ':') 1 else 5) + 1
            }
            used = maxOf(used, x - 1)
        }
        // The same number of free lights on both sides
        fun count(room: Float, text: Int) = (room / pitch + 0.01f).toInt().let { if ((it - text) % 2 == 0) it else it - 1 }
        val cols = count(w - pad * 2, used); val rows = count(h - pad * 2, high)
        val left = (w - cols * pitch) / 2f; val top = (h - rows * pitch) / 2f
        val dx = (cols - used) / 2; val dy = (rows - high) / 2
        val off = fill(faint(on, 34)); val light = lit(on)
        val gap = pitch * 0.11f
        // Without a card, the lights that are off would only be a grid over the wallpaper
        for (pass in (if (card) 0 else 1)..1) for (y in 0 until rows) for (x in 0 until cols) {
            val isOn = (x - dx to y - dy) in lit
            if (isOn == (pass == 1)) c.drawRect(left + x * pitch + gap, top + y * pitch + gap, left + (x + 1) * pitch - gap, top + (y + 1) * pitch - gap, if (isOn) light else off)
        }
    }

    // ── Pocket game ─────────────────────────────────────────────────────────
    private const val GLASS = 0xFFB8C2A0.toInt()
    private const val LCD = 0xFF23281F.toInt()

    fun pocket(f: ClockRenderer.Face) = with(f) {
        // Always solid: a console you can look through is no console
        val body = ColorUtils.setAlphaComponent(color, 255)
        c.drawPath(board.cardPath(), fill(body))
        val part = inkOn(body)
        val screen = when {
            w >= 430f -> {
                dial(c, 49f, h / 2f, 31f, part, body)
                buttons(c, w - 48f, h / 2f, part, body, upright = true)
                RectF(94f, 26f, w - 94f, h - 26f)
            }
            h >= 350f -> {
                dial(c, 76f, h - 64f, 35f, part, body)
                buttons(c, w - 86f, h - 64f, part, body, upright = false)
                RectF(22f, 22f, w - 22f, h - 124f)
            }
            else -> RectF(20f, 20f, w - 20f, h - 20f)
        }
        c.drawRoundRect(screen, 34f, 34f, fill(LCD))
        c.drawRoundRect(RectF(screen).apply { inset(8f, 8f) }, 27f, 27f, fill(GLASS))
        val r = RectF(screen).apply { inset(26f, 24f) }
        fun time(box: RectF, stacked: Boolean) = segments(hoursOff, mm, box, stacked, 0.13f, false).also {
            c.drawPath(it.off, fill(faint(LCD, 18))); c.drawPath(it.lit, fill(LCD))
        }
        if (small) { time(r, stacked = !board.wide); return@with }
        if (r.width() > r.height() * 1.45f) {
            val half = r.width() * 0.52f
            val t = time(RectF(r.left, r.top, r.left + half, r.bottom - 36f), stacked = false)
            val p = label(26f, LCD, Paint.Align.LEFT)
            fitWidth(p, "WED\u200230\u2002MAY", half)
            room(p, wholeDay(), "WED\u200230\u2002MAY")
            c.drawText(wholeDay(), t.bounds.left, t.bounds.bottom + 36f, p)
            catcher(c, RectF(r.left + half + 16f, r.top, r.right, r.bottom + 6f), minute)
        } else {
            val t = time(RectF(r.right - r.width() * 0.56f, r.top, r.right, r.top + 64f), stacked = false)
            val p = label(29f, LCD, Paint.Align.LEFT)
            fitWidth(p, "30\u2002MAY", r.width() * 0.4f)
            room(p, day("d MMM"), "30\u2002MAY"); room(p, day("EEE"), "30\u2002MAY")
            c.drawText(day("EEE"), r.left + 2f, middle(p, t.bounds.centerY() - p.textSize * 0.56f), p)
            c.drawText(day("d MMM"), r.left + 2f, middle(p, t.bounds.centerY() + p.textSize * 0.56f), p)
            catcher(c, RectF(r.left, t.bounds.bottom + 14f, r.right, r.bottom + 6f), minute)
        }
    }

    private fun dial(c: Canvas, x: Float, y: Float, r: Float, part: Int, body: Int) {
        c.drawCircle(x, y, r, fill(part))
        c.drawCircle(x, y, r * 0.36f, fill(ColorUtils.blendARGB(part, body, 0.2f)))
        for ((dx, dy) in listOf(0f to -1f, 1f to 0f, 0f to 1f, -1f to 0f)) c.drawCircle(x + dx * r * 0.68f, y + dy * r * 0.68f, r * 0.11f, fill(body))
    }

    private fun buttons(c: Canvas, x: Float, y: Float, part: Int, body: Int, upright: Boolean) {
        // Red, but not on a red console
        val red = 0xFFC8372D.toInt().let { if (ColorUtils.calculateContrast(it, body) >= 1.5) it else part }
        fun pill(cx: Float, cy: Float, color: Int) = c.drawRoundRect(RectF(cx - 21f, cy - 10f, cx + 21f, cy + 10f), 10f, 10f, fill(color))
        val holes = fill(ColorUtils.blendARGB(body, part, 0.45f))
        if (upright) {
            pill(x, y - 46f, red); pill(x, y - 15f, part)
            for (i in -1..1) for (j in 0..1) c.drawCircle(x + i * 15f, y + 26f + j * 15f, 3.6f, holes)
        } else {
            pill(x - 24f, y + 12f, part); pill(x + 27f, y - 12f, red)
        }
    }

    /** In which of the three places a moon comes down in a minute, and where he stands then */
    fun place(minute: Int) = intArrayOf(0, 1, 2, 1)[Math.floorMod(minute, 4)]

    /** Three moons are always falling, one step a minute, and he is always there in time. Everything else is switched off, like on the glass of an old game. */
    private fun catcher(c: Canvas, box: RectF, minute: Int) {
        val s = min(box.width() / 360f, box.height() / 276f)
        c.save()
        c.translate(box.centerX() - 180f * s, box.bottom - 276f * s)
        c.scale(s, s)
        for (on in listOf(false, true)) {
            val p = fill(if (on) LCD else faint(LCD, 20))
            for (x in 0..2) {
                val cx = 48f + x * 132f
                for (row in 0..2) if ((place(minute + 3 - row) == x) == on) c.drawPath(moon(cx, 18f + row * 50f), p)
                if ((place(minute) == x) == on) c.drawPath(catching(cx, 228f), p)
            }
        }
        c.drawRect(-6f, 267f, 366f, 274f, fill(LCD))
        c.restore()
    }

    private fun moon(x: Float, y: Float) = Path().apply {
        addCircle(x, y, 17f, Path.Direction.CW)
        op(Path().apply { addCircle(x + 9f, y - 6f, 14f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
    }

    /** Someone holding up a basket, as one outline: switched off, no part may look darker than another. */
    private fun catching(x: Float, y: Float): Path {
        val lines = Path().apply {
            moveTo(-28f, -68f); lineTo(-25f, -34f); lineTo(0f, -20f); lineTo(25f, -34f); lineTo(28f, -68f)
            moveTo(0f, -24f); lineTo(0f, -3f)
            moveTo(-24f, 35f); lineTo(-15f, 35f); lineTo(0f, -4f); lineTo(15f, 35f); lineTo(24f, 35f)
        }
        val body = Path()
        fill(LCD).apply { style = Paint.Style.STROKE; strokeWidth = 8f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }.getFillPath(lines, body)
        body.op(Path().apply { addCircle(0f, -43f, 13f, Path.Direction.CW) }, Path.Op.UNION)
        body.op(Path().apply { moveTo(-34f, -92f); lineTo(34f, -92f); lineTo(26f, -66f); lineTo(-26f, -66f); close() }, Path.Op.UNION)
        body.offset(x, y)
        return body
    }

    // ── Bricks ──────────────────────────────────────────────────────────────
    private val WALL = listOf(0xFFE0342B, 0xFFFF7A5C, 0xFFFFC21A, 0xFF7FB069, 0xFF6FA8FF).map { it.toInt() }

    /** Column and row of the brick that goes in each minute: from the bottom row up, hopping from side to side */
    fun brick(minute: Int): Pair<Int, Int> { val row = 4 - minute / 12; return (minute * 7 + row * 3) % 12 to row }

    fun bricks(f: ClockRenderer.Face) = with(f) {
        val tall = h > 380f
        val pad = 30f; val top = 36f
        val bw = (w - pad * 2) / 12f; val bh = if (tall) 27f else if (small) 18f else 20f
        for (i in 0 until 60) {
            val (col, row) = brick(i)
            val box = RectF(pad + col * bw + 2f, top + row * bh + 2f, pad + (col + 1) * bw - 2f, top + (row + 1) * bh - 2f)
            if (i < minute) c.drawRect(box, fill(faint(ink, 20))) else c.drawRect(box, fill(WALL[row], shadow))
        }
        val from = top + 5 * bh
        val to = if (small) h - 20f else h - 92f
        val p = type(R.font.press_start, 120f, ink)
        fitWidth(p, "88:88", w - if (small) 44f else 64f)
        while (digitHeight(p) > (to - from) * 0.62f) p.textSize *= 0.96f
        c.drawText("$hour:$mm", w / 2f + p.textSize * 0.06f, middle(p, (from + to) / 2f + 4f), p)
        if (small) return@with
        // The ball is on its way to the next brick
        val on = main()
        val x = pad + (brick(minute).first + 0.5f) * bw
        val side = if (x > w / 2f) -1f else 1f
        val paddle = (x + side * 40f).coerceIn(pad + 46f, w - pad - 46f)
        fun square(cx: Float, cy: Float, size: Float, color: Int) = c.drawRect(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f, fill(color, shadow && size > 9f))
        square(x, h - 76f, 13f, ink)
        square(x + side * 14f, h - 64f, 7f, faint(ink, 120))
        square(x + side * 24f, h - 55f, 5f, faint(ink, 70))
        c.drawRect(paddle - 42f, h - 46f, paddle + 42f, h - 32f, fill(on, shadow))
    }
}
