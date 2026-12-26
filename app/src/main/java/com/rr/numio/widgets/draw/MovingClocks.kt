package com.rr.numio.widgets.draw

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import java.util.Calendar
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.PI

/**
 * Digital clocks in which something happens while the time goes by:
 *  - Fill up: the digits fill like a glass, from one hour to the next
 *  - Sundial: the shadow of the digits turns with the sun, and with the moon at night
 *  - Overprint: hours and minutes printed over each other, like an old poster
 *  - One line: drawn without lifting the pen
 *  - Windows: the lit windows of a building
 *  - Echo: the minutes that just passed fade away above
 *  - Stairs: one more step every five minutes
 */
internal object MovingClocks {

    private fun light(color: Int) = ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(color, 255)) > 0.4

    private val ClockRenderer.Face.main get() = if (card) seenOn(color, back) else color

    /** The chosen colour, for shapes and very big digits: those can be seen even when it is close to the card's. */
    private val ClockRenderer.Face.bold get() =
        if (!card || ColorUtils.calculateContrast(ColorUtils.setAlphaComponent(color, 255), ColorUtils.setAlphaComponent(back, 255)) >= 1.25) color else inkOn(back)

    /** The colour of the time itself, where that can be chosen too. Cream is only the start, so it gives way on a light card. */
    private val ClockRenderer.Face.own get() = when {
        !card -> look.second
        look.second == Look.CREAM && ColorUtils.calculateContrast(Look.CREAM, ColorUtils.setAlphaComponent(back, 255)) < 3.0 -> ink
        else -> seenOn(look.second, back)
    }

    /** Digits as one outline: a line of them, or hours above minutes, in the middle of [box]. */
    private class Digits(val path: Path, val bounds: RectF, val height: Float)

    private fun ClockRenderer.Face.digits(box: RectF, stacked: Boolean, leading: Float = 1.14f): Digits {
        val lines = if (stacked) listOf(hh, mm) else listOf("$hh:$mm")
        val p = text(context, R.font.anton, 300f, ink, Paint.Align.LEFT)
        fitWidth(p, if (stacked) "88" else "88:88", box.width())
        while (digitHeight(p) * (1 + leading * (lines.size - 1)) > box.height()) p.textSize *= 0.98f
        val tall = digitHeight(p); val step = tall * leading
        val top = box.centerY() - (tall + step * (lines.size - 1)) / 2f
        val path = Path()
        lines.forEachIndexed { i, s -> path.addPath(outline(p, s, box.centerX() - p.measureText(s) / 2f, middle(p, top + tall / 2f + step * i))) }
        return Digits(path, RectF().also { path.computeBounds(it, true) }, tall)
    }

    private fun outline(p: Paint, s: String, x: Float, y: Float) = Path().also { p.getTextPath(s, 0, s.length, x, y, it) }

    // ── Fill up ─────────────────────────────────────────────────────────────
    fun fill(f: ClockRenderer.Face) = with(f) {
        val d = digits(RectF(32f, 30f, w - 32f, h - 30f), stacked = !board.wide)
        if (shadow && !card) {
            // Only around the digits: under the empty part it would look dirty
            c.drawPath(d.path, fill(Color.BLACK, shadow = true))
            c.drawPath(d.path, fill(Color.BLACK).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
        }
        c.drawPath(d.path, fill(faint(ink, if (card) 0x52 else 0x80)))
        val level = d.bounds.bottom - d.bounds.height() * minute / 60f
        if (minute == 0) return@with
        val water = Path().apply {
            moveTo(0f, h); var x = 0f
            while (x <= w + 4f) { lineTo(x, level + 5f * sin(x / 26f + minute)); x += 4f }
            lineTo(w + 4f, h); close()
            op(d.path, Path.Op.INTERSECT)
        }
        c.drawPath(water, fill(main))
    }

    // ── Sundial ─────────────────────────────────────────────────────────────
    fun sun(f: ClockRenderer.Face) = with(f) {
        val stacked = small && !board.wide
        val d = digits(RectF(30f, h * 0.38f, w - 30f, h * 0.88f), stacked)
        // Six to six: the sun by day and the moon by night, from the left to the right
        val time = now.get(Calendar.HOUR_OF_DAY) + minute / 60f
        val day = time >= 6f && time < 18f
        val part = ((time + 18f) % 12f) / 12f
        val r = 17f
        val sx = w * 0.17f + w * 0.66f * part
        val sy = minOf(d.bounds.top - r - 12f, 90f + (h - 300f) * 0.2f).coerceAtLeast(40f) - 34f * sin(part * PI.toFloat())
        val dx = d.bounds.centerX() - sx; val dy = d.bounds.centerY() - sy
        val long = hypot(dx, dy)
        // Without a card there is no edge to run to
        val far = if (card) w + h else 60f
        val shade = when {
            !card || look.seeThrough -> faint(Color.BLACK, 0x66)
            light(back) -> faint(INK, 0x2B)
            ColorUtils.calculateLuminance(back) < 0.03 -> faint(ink, 0x24)
            else -> faint(INK, 0x70)
        }
        val layer = c.saveLayerAlpha(0f, 0f, w, h, Color.alpha(shade))
        val solid = fill(ColorUtils.setAlphaComponent(shade, 255))
        c.save()
        var gone = 0f; val step = 2f
        while (gone < far) { c.drawPath(d.path, solid); c.translate(dx / long * step, dy / long * step); gone += step }
        c.restore()
        // Nothing outside the card
        if (card) c.drawPath(board.cardPath().apply { fillType = Path.FillType.INVERSE_WINDING }, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
        c.restoreToCount(layer)
        c.drawPath(d.path, fill(own, shadow))
        val disc = Path().apply { addCircle(sx, sy, r, Path.Direction.CW) }
        if (!day) disc.op(Path().apply { addCircle(sx + 8f, sy - 5f, r * 0.88f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        c.drawPath(disc, fill(bold, shadow))
    }

    // ── Overprint ───────────────────────────────────────────────────────────
    fun over(f: ClockRenderer.Face) = with(f) {
        val p = text(context, R.font.anton, 400f, ink, Paint.Align.LEFT)
        fitWidth(p, "88", if (board.wide) w * 0.5f else 184f)
        while (digitHeight(p) * (if (board.wide) 1.18f else 1.4f) > h - 52f) p.textSize *= 0.98f
        val tall = digitHeight(p); val wide = p.measureText("88")
        val over = if (board.wide) 0.8f else 0.42f
        val down = if (board.wide) 0.18f else 0.4f
        val x = (w - wide * (1 + over)) / 2f; val y = (h - tall * (1 + down)) / 2f
        val hours = outline(p, hh, x + (wide - p.measureText(hh)) / 2f, middle(p, y + tall / 2f))
        val minutes = outline(p, mm, x + wide * over + (wide - p.measureText(mm)) / 2f, middle(p, y + tall * (0.5f + down)))
        val second = if (card) seenOn(look.second, back) else look.second
        // Two inks on light paper get darker where they meet, and lights on a dark card get lighter
        fun mix(a: Int, b: Int, get: (Int) -> Int) = if (!card || light(back)) get(a) * get(b) / 255 else 255 - (255 - get(a)) * (255 - get(b)) / 255
        val both = Color.rgb(mix(bold, second, Color::red), mix(bold, second, Color::green), mix(bold, second, Color::blue))
        // One shadow for both, or the minutes would leave a dark edge on the hours
        if (shadow) c.drawPath(Path().apply { op(hours, minutes, Path.Op.UNION) }, fill(bold, shadow = true))
        c.drawPath(hours, fill(bold))
        c.drawPath(minutes, fill(second))
        c.drawPath(Path().apply { op(hours, minutes, Path.Op.INTERSECT) }, fill(both))
    }

    // ── One line ────────────────────────────────────────────────────────────
    fun line(f: ClockRenderer.Face) = with(f) {
        val hours = if (h24) hh else "$hour"
        val rows = if (!board.wide && (small || h > 380f)) listOf(hours, mm) else listOf("$hours $mm")
        val space = 32f
        fun length(s: String) = s.sumOf { if (it == ' ') space.toDouble() else 62.0 }.toFloat()
        val scale = min((w - 70f) / (if (rows.size == 2) 140f else 286f), (h - 80f) / (100f * rows.size + 44f * (rows.size - 1)))
        val pen = fill(own, shadow).apply {
            style = Paint.Style.STROKE; strokeWidth = (if (small) 11f else 8f); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val step = 144f * scale
        val foot = h / 2f + (100f * scale - step * (rows.size - 1)) / 2f
        val edge = if (card) 2f + pen.strokeWidth / 2f else 14f
        rows.forEachIndexed { i, row ->
            val y = foot + i * step
            val start = (w - length(row) * scale) / 2f
            val path = Path()
            var x = start
            for (ch in row) {
                if (ch == ' ') { x += space * scale; continue }
                path.addPath(stroke(ch - '0').apply { transform(android.graphics.Matrix().apply { setScale(scale, scale); postTranslate(x, y - 100f * scale) }) })
                x += 62f * scale
            }
            // It comes in from the left, and goes on over the edge to the next row
            val end = if (i < rows.size - 1) w - edge else x + 4f
            path.moveTo(edge, y); path.lineTo(end, y)
            c.drawPath(path, pen)
            if (i == rows.size - 1) c.drawCircle(end, y, pen.strokeWidth * 1.4f, fill(main))
        }
    }

    /** A digit in a box of 60 by 100, always touching the line it stands on. */
    private fun stroke(digit: Int) = Path().apply {
        when (digit) {
            0 -> { moveTo(30f, 100f); cubicTo(-6f, 100f, -6f, 0f, 30f, 0f); cubicTo(66f, 0f, 66f, 100f, 30f, 100f) }
            1 -> { moveTo(32f, 100f); lineTo(32f, 0f); lineTo(14f, 18f) }
            2 -> { moveTo(8f, 28f); cubicTo(10f, -10f, 62f, -8f, 54f, 32f); cubicTo(50f, 54f, 24f, 72f, 6f, 100f) }
            3 -> { moveTo(8f, 16f); cubicTo(18f, -8f, 56f, -4f, 52f, 26f); cubicTo(50f, 42f, 38f, 47f, 26f, 47f); cubicTo(68f, 47f, 66f, 100f, 28f, 100f); cubicTo(16f, 100f, 8f, 94f, 4f, 84f) }
            4 -> { moveTo(44f, 100f); lineTo(44f, 0f); lineTo(4f, 68f); lineTo(58f, 68f) }
            5 -> { moveTo(52f, 0f); lineTo(14f, 0f); lineTo(9f, 46f); cubicTo(24f, 32f, 57f, 36f, 57f, 67f); cubicTo(57f, 96f, 40f, 100f, 28f, 100f); cubicTo(16f, 100f, 8f, 94f, 4f, 85f) }
            6 -> { moveTo(46f, 0f); cubicTo(18f, 14f, 3f, 42f, 3f, 72f); addCircle(30f, 73f, 27f, Path.Direction.CW) }
            7 -> { moveTo(5f, 0f); lineTo(56f, 0f); cubicTo(40f, 30f, 28f, 64f, 24f, 100f) }
            8 -> { moveTo(30f, 47f); cubicTo(-2f, 47f, 0f, 0f, 30f, 0f); cubicTo(60f, 0f, 62f, 47f, 30f, 47f); cubicTo(-8f, 47f, -8f, 100f, 30f, 100f); cubicTo(68f, 100f, 68f, 47f, 30f, 47f) }
            else -> { addCircle(30f, 27f, 27f, Path.Direction.CW); moveTo(57f, 27f); cubicTo(57f, 58f, 44f, 86f, 22f, 100f) }
        }
    }

    // ── Windows ─────────────────────────────────────────────────────────────
    /** Five rows of three windows for each digit, as bits */
    private val LIT = listOf(
        listOf(7, 5, 5, 5, 7), listOf(2, 6, 2, 2, 7), listOf(7, 1, 7, 4, 7), listOf(7, 1, 7, 1, 7), listOf(5, 5, 7, 1, 1),
        listOf(7, 4, 7, 1, 7), listOf(7, 4, 7, 5, 7), listOf(7, 1, 1, 1, 1), listOf(7, 5, 7, 5, 7), listOf(7, 5, 7, 1, 7)
    )

    fun windows(f: ClockRenderer.Face) = with(f) {
        val row = board.wide
        val columns = if (row) 18 else 9
        val needed = if (row) 5 else 11
        val roof = if (card) 26f else 6f
        val cw = (w - 56f) / columns
        val ch = min(cw * 0.86f, (h - roof - 34f) / (needed + 0.6f))
        val floors = ((h - roof - 34f) / ch).toInt().coerceAtLeast(needed)
        val left = (w - cw * columns) / 2f
        // Without a card there is no building, and the windows go in the middle
        val top = if (card) roof + 6f else (h - floors * ch) / 2f + ch * 0.16f
        if (card) c.drawPath(Path().apply {
            addRoundRect(RectF(left - 10f, roof - 10f, w - left + 10f, h + 20f), 8f, 8f, Path.Direction.CW)
            op(board.cardPath(), Path.Op.INTERSECT)
        }, fill(faint(inkOn(back), 0x12)))
        val first = (floors - needed) / 2
        val lit = HashSet<Pair<Int, Int>>()
        fun put(digit: Char, x: Int, y: Int) = LIT[digit - '0'].forEachIndexed { r, bits -> for (i in 0 until 3) if (((bits shr (2 - i)) and 1) == 1) lit += (x + i) to (y + r) }
        if (row) { put(hh[0], 1, first); put(hh[1], 5, first); put(mm[0], 10, first); put(mm[1], 14, first) }
        else { put(hh[0], 1, first); put(hh[1], 5, first); put(mm[0], 1, first + 6); put(mm[1], 5, first + 6) }
        val dark = fill(faint(ink, if (card) 0x20 else 0x3A)); val on = fill(main, shadow)
        for (y in 0 until floors) for (x in 0 until columns) {
            val a = left + x * cw + cw * 0.14f; val b = top + y * ch
            c.drawRoundRect(a, b, a + cw * 0.72f, b + ch * 0.68f, 2.5f, 2.5f, if ((x to y) in lit) on else dark)
        }
    }

    // ── Echo ────────────────────────────────────────────────────────────────
    fun echo(f: ClockRenderer.Face) = with(f) {
        val p = text(context, R.font.anton, 300f, own, Paint.Align.CENTER)
        fitWidth(p, "88:88", w - 52f)
        while (digitHeight(p) > h * 0.44f) p.textSize *= 0.98f
        val tall = digitHeight(p); val step = tall * 0.46f
        val count = ((h - 56f - tall) / step).toInt().coerceIn(0, 3)
        val y = h / 2f + step * count / 2f
        // Fainter on a card than straight on a wallpaper, where the oldest would be lost
        val past = if (card && !look.seeThrough) listOf(0xCC, 0x73, 0x36) else listOf(0xE0, 0xA0, 0x68)
        // In a layer of its own, where each time cuts its outline out of the ones behind it, whatever the background is
        val layer = c.saveLayer(0f, 0f, w, h, null)
        for (i in count downTo 0) {
            val then = (now.clone() as Calendar).apply { add(Calendar.MINUTE, -i) }
            val hour = then.get(Calendar.HOUR_OF_DAY).let { if (h24) it else (it + 11) % 12 + 1 }
            val s = "%02d:%02d".format(java.util.Locale.ENGLISH, hour, then.get(Calendar.MINUTE))
            val base = middle(p, y - step * i)
            if (i < count) c.drawText(s, w / 2f, base, Paint(p).apply {
                style = Paint.Style.FILL_AND_STROKE; strokeWidth = tall * 0.09f; strokeJoin = Paint.Join.ROUND
                color = Color.BLACK; xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            })
            c.drawText(s, w / 2f, base, Paint(p).apply {
                color = if (i == 0) own else faint(main, past[i - 1])
                if (shadow && i == 0) setShadowLayer(4f, 1f, 2f, SHADOW)
            })
        }
        c.restoreToCount(layer)
    }

    // ── Stairs ──────────────────────────────────────────────────────────────
    fun stairs(f: ClockRenderer.Face) = with(f) {
        val sw = w / 12f
        fun steps(which: IntRange) = Path().apply {
            // A little over each other, so that no line shows between them
            for (i in which) addRect(i * sw, h - top(i, h), (i + 1) * sw + if (i < which.last) 1f else 0f, h, Path.Direction.CW)
            // Straight corners when there is no card to follow
            val edge = board.cardPath()
            op(if (card) edge else Path().apply { addRect(RectF().also { edge.computeBounds(it, true) }, Path.Direction.CW) }, Path.Op.INTERSECT)
        }
        val built = minute / 5
        if (built < 11) c.drawPath(steps(built + 1..11), fill(faint(ink, if (card) 0x1C else 0x40)))
        c.drawPath(steps(0..built), fill(bold))
        val box = if (board.wide) RectF(w * 0.06f, h * 0.1f, w * 0.56f, h * 0.52f) else RectF(30f, h * 0.09f, w * 0.5f, h * 0.54f)
        c.drawPath(digits(box, stacked = !board.wide, leading = 1.12f).path, fill(own, shadow))
    }

    private fun top(step: Int, h: Float) = h * (0.1f + 0.6f * step / 11f)
}
