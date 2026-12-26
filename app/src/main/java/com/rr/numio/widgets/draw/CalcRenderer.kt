package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.rr.numio.widgets.Calc
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import kotlin.math.min

/** The calculator. Its parts have the same sizes as the tap areas in widget_calc.xml, in parts of 1000. */
object CalcRenderer {
    const val SIDE = 0.04f
    const val TOP = 0.03f
    const val SHOW = 0.25f
    const val KEY_W = 0.23f
    const val KEY_H = 0.138f

    /** Space right of the numbers, as a part of their height, to end where the keys end */
    private const val EDGE = 0.07f

    /** The card and its keys. [calc] is what stands above them, or null if that comes as a picture of its own. */
    fun render(context: Context, width: Int, height: Int, look: Look, calc: Calc?): Bitmap {
        val w = width.coerceAtLeast(80); val h = height.coerceAtLeast(80)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        if (look.card) {
            val r = min(w, h) * 0.11f
            c.drawRoundRect(1f, 1f, w - 1f, h - 1f, r, r, fill(look.backPaint))
        }
        val ink = ink(look); val main = main(look); val shadow = look.needsShadow && inkOn(ink) == INK
        val cw = w * KEY_W; val ch = h * KEY_H
        val gap = min(cw, ch) * 0.08f
        Calc.KEYS.forEachIndexed { i, key ->
            val x = w * SIDE + i % 4 * cw; val y = h * (TOP + SHOW) + i / 4 * ch
            val box = RectF(x + gap, y + gap, x + cw - gap, y + ch - gap)
            val size = min(box.width(), box.height())
            val isNumber = key[0] in '0'..'9' || key == "."
            val color = if (key == "=") inkOn(main) else if (isNumber || key == "AC" || key == "()" || key == "⌫") ink else main
            if (key == "=") c.drawRoundRect(box, size / 2, size / 2, fill(main))
            else if (!isNumber) c.drawRoundRect(box, size / 2, size / 2, fill(faint(ink, 0x17)))
            symbol(context, c, key, box.centerX(), box.centerY(), size, color, shadow && key != "=")
        }
        if (calc != null) c.apply { save(); translate(0f, h * TOP); show(context, this, w.toFloat(), h * SHOW, look, calc); restore() }
        return bitmap
    }

    /** Only what stands above the keys, for a widget of [width] by [height]. */
    fun display(context: Context, width: Int, height: Int, look: Look, calc: Calc): Bitmap {
        val w = width.coerceAtLeast(80); val h = height.coerceAtLeast(80) * SHOW
        return Bitmap.createBitmap(w, h.toInt(), Bitmap.Config.ARGB_8888).also { show(context, Canvas(it), w.toFloat(), h, look, calc) }
    }

    private fun ink(look: Look) = if (look.card) inkOn(look.back) else look.first
    private fun main(look: Look) = if (look.card) seenOn(look.first, look.back) else look.first

    private fun show(context: Context, c: Canvas, w: Float, h: Float, look: Look, calc: Calc) {
        val ink = ink(look); val shadow = look.needsShadow && inkOn(ink) == INK
        val done = calc.result != null
        // While typing the sum is big, and after = the answer is
        line(context, c, calc.sum().ifEmpty { "0" }, w, h, if (done) h * 0.24f else h * 0.42f, if (done) h * 0.2f else h * 0.38f, if (done) faint(ink, 0xA0) else ink, shadow)
        line(context, c, calc.outcome(), w, h, if (done) h * 0.74f else h * 0.84f, if (done) h * 0.44f else h * 0.2f, if (done) ink else faint(ink, 0xA0), shadow)
    }

    /** Text against the right side: smaller if it is long, and then without its beginning. */
    private fun line(context: Context, c: Canvas, text: String, w: Float, h: Float, y: Float, size: Float, color: Int, shadow: Boolean) {
        if (text.isEmpty()) return
        val p = text(context, R.font.inter_tight, size, color, Paint.Align.RIGHT, shadow)
        val edge = h * EDGE
        val room = w * (1f - 2 * SIDE) - edge * 2
        val least = size * 0.5f
        while (p.measureText(text) > room && p.textSize > least) p.textSize *= 0.95f
        var shown = text
        while (p.measureText(shown) > room && shown.length > 2) shown = "…" + shown.trimStart('…').drop(1)
        c.drawText(shown, w * (1f - SIDE) - edge, middle(p, y), p)
    }

    private fun symbol(context: Context, c: Canvas, key: String, x: Float, y: Float, size: Float, color: Int, shadow: Boolean) {
        val u = size * 0.17f
        val line = fill(color, shadow).apply {
            style = Paint.Style.STROKE; strokeWidth = size * 0.07f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        when (key) {
            "+" -> { c.drawLine(x - u, y, x + u, y, line); c.drawLine(x, y - u, x, y + u, line) }
            "-" -> c.drawLine(x - u, y, x + u, y, line)
            "×" -> { val d = u * 0.8f; c.drawLine(x - d, y - d, x + d, y + d, line); c.drawLine(x + d, y - d, x - d, y + d, line) }
            "÷" -> {
                c.drawLine(x - u, y, x + u, y, line)
                for (s in listOf(-1, 1)) c.drawCircle(x, y + s * u * 0.95f, size * 0.048f, fill(color, shadow))
            }
            "=" -> for (s in listOf(-1, 1)) c.drawLine(x - u, y + s * u * 0.42f, x + u, y + s * u * 0.42f, line)
            "⌫" -> {
                line.strokeWidth = size * 0.055f
                c.drawPath(Path().apply {
                    moveTo(x - u * 1.5f, y); lineTo(x - u * 0.6f, y - u); lineTo(x + u * 1.3f, y - u); lineTo(x + u * 1.3f, y + u); lineTo(x - u * 0.6f, y + u); close()
                }, line)
                val d = u * 0.36f; val m = x + u * 0.36f
                c.drawLine(m - d, y - d, m + d, y + d, line); c.drawLine(m + d, y - d, m - d, y + d, line)
            }
            else -> {
                val p = text(context, R.font.inter_tight, size * if (key.length > 1) 0.36f else 0.58f, color, Paint.Align.CENTER, shadow)
                c.drawText(if (key == "()") "( )" else key, x, middle(p, y), p)
            }
        }
    }
}
