package com.rr.numio.widgets.draw

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * Digits drawn as one bent line, so they can be made as tall as you like and never look stretched.
 * A digit is 1 wide between the middles of its lines; [Style.thick] is added around that.
 */
internal object TubeDigits {

    /** [bend]: how round the corners are. [cut]: a thinner line taken out of the middle. */
    enum class Style(val thick: Float, val bend: Float, val round: Boolean, val cut: Float) {
        TUBE(0.62f, 0.5f, true, 0f),
        SLIM(0.2f, 0.5f, true, 0f),
        FRAME(0.44f, 0.14f, false, 0f),
        INLINE(0.62f, 0.5f, true, 0.12f),
        HOLLOW(0.6f, 0.5f, true, 0.4f)
    }

    fun style(font: String): Style? = Style.entries.firstOrNull { it.name.lowercase() == font }

    /** Width of a character, lines included. */
    fun wide(ch: Char, s: Style) = s.thick + when (ch) { '1' -> 0.52f; ':' -> 0f; else -> 1f }

    /** The space between two characters */
    fun gap(s: Style) = 0.16f + if (s == Style.SLIM) 0.16f else 0f

    /** The outline of [ch] with its top left corner at 0, 0. [h] is its whole height, [w] the width of one unit. */
    fun outline(ch: Char, w: Float, h: Float, s: Style): Path {
        val line = Path()
        val tall = h - s.thick * w                 // between the middles of the top and bottom lines
        draw(line, ch, w, tall, s.bend * w)
        line.offset(s.thick * w / 2f, s.thick * w / 2f)
        fun stroked(thick: Float) = Path().also {
            Paint().apply {
                style = Paint.Style.STROKE; strokeWidth = thick
                strokeCap = if (s.round) Paint.Cap.ROUND else Paint.Cap.SQUARE
                strokeJoin = if (s.round) Paint.Join.ROUND else Paint.Join.MITER
            }.getFillPath(line, it)
        }
        val out = stroked(s.thick * w)
        if (!s.round) out.op(ends(ch, w, tall, s.bend * w, s.thick * w / 2f), Path.Op.UNION)
        // One clean shape, also where the line crosses itself
        out.op(out, Path.Op.UNION)
        if (s.cut > 0f) out.op(stroked(s.cut * w), Path.Op.DIFFERENCE)
        return out
    }

    /**
     * A line that stops right after a corner tighter than it is thick loses a bit of its end, so square ends are
     * filled in again. [t] is half the line.
     */
    private fun ends(ch: Char, w: Float, h: Float, bend: Float, t: Float) = Path().apply {
        fun end(x: Float, from: Float, to: Float) = addRect(x - t, min(from, to), x + t, maxOf(from, to), Path.Direction.CW)
        when (ch) {
            '2' -> min(bend, h * 0.47f / 2f).let { end(0f, it, it + t) }
            '3' -> { val a = min(bend, h * 0.47f / 2f); val b = min(bend, h * 0.53f / 2f); end(0f, a, a + t); end(0f, h - b, h - b - t) }
            '5' -> min(bend, h * 0.6f / 2f).let { end(0f, h - it, h - it - t) }
            '6' -> min(bend, h / 2f).let { end(w, it, it + t) }
            '9' -> min(bend, h / 2f).let { end(0f, h - it, h - it - t) }
        }
        offset(t, t)
    }

    private fun draw(p: Path, ch: Char, w: Float, h: Float, bend: Float) {
        /** A corner from the current direction to the next, inside the box. */
        fun arc(l: Float, t: Float, r: Float, b: Float, from: Float, sweep: Float) = p.arcTo(RectF(l, t, r, b), from, sweep, false)
        val mid = h * 0.47f
        /** Corner radius up and down, when only [room] is left */
        fun ry(room: Float) = min(bend, room / 2f)
        when (ch) {
            '0' -> p.addRoundRect(RectF(0f, 0f, w, h), bend, ry(h), Path.Direction.CW)
            '1' -> { p.moveTo(0f, min(0.42f * w, h * 0.3f)); p.lineTo(0.52f * w, 0f); p.lineTo(0.52f * w, h) }
            '2' -> {
                val y = ry(mid)
                p.moveTo(0f, y); arc(0f, 0f, 2 * bend, 2 * y, 180f, 90f); p.lineTo(w - bend, 0f); arc(w - 2 * bend, 0f, w, 2 * y, 270f, 90f)
                p.lineTo(w, h * 0.3f); p.cubicTo(w, h * 0.52f, 0f, h * 0.5f, 0f, h * 0.76f); p.lineTo(0f, h); p.lineTo(w, h)
            }
            '3' -> {
                val a = ry(mid); val b = ry(h - mid)
                p.moveTo(0f, a); arc(0f, 0f, 2 * bend, 2 * a, 180f, 90f); p.lineTo(w - bend, 0f); arc(w - 2 * bend, 0f, w, 2 * a, 270f, 90f)
                p.lineTo(w, mid - a); arc(w - 2 * bend, mid - 2 * a, w, mid, 0f, 90f); p.lineTo(0.42f * w, mid)
                p.moveTo(0.42f * w, mid); p.lineTo(w - bend, mid); arc(w - 2 * bend, mid, w, mid + 2 * b, 270f, 90f)
                p.lineTo(w, h - b); arc(w - 2 * bend, h - 2 * b, w, h, 0f, 90f); p.lineTo(bend, h); arc(0f, h - 2 * b, 2 * bend, h, 90f, 90f)
            }
            '4' -> { val y = h * 0.62f; p.moveTo(0f, 0f); p.lineTo(0f, y); p.lineTo(w, y); p.moveTo(w, 0f); p.lineTo(w, h) }
            '5' -> {
                val y = h * 0.4f; val b = ry(h - y)
                p.moveTo(w, 0f); p.lineTo(0f, 0f); p.lineTo(0f, y); p.lineTo(w - bend, y); arc(w - 2 * bend, y, w, y + 2 * b, 270f, 90f)
                p.lineTo(w, h - b); arc(w - 2 * bend, h - 2 * b, w, h, 0f, 90f); p.lineTo(bend, h); arc(0f, h - 2 * b, 2 * bend, h, 90f, 90f)
            }
            '6', '9' -> {
                val y = h * 0.43f; val b = ry(h - y); val a = ry(h)
                p.moveTo(w, a); arc(w - 2 * bend, 0f, w, 2 * a, 0f, -90f); p.lineTo(bend, 0f); arc(0f, 0f, 2 * bend, 2 * a, 270f, -90f)
                p.lineTo(0f, h - b); arc(0f, h - 2 * b, 2 * bend, h, 180f, -90f); p.lineTo(w - bend, h); arc(w - 2 * bend, h - 2 * b, w, h, 90f, -90f)
                p.lineTo(w, y + b); arc(w - 2 * bend, y, w, y + 2 * b, 0f, -90f); p.lineTo(bend, y); arc(0f, y, 2 * bend, y + 2 * b, 270f, -90f)
                if (ch == '9') p.transform(android.graphics.Matrix().apply { setRotate(180f, w / 2f, h / 2f) })
            }
            '7' -> { p.moveTo(0f, 0f); p.lineTo(w, 0f); p.cubicTo(w, h * 0.34f, w * 0.34f, h * 0.5f, w * 0.34f, h) }
            '8' -> {
                p.addRoundRect(RectF(0f, 0f, w, mid), bend, ry(mid), Path.Direction.CW)
                p.addRoundRect(RectF(0f, mid, w, h), bend, ry(h - mid), Path.Direction.CW)
            }
            ':' -> { p.moveTo(0f, h * 0.24f); p.lineTo(0f, h * 0.24f + 0.01f); p.moveTo(0f, h * 0.74f); p.lineTo(0f, h * 0.74f + 0.01f) }
        }
    }
}
