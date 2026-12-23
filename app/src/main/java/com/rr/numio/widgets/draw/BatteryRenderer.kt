package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Battery
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import kotlin.math.min

/**
 * Battery widget designs, drawn on a 300 × 300 board and scaled to the widget:
 *  - Tank: the whole tile fills up like a tank
 *  - Hundred dots: one dot for each percent
 *  - Petals: a flower with ten petals, one for each 10%
 */
object BatteryRenderer {

    private const val INK = 0xFF191815.toInt()
    private const val LOW = 0xFFFF6B57.toInt()
    private const val SHADOW = 0x99000000.toInt()

    fun render(context: Context, width: Int, height: Int, look: Look, battery: Battery): Bitmap {
        val w = width.coerceAtLeast(60); val h = height.coerceAtLeast(60)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = min(w / 300f, h / 300f)
        c.translate((w - 300f * s) / 2f, (h - 300f * s) / 2f)
        c.scale(s, s)

        val color = if (battery.low) LOW else look.first
        val card = look.card || !look.canHideCard
        if (card) c.drawRoundRect(BOARD, CORNER, CORNER, fill(look.back))
        // On the wallpaper: light ink with a soft shadow, so it reads anywhere
        val ink = if (card) inkOn(look.back) else Look.CREAM
        when (look.style) {
            "dots" -> dots(context, c, battery, color, ink, shadow = !card)
            "petals" -> petals(context, c, battery, color, ink, shadow = !card)
            else -> tank(context, c, battery, color, ink)
        }
        return bmp
    }

    // ── helpers ─────────────────────────────────────────────────────────────
    private val BOARD = RectF(2f, 2f, 298f, 298f)
    private const val CORNER = 34f

    private fun fill(color: Int, shadow: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        if (shadow) setShadowLayer(4f, 1f, 2f, SHADOW)
    }

    private fun faint(color: Int, alpha: Int) = ColorUtils.setAlphaComponent(color, alpha)

    /** Dark or cream, whichever reads better on [color]. */
    private fun inkOn(color: Int): Int {
        val solid = ColorUtils.setAlphaComponent(color, 255)
        return if (ColorUtils.calculateContrast(INK, solid) >= ColorUtils.calculateContrast(Look.CREAM, solid)) INK else Look.CREAM
    }

    private fun text(context: Context, font: Int, size: Float, color: Int, align: Paint.Align, shadow: Boolean = false) =
        fill(color, shadow).apply {
            typeface = ResourcesCompat.getFont(context, font) ?: Typeface.DEFAULT_BOLD
            textSize = size; textAlign = align
        }

    /** A small charging bolt centred on (x, y), [h] tall. */
    private fun bolt(c: Canvas, x: Float, y: Float, h: Float, paint: Paint) {
        val u = h / 20f
        c.drawPath(Path().apply {
            moveTo(x + 2f * u, y - 10f * u); lineTo(x - 6f * u, y + 2f * u); lineTo(x - 0.5f * u, y + 2f * u)
            lineTo(x - 2f * u, y + 10f * u); lineTo(x + 6f * u, y - 2.5f * u); lineTo(x + 0.5f * u, y - 2.5f * u)
            close()
        }, paint)
    }

    private fun number(b: Battery) = b.percent?.toString() ?: "--"

    // ── Tank ────────────────────────────────────────────────────────────────
    private fun tank(context: Context, c: Canvas, b: Battery, color: Int, ink: Int) {
        val percent = b.percent ?: 0
        val y = 298f - 296f * percent / 100f
        val wave = if (percent in 1..99) 7f else 0f
        val liquid = Path().apply {
            moveTo(0f, y)
            quadTo(37.5f, y - wave * 2, 75f, y); quadTo(112.5f, y + wave * 2, 150f, y)
            quadTo(187.5f, y - wave * 2, 225f, y); quadTo(262.5f, y + wave * 2, 300f, y)
            lineTo(300f, 300f); lineTo(0f, 300f); close()
        }
        val tile = Path().apply { addRoundRect(BOARD, CORNER, CORNER, Path.Direction.CW) }

        // Text is drawn twice: once for the empty part, once (in a readable ink) inside the liquid
        fun label(textColor: Int) {
            val num = text(context, R.font.anton, 128f, textColor, Paint.Align.LEFT)
            c.drawText(number(b), 26f, 158f, num)
            if (b.percent != null) {
                val x = 26f + num.measureText(number(b)) + 8f
                c.drawText("%", x, 158f, text(context, R.font.anton, 52f, textColor, Paint.Align.LEFT))
            }
            if (b.charging) bolt(c, 254f, 254f, 44f, fill(textColor))
        }
        label(ink)
        if (percent > 0) {
            val level = Path(liquid).apply { op(tile, Path.Op.INTERSECT) }
            c.drawPath(level, fill(color))
            c.save()
            c.clipPath(level)
            label(inkOn(color))
            c.restore()
        }
    }

    // ── Hundred dots ────────────────────────────────────────────────────────
    private fun dots(context: Context, c: Canvas, b: Battery, color: Int, ink: Int, shadow: Boolean) {
        val lit = fill(color, shadow)
        val off = fill(faint(ink, 46))
        val percent = b.percent ?: 0
        for (i in 0 until 100) {
            val x = 37f + (i % 10) * 25.1f
            val y = 214f - (i / 10) * 20.4f      // fills from the bottom row up
            c.drawCircle(x, y, 7f, if (i < percent) lit else off)
        }
        val p = text(context, R.font.anton, 44f, ink, Paint.Align.LEFT, shadow)
        c.drawText(number(b) + if (b.percent != null) "%" else "", 30f, 274f, p)
        if (b.charging) bolt(c, 254f, 257f, 34f, lit)
    }

    // ── Petals ──────────────────────────────────────────────────────────────
    private fun petals(context: Context, c: Canvas, b: Battery, color: Int, ink: Int, shadow: Boolean) {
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
        c.drawCircle(150f, 150f, 52f, fill(ink, shadow))
        val on = inkOn(ink)
        val size = if (percent == 100) 46f else 54f
        val p = text(context, R.font.baloo2_extrabold, size, on, Paint.Align.CENTER)
        val r = android.graphics.Rect().also { p.getTextBounds("88", 0, 2, it) }
        val cy = if (b.charging) 142f else 150f
        c.drawText(number(b), 150f, cy - r.exactCenterY(), p)
        if (b.charging) bolt(c, 150f, 181f, 22f, fill(on))
    }
}
