package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.rr.numio.widgets.Dates
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.R
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** The Type clock's fonts and layouts. */
object TypeFonts {
    val layouts = listOf("stacked" to R.string.layout_type_stacked, "side" to R.string.layout_type_side, "badge" to R.string.layout_type_badge, "water" to R.string.layout_type_water)

    /** key, label, font */
    val fonts = listOf(
        Triple("joti", R.string.font_joti, R.font.joti_one),
        Triple("serif", R.string.font_serif, R.font.dmserif_display),
        Triple("moirai", R.string.font_moirai, R.font.moirai_one),
        Triple("pirata", R.string.font_pirata, R.font.pirata_one),
        Triple("tall", R.string.font_tall, R.font.anton),
        Triple("mono", R.string.font_mono, R.font.rubik_mono_one),
        Triple("block", R.string.font_block, R.font.bungee),
        Triple("choko", R.string.font_choko, R.font.chokokutai),
        Triple("pixel", R.string.font_pixel, R.font.press_start)
    )

    fun res(key: String) = fonts.firstOrNull { it.first == key }?.third ?: R.font.joti_one
}

/**
 * Draws the 2×2 type clock: big two-colour digits plus the date,
 * in one of three layouts, or mirrored as if in water. Drawn on a 300 × 300 board in the middle of the card.
 */
object TypeClockRenderer {

    // On the wallpaper (no card) everything gets a soft shadow so it stays readable.
    // Set per render; render is synchronized because Settings draws previews in parallel.
    private var shadow = false
    private fun Paint.shadowed() = apply { if (shadow) setShadowLayer(4f, 1f, 2f, 0x99000000.toInt()) }

    @Synchronized
    fun render(
        context: Context, width: Int, height: Int, look: Look, small: Boolean = false): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val canvas = board.canvas

        shadow = look.needsShadow && !look.isReflection
        val card = look.card && !look.isReflection
        if (card) {
            board.drawCard(Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.backPaint })
        }

        if (card) board.fitInside(round = false)

        val sideways = board.wide && look.layout != "badge"
        // The clock itself keeps its shape, in the middle of the card
        if (!sideways) canvas.translate((board.w - 300f) / 2f, (board.h - 300f) / 2f)

        val a = look.first
        val b = look.second
        val outline = look.outline
        val font = font(context, TypeFonts.res(look.style))
        // Moirai is a hairline font: small text uses Joti so it stays readable
        val label = if (look.style == "moirai") font(context, R.font.joti_one) else font

        val hh = fmt(if (look.is24(context)) "HH" else "hh")
        val mm = fmt("mm")
        when {
            sideways -> drawSideways(canvas, board, font, label, hh, mm, a, b, outline, date = !small)
            small -> drawSmall(canvas, font, hh, mm, a, b, outline)
            look.layout == "side" -> drawSide(canvas, font, label, hh, mm, a, b, outline)
            look.layout == "badge" -> drawBadge(canvas, font, label, hh, mm, a, b, outline)
            else -> drawStacked(canvas, font, label, hh, mm, a, b, outline)
        }
        return if (look.isReflection) mirrored(board.bitmap, fmt("m").toInt()) else board.bitmap
    }

    /**
     * The clock upside down, cut into thin strips that sway and fade with distance, like a
     * reflection on moving water. Put it under a normal clock. The waves move a little every minute.
     */
    internal fun mirrored(clock: Bitmap, minute: Int): Bitmap {
        val w = clock.width; val h = clock.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        // Skip the empty space, so the reflection starts right at the top
        val row = IntArray(w)
        fun empty(y: Int): Boolean { clock.getPixels(row, 0, w, 0, y, w, 1); return row.all { it ushr 24 < 8 } }
        val bottom = (h - 1 downTo 0).firstOrNull { !empty(it) } ?: return out
        val top = (0 until h).first { !empty(it) }
        val tall = (bottom - top + 1).toFloat()

        val unit = min(w, h) / 300f
        val strip = (4f * unit).roundToInt().coerceAtLeast(2)
        val offset = (h - tall) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val rnd = Random(minute)
        var y = 0
        while (y < tall) {
            val t = y / tall                                 // 0 = nearest the shore, 1 = farthest
            val sway = sin(y / unit * 0.16f + minute * 1.7f) + 0.5f * sin(y / unit * 0.41f + minute)
            // Whole steps, so the strips look like water and also suit pixel fonts
            val step = strip * 0.75f
            val dx = (sway * (1.6f + 5.5f * t) * unit / step).roundToInt() * step + (rnd.nextFloat() - 0.5f) * 2f * unit
            val source = Rect(0, bottom + 1 - y - strip, w, bottom + 1 - y)
            // Farther strips get thinner, so more dark water shows between them
            val thick = strip * (1f - 0.42f * t)
            paint.alpha = (225 * (1f - 0.68f * t)).toInt()
            c.save()
            // Each strip is turned over too
            c.translate(dx, offset + y + thick)
            c.scale(1f, -1f)
            if (source.top >= 0) c.drawBitmap(clock, source, RectF(0f, 0f, w.toFloat(), thick), paint)
            c.restore()
            y += strip
        }
        return out
    }

    // ── helpers ─────────────────────────────────────────────────────────────
    private fun font(context: Context, id: Int): Typeface =
        ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT_BOLD

    private fun fmt(p: String) = SimpleDateFormat(p, Locale.ENGLISH).format(Now.date())

    private fun digits(font: Typeface, color: Int, size: Float, outline: Boolean) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font; this.color = color; textSize = size; textAlign = Paint.Align.CENTER
            if (outline) { style = Paint.Style.STROKE; strokeWidth = 3f; strokeJoin = Paint.Join.ROUND }
        }.shadowed()

    private fun label(font: Typeface, color: Int, size: Float, spacing: Float) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font; this.color = color; textSize = size; letterSpacing = spacing
            textAlign = Paint.Align.CENTER
        }.shadowed()

    /** Shrink [p] until [text] fits in [maxW] (and [maxH] for digit height). */
    private fun fit(p: Paint, text: String, maxW: Float, maxH: Float = Float.MAX_VALUE) {
        val r = android.graphics.Rect()
        while (p.textSize > 10f) {
            p.getTextBounds(text, 0, text.length, r)
            if (p.measureText(text) <= maxW && r.height() <= maxH) break
            p.textSize *= 0.95f
        }
    }

    /** Baseline that centres the digits' real ink height on [centreY]. */
    private fun baseline(p: Paint, text: String, centreY: Float): Float {
        val r = android.graphics.Rect()
        p.getTextBounds(text, 0, text.length, r)
        return centreY - r.exactCenterY()
    }

    // ── one cell: only the digits, as big as they fit ──────────────────────
    private fun drawSmall(c: Canvas, f: Typeface, hh: String, mm: String, a: Int, b: Int, outline: Boolean) {
        val top = digits(f, a, 190f, outline); fit(top, "88", 236f, 118f)
        val bottom = digits(f, b, top.textSize, outline)
        c.drawText(hh, 150f, baseline(top, hh, 82f), top)
        c.drawText(mm, 150f, baseline(bottom, mm, 218f), bottom)
    }

    // ── wide and low: the time on one line, the date under it ──────────────
    private fun drawSideways(
        c: Canvas, board: Board, f: Typeface, small: Typeface, hh: String, mm: String,
        a: Int, b: Int, outline: Boolean, date: Boolean
    ) {
        val room = board.w - 70f
        val first = digits(f, a, 200f, outline); fit(first, "88:88", room, if (date) 140f else 190f)
        first.textAlign = Paint.Align.LEFT
        val second = digits(f, b, first.textSize, outline).apply { textAlign = Paint.Align.LEFT }
        val x = (board.w - first.measureText(hh) - second.measureText(":$mm")) / 2f
        val y = if (date) 122f else 150f
        c.drawText(hh, x, baseline(first, hh, y), first)
        c.drawText(":$mm", x + first.measureText(hh), baseline(second, mm, y), second)
        if (date) {
            val text = Dates.capitals("EEE") + " · " + Dates.capitals("d MMM")
            val d = label(small, b, 38f, .1f).writes(text); fit(d, text, room)
            c.drawText(text, board.w / 2f, 254f, d)
        }
    }

    // ── A · stacked, date underneath ────────────────────────────────────────
    private fun drawStacked(c: Canvas, f: Typeface, small: Typeface, hh: String, mm: String, a: Int, b: Int, outline: Boolean) {
        val top = digits(f, a, 110f, outline); fit(top, "88", 220f, 84f)
        val bottom = digits(f, b, top.textSize, outline)
        c.drawText(hh, 150f, baseline(top, hh, 82f), top)
        c.drawText(mm, 150f, baseline(bottom, mm, 182f), bottom)
        c.drawRoundRect(RectF(110f, 236f, 190f, 240f), 2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = a }.shadowed())
        val date = Dates.capitals("EEE") + " · " + Dates.capitals("d MMM")
        val d = label(small, b, 24f, .12f).writes(date); fit(d, date, 240f)
        c.drawText(date, 150f, 274f, d)
    }

    // ── B · stacked on the left, date running down the right edge ─────────
    private fun drawSide(c: Canvas, f: Typeface, small: Typeface, hh: String, mm: String, a: Int, b: Int, outline: Boolean) {
        val top = digits(f, a, 116f, outline); fit(top, "88", 180f, 96f)
        val bottom = digits(f, b, top.textSize, outline)
        c.drawText(hh, 118f, baseline(top, hh, 92f), top)
        c.drawText(mm, 118f, baseline(bottom, mm, 208f), bottom)
        c.drawLine(236f, 40f, 236f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = b; alpha = 90; strokeWidth = 2f
        })
        val date = Dates.capitals("EEEE") + " " + Dates.capitals("d MMM")
        val d = label(small, a, 26f, .15f).writes(date); fit(d, date, 230f)
        c.save()
        c.rotate(90f, 264f, 150f)
        c.drawText(date, 264f, 150f - (d.descent() + d.ascent()) / 2f, d)
        c.restore()
    }

    // ── C · accent date badge on top, time underneath ──────────────────────
    private fun drawBadge(c: Canvas, f: Typeface, small: Typeface, hh: String, mm: String, a: Int, b: Int, outline: Boolean) {
        c.drawRoundRect(RectF(28f, 26f, 272f, 112f), 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = a }.shadowed())
        val ink = inkOn(a)
        val day = label(small, ink, 60f, 0f); fit(day, "88", 100f)
        c.drawText(fmt("dd"), 88f, baseline(day, fmt("dd"), 69f), day)
        val wd = label(small, ink, 26f, .12f); fit(wd, "WED", 120f)
        val weekday = Dates.capitals("EEE"); wd.writes(weekday); fit(wd, weekday, 128f)
        c.drawText(weekday, 200f, 64f, wd)
        val month = Dates.capitals("MMMM")
        val mo = label(small, ink, 22f, .08f).writes(month); fit(mo, month, 128f)
        c.drawText(month, 200f, 96f, mo)

        val time = "$hh:$mm"
        val t = digits(f, b, 96f, outline); fit(t, time, 250f, 110f)
        c.drawText(time, 150f, baseline(t, time, 206f), t)
    }
}
