package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.rr.numio.widgets.Apps
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R
import kotlin.math.min

/**
 * The Ask bar: a pen, "Ask or write", and up to four apps at the end.
 *  - Pill: a rounded bar with round icons
 *  - Leaf: a leaf-shaped bar in the main colour, with leaf-shaped icons
 *
 * Widths are parts of 1000 so they match the tap areas in layout/widget_ask.xml.
 */
object AskRenderer {
    const val CELL = 0.125f
    const val END = 0.02f

    fun render(context: Context, width: Int, height: Int, look: Look): Bitmap {
        val w = width.coerceAtLeast(120).toFloat(); val h = height.coerceAtLeast(30).toFloat()
        val bmp = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val leaf = look.style == "leaf"
        val tall = min(h - 4f, w * 0.175f)
        val bar = RectF(2f, (h - tall) / 2f, w - 2f, (h + tall) / 2f)

        // Pill: dark bar, coloured icons. Leaf: coloured bar, dark icons.
        val barColor = if (leaf) look.first else look.back
        if (look.card) c.drawPath(shape(bar, leaf), fill(if (look.seeThrough) faint(barColor, if (leaf) 0xB8 else 0x80) else barColor))
        val ink = if (look.card) inkOn(barColor) else Look.CREAM
        // A dark shadow under dark letters only blurs them
        val shadow = look.needsShadow && ink == Look.CREAM
        // A colour that can't be told apart from the bar gives way to the ink
        val main = if (look.card && !leaf) seenOn(look.first, look.back) else look.first
        val iconBack = if (leaf && look.card) seenOn(look.back, look.first) else main

        val apps = Apps.installed(context, look.apps)
        val cell = w * CELL
        val size = min(cell * 0.88f, tall * 0.76f)
        val firstX = w * (1f - END) - apps.size * cell
        apps.forEachIndexed { i, id ->
            val cx = firstX + (i + 0.5f) * cell
            icon(context, c, id, RectF(cx - size / 2, bar.centerY() - size / 2, cx + size / 2, bar.centerY() + size / 2),
                iconBack, leaf, look.oneColour)
        }

        // The pen and the words, as many as fit before the icons
        val pen = tall * 0.36f
        val x = bar.left + tall * 0.36f
        pen(c, x, bar.centerY() - pen / 2, pen, if (leaf && look.card) ink else main, shadow)
        val p = text(context, R.font.baloo2_extrabold, tall * 0.31f, ink, Paint.Align.LEFT, shadow)
        val start = x + pen + tall * 0.16f
        val room = firstX - start - tall * 0.08f
        listOf("Ask or write", "Ask").firstOrNull { p.measureText(it) <= room }?.let {
            c.drawText(it, start, bar.centerY() - (p.ascent() + p.descent()) / 2f, p)
        }
        return bmp
    }

    private fun shape(r: RectF, leaf: Boolean) = Path().apply {
        if (leaf) {
            val a = r.height() * 0.12f; val b = r.height() * 0.5f
            addRoundRect(r, floatArrayOf(a, a, b, b, a, a, b, b), Path.Direction.CW)
        } else addRoundRect(r, r.height() / 2, r.height() / 2, Path.Direction.CW)
    }

    /** The app's own icon from this phone: its one-colour version if it has one, otherwise the normal one. */
    private fun icon(context: Context, c: Canvas, id: String, r: RectF, back: Int, leaf: Boolean, oneColour: Boolean) {
        val d = Apps.icon(context, id)
        if (d == null) {
            // No readable icon: the first letter of the app's name
            c.drawPath(shape(r, leaf), fill(back))
            val p = text(context, R.font.baloo2_extrabold, r.height() * 0.55f, inkOn(back), Paint.Align.CENTER)
            c.drawText(Apps.name(context, id).take(1).uppercase(), r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2f, p)
            return
        }
        val mono = if (oneColour && Build.VERSION.SDK_INT >= 33) (d as? AdaptiveIconDrawable)?.monochrome else null
        c.save()
        c.clipPath(shape(r, leaf))
        when {
            mono != null && Build.VERSION.SDK_INT >= 33 -> {
                c.drawColor(back)
                val layer = mono.mutate()
                layer.colorFilter = BlendModeColorFilter(inkOn(back), BlendMode.SRC_IN)
                full(c, layer, r)
            }
            d is AdaptiveIconDrawable -> { d.background?.let { full(c, it, r) }; d.foreground?.let { full(c, it, r) } }
            else -> { d.setBounds(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()); d.draw(c) }
        }
        c.restore()
        // Smooth over the jagged edge that clipping leaves
        if (mono != null) c.drawPath(shape(r, leaf), fill(back).apply { style = Paint.Style.STROKE; strokeWidth = r.width() * 0.03f })
    }

    /** Adaptive icon layers are half as big again as the part that shows. */
    private fun full(c: Canvas, d: Drawable, r: RectF) {
        val extra = r.width() / 4f
        d.setBounds((r.left - extra).toInt(), (r.top - extra).toInt(), (r.right + extra).toInt(), (r.bottom + extra).toInt())
        d.draw(c)
    }

    private fun pen(c: Canvas, x: Float, y: Float, s: Float, color: Int, shadow: Boolean) {
        val u = s / 24f
        val p = fill(color, shadow).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.6f * u; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        c.drawPath(Path().apply {
            moveTo(x + 3f * u, y + 21f * u); lineTo(x + 4.5f * u, y + 15.5f * u); lineTo(x + 16.5f * u, y + 3.5f * u)
            lineTo(x + 20.5f * u, y + 7.5f * u); lineTo(x + 8.5f * u, y + 19.5f * u); close()
        }, p)
        c.drawLine(x + 14f * u, y + 21f * u, x + 22f * u, y + 21f * u, p)
    }
}
