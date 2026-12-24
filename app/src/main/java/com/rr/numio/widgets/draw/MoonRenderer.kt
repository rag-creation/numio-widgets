package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Moon
import com.rr.numio.widgets.Now
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Tonight's moon:
 *  - Photo: a real full moon, filmed by RR, with the shadow of the day drawn over it
 *  - Drawn: inked craters on paper
 *  - Dots: a disc of dots
 */
object MoonRenderer {

    private const val R = 92f
    private const val DARK_SIDE = 0xFF3A3833.toInt()
    private var photo: Bitmap? = null

    fun render(
        context: Context, width: Int, height: Int, look: Look, small: Boolean = false,
        now: Long = Now.millis()
    ): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        if (look.card) {
            board.drawCard(fill(look.backPaint))
            board.fitInside(round = small || !look.moonName)
        }
        val ink = if (look.card) inkOn(look.back) else Look.CREAM
        val phase = Moon.phase(now)
        val named = !small && look.moonName
        val glow = look.canGlow && look.glow
        val tall = board.h > 380f

        c.save()
        when {
            board.wide && named -> c.translate(148f, 150f)
            named -> c.translate(board.w / 2f, board.h / 2f - if (tall) 36f else 24f)
            else -> c.translate(board.w / 2f, board.h / 2f)
        }
        if (glow) {
            if (named) c.scale(0.9f, 0.9f)       // the light needs room to fade out
            else c.scale(0.86f, 0.86f)
            shine(c, look, phase, reach = 1.9f)
        } else if (!named || board.wide) c.scale(1.28f, 1.28f) else if (tall) c.scale(1.2f, 1.2f)
        c.save()
        if (look.south) c.rotate(180f)
        when (look.style) {
            "drawn" -> drawn(c, phase, look.first)
            "dots" -> dots(c, phase, look.first, ink)
            else -> photo(context, c, phase, look)
        }
        c.restore()
        if (look.style == "drawn") sparkles(c, ink, right = !(board.wide && named))
        c.restore()

        if (named) names(context, board, phase, ink, look.needsShadow)
        return board.bitmap
    }

    private fun names(context: Context, board: Board, phase: Double, ink: Int, shadow: Boolean) {
        val name = Moon.name(phase)
        if (!board.wide) {
            val p = text(context, NAME_FONT, 31f, ink, Paint.Align.CENTER, shadow)
            fitWidth(p, name, board.w - 50f)
            board.canvas.drawText(name, board.w / 2f, board.h / 2f + if (board.h > 380f) 128f else 112f, p)
            return
        }
        val x = 288f
        val p = text(context, NAME_FONT, 62f, ink, Paint.Align.LEFT, shadow)
        val words = name.split(" ")
        words.forEach { fitWidth(p, it, board.w - x - 24f) }
        words.forEachIndexed { i, s -> board.canvas.drawText(s, x, 118f + i * p.textSize, p) }
        val lit = "${Moon.percentLit(phase)}% lit"
        val n = text(context, NAME_FONT, 34f, faint(ink, 200), Paint.Align.LEFT, shadow)
        fitWidth(n, lit, board.w - x - 24f)
        board.canvas.drawText(lit, x, 130f + words.size * p.textSize, n)
    }

    private val NAME_FONT = com.rr.numio.widgets.R.font.dmserif_display

    /** Whether the point (x, y) of a disc with radius 1 is in sunlight. The lit side grows from the right. */
    private fun isLit(x: Float, y: Float, phase: Double): Boolean {
        val edge = cos(2 * PI * phase) * sqrt((1.0 - y * y).coerceAtLeast(0.0))
        return if (phase < 0.5) x > edge else x < -edge
    }

    /** Outline of the lit part ([lit]) or the dark part of the disc. */
    private fun part(phase: Double, r: Float, lit: Boolean): Path {
        val onRight = (phase < 0.5) == lit
        val side = if (onRight) 1f else -1f
        val k = (cos(2 * PI * phase) * if (phase < 0.5) 1 else -1).toFloat()
        return Path().apply {
            for (i in 0..60) {
                val a = PI.toFloat() * (i / 60f - 0.5f)
                val x = side * r * cos(a); val y = r * sin(a)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            for (i in 60 downTo 0) {
                val a = PI.toFloat() * (i / 60f - 0.5f)
                lineTo(k * r * cos(a), r * sin(a))
            }
            close()
        }
    }

    /** Soft light around the moon that is gone before the edge of the widget. */
    private fun shine(c: Canvas, look: Look, phase: Double, reach: Float) {
        val strength = Moon.percentLit(phase) / 100f
        val color = when {
            look.style != "photo" -> look.first
            look.cool -> 0xFFB9D2F2.toInt()
            else -> 0xFFF3E6CC.toInt()
        }
        val stops = FloatArray(48) { it / 47f }
        val colors = IntArray(48) { i ->
            val r = stops[i] * reach                                  // 1 = edge of the moon
            val out = ((r - 0.96f) / (reach - 0.96f)).coerceIn(0f, 1f)
            val light = (0.42f * exp(-5.5f * out) + 0.16f * (1f - out)) * (1f - out) * strength
            // None behind the moon itself, or its dark side would shine too
            faint(color, if (r < 0.95f) 0 else (light * 255).toInt())
        }
        c.drawCircle(0f, 0f, R * reach, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(0f, 0f, R * reach, colors, stops, Shader.TileMode.CLAMP)
        })
    }

    // ── Photo ───────────────────────────────────────────────────────────────
    private fun photo(context: Context, c: Canvas, phase: Double, look: Look) {
        val picture = synchronized(this) {
            photo ?: BitmapFactory.decodeResource(context.resources, com.rr.numio.widgets.R.drawable.moon_photo,
                BitmapFactory.Options().apply { inScaled = false }).also { photo = it }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (look.cool) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(0.90f, 1.02f, 1.13f, 1f) })
        val box = RectF(-R - 1f, -R - 1f, R + 1f, R + 1f)
        c.saveLayer(box, null)
        c.drawBitmap(picture, null, RectF(-R, -R, R, R), paint)
        c.save()
        c.clipPath(Path().apply { addCircle(0f, 0f, R, Path.Direction.CW) })
        // A little of the dark side still shows, like earthshine
        c.drawPath(part(phase, R + 1f, lit = false), fill(0xE00B0B0E.toInt()).apply {
            maskFilter = BlurMaskFilter(2.5f, BlurMaskFilter.Blur.NORMAL)
            // On the wallpaper the dark side is cut away, so the sky shows there as in real life
            if (!look.card) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        })
        c.restore()
        c.restore()
    }

    // ── Drawn ───────────────────────────────────────────────────────────────
    /** x, y, size of each crater */
    private val craters = listOf(
        Triple(-35f, -31f, 18f), Triple(19f, -50f, 11f), Triple(31f, 8f, 21f), Triple(-21f, 36f, 14f),
        Triple(-56f, 13f, 8.5f), Triple(8f, 61f, 9.5f), Triple(59f, -23f, 8.5f), Triple(-4f, -8f, 6.5f)
    )

    private fun shaky(cx: Float, cy: Float, r: Float, n: Int, rnd: Random, by: Float = 1.2f) = Path().apply {
        for (i in 0 until n) {
            val a = 2 * PI.toFloat() * i / n
            val x = cx + r * cos(a) + (rnd.nextFloat() - 0.5f) * 2 * by
            val y = cy + r * sin(a) + (rnd.nextFloat() - 0.5f) * 2 * by
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun drawn(c: Canvas, phase: Double, color: Int) {
        val rnd = Random(4)
        fun pen(width: Float) = fill(INK).apply {
            style = Paint.Style.STROKE; strokeWidth = width; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        }
        val disc = shaky(0f, 0f, R - 2f, 80, rnd)
        c.drawPath(disc, fill(DARK_SIDE))
        c.save()
        c.clipPath(disc)
        val lit = part(phase, R + 2f, lit = true)
        c.clipPath(lit)
        c.drawPath(disc, fill(color))
        val shade = androidx.core.graphics.ColorUtils.blendARGB(color, INK, 0.16f)
        craters.forEach { (x, y, r) ->
            val hole = shaky(x, y, r, 18, rnd, 0.9f)
            c.drawPath(hole, fill(shade)); c.drawPath(hole, pen(2.5f))
        }
        c.restore()
        c.save()
        c.clipPath(disc)
        if (abs(phase - 0.5) < 0.47) c.drawPath(lit, pen(4f))
        c.restore()
        c.drawPath(disc, pen(5f))
    }

    private fun sparkles(c: Canvas, ink: Int, right: Boolean) {
        val p = fill(ink).apply { style = Paint.Style.STROKE; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND }
        for ((x, y) in listOf(-104f to -76f, 106f to -60f, 98f to 78f, -100f to 74f)) {
            if (x > 0 && !right) continue      // the name is written there
            c.drawLine(x - 6f, y, x + 6f, y, p); c.drawLine(x, y - 8f, x, y + 8f, p)
        }
    }

    // ── Dots ────────────────────────────────────────────────────────────────
    private fun dots(c: Canvas, phase: Double, color: Int, ink: Int) {
        val isNew = Moon.name(phase) == "New moon"
        val on = fill(color); val off = fill(faint(ink, 42))
        for (i in -6..6) for (j in -6..6) {
            val x = i / 6.4f; val y = j / 6.4f
            if (x * x + y * y <= 1.02f) c.drawCircle(i * 14.6f, j * 14.6f, 5.9f, if (!isNew && isLit(x, y, phase)) on else off)
        }
    }
}
