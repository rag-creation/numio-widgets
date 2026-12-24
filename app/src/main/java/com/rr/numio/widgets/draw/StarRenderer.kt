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
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The paper star that hangs outside houses in Kerala at Christmas, lit from inside.
 * It sways a little and its light changes a little every minute.
 * [Look.first] is the paper, [Look.second] the light.
 */
object StarRenderer {

    private const val TURN = 2 * PI.toFloat()
    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val FAR = 100f

    fun render(context: Context, width: Int, height: Int, look: Look, small: Boolean = false): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        c.save()
        if (look.card) {
            board.drawCard(fill(look.backPaint))
            c.clipPath(board.cardPath())
            board.fitInside(round = !look.time)
        }
        val minute = Now.calendar().get(Calendar.MINUTE)
        val timed = look.time && !small && !look.isReflection
        val tall = board.h > 380f

        val cx = if (timed && board.wide) 128f else board.w / 2f
        val cy: Float; val size: Float
        when {
            timed && tall -> { cy = board.h * 0.42f; size = 1.1f }
            timed && !board.wide -> { cy = board.h / 2f - 32f; size = 0.82f }
            else -> { cy = board.h / 2f; size = if (tall) 1.15f else 1f }
        }

        c.save()
        c.translate(cx, 0f)
        // Hangs from the top edge. Turned pixels would look broken, so that one stays straight.
        if (look.style != "pixel") c.rotate(3f * sin(minute * 1.9f))
        cord(c, cy - (FAR - 2f) * size)
        c.translate(0f, cy)
        c.scale(size, size)
        val light = 0.86f + 0.14f * sin(minute * 1.3f)
        // The light is gone before the edge of the widget
        val reach = min(min(cx, board.w - cx), min(cy, board.h - cy)) / size
        when (look.style) {
            "pixel" -> pixel(c, look.first, look.second, light, reach)
            "burst" -> {
                glow(c, look.second, reach, light)
                star(c, 12, 96f, 50f, mix(look.first, BLACK, 0.18f), look.second, light, PI.toFloat() / 12f, cuts = false)
                star(c, 6, FAR, 48f, look.first, look.second, light, 0f, cuts = true)
            }
            else -> {
                glow(c, look.second, reach, light)
                for (i in 2..3) tassel(c, point(TURN * i / 5f, 99f), look.first, look.second, -3f * sin(minute * 1.9f))
                star(c, 5, FAR, 44f, look.first, look.second, light, 0f, cuts = true)
            }
        }
        c.restore()

        if (timed) time(context, board, look, tall)
        c.restore()
        return if (look.isReflection) TypeClockRenderer.mirrored(board.bitmap, minute) else board.bitmap
    }

    private fun time(context: Context, board: Board, look: Look, tall: Boolean) {
        val ink = if (look.card) inkOn(look.back) else Look.CREAM
        val now = SimpleDateFormat(if (look.is24(context)) "HH:mm" else "h:mm", Locale.ENGLISH).format(Now.date())
        val dots = look.style == "pixel"
        val p = text(context, if (dots) R.font.press_start else R.font.dmserif_display,
            (if (board.wide) 110f else if (tall) 88f else 64f) * if (dots) 0.72f else 1f, ink, Paint.Align.CENTER, look.needsShadow)
        val x: Float; val y: Float
        if (board.wide) {
            x = (238f + board.w - 24f) / 2f; y = board.h / 2f
            fitWidth(p, now, board.w - 238f - 24f)
        } else {
            x = board.w / 2f; y = board.h - if (tall) 72f else 48f
            fitWidth(p, now, board.w - 60f)
        }
        board.canvas.drawText(now, x, middle(p, y), p)
    }

    private fun mix(a: Int, b: Int, t: Float) = ColorUtils.blendARGB(a, b, t.coerceIn(0f, 1f))

    /** The point at [angle] from straight up, [r] from the middle. */
    private fun point(angle: Float, r: Float) = floatArrayOf(r * sin(angle), -r * cos(angle))

    private fun cord(c: Canvas, end: Float) =
        c.drawLine(0f, -90f, 0f, end, fill(0xD9D9D1BF.toInt()).apply { strokeWidth = 1.8f })

    private fun glow(c: Canvas, color: Int, reach: Float, light: Float) {
        val stops = FloatArray(40) { it / 39f }
        val colors = IntArray(40) { i ->
            val t = stops[i]
            faint(color, (150 * light * (1f - t).pow(1.5f)).toInt().coerceIn(0, 255))
        }
        c.drawCircle(0f, 0f, reach, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(0f, 0f, reach, colors, stops, Shader.TileMode.CLAMP)
        })
    }

    /** A folded star: every point has a bright and a shaded side, with holes that let the light out. */
    private fun star(c: Canvas, n: Int, far: Float, near: Float, paper: Int, light: Int, power: Float, turn: Float, cuts: Boolean) {
        val hole = fill(mix(light, WHITE, 0.45f * power))
        val fold = near * cos(PI.toFloat() / n) / far
        for (i in 0 until n) for (side in listOf(-1, 1)) {
            val a = turn + TURN * i / n
            val tip = point(a, far)
            val inner = point(a + side * PI.toFloat() / n, near)
            val shade = if (side > 0) mix(paper, BLACK, 0.34f) else paper
            val face = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                style = Paint.Style.FILL_AND_STROKE; strokeWidth = 0.6f       // hides hairlines between the sides
                shader = RadialGradient(0f, 0f, far,
                    intArrayOf(mix(shade, light, 0.8f * power), mix(shade, light, 0.42f * power), mix(shade, light, 0.1f * power), mix(shade, BLACK, 0.1f)),
                    floatArrayOf(0f, 0.3f, 0.62f, 1f), Shader.TileMode.CLAMP)
            }
            c.drawPath(Path().apply { moveTo(0f, 0f); lineTo(tip[0], tip[1]); lineTo(inner[0], inner[1]); close() }, face)
            if (!cuts) continue

            // u goes along the fold to the tip, v from the fold towards the inner corner
            fun x(u: Float, v: Float) = tip[0] * u + (inner[0] - tip[0] * fold) * v
            fun y(u: Float, v: Float) = tip[1] * u + (inner[1] - tip[1] * fold) * v
            for ((u, v, r) in HOLES) c.drawCircle(x(u, v), y(u, v), r * far, hole)
            val x0 = x(0.1f, 0.1f); val y0 = y(0.1f, 0.1f); val x1 = x(0.27f, 0.27f); val y1 = y(0.27f, 0.27f)
            val mx = (x0 + x1) / 2f; val my = (y0 + y1) / 2f; val dx = (y1 - y0) * 0.4f; val dy = (x0 - x1) * 0.4f
            c.drawPath(Path().apply {
                moveTo(x0, y0); quadTo(mx + dx, my + dy, x1, y1); quadTo(mx - dx, my - dy, x0, y0); close()
            }, hole)
        }
        val line = fill(faint(mix(paper, light, 0.75f), 190)).apply { strokeWidth = far * 0.012f }
        for (i in 0 until n) point(turn + TURN * i / n, far * 0.985f).let { c.drawLine(0f, 0f, it[0], it[1], line) }
    }

    private val HOLES = listOf(
        Triple(0.36f, 0.36f, 0.048f), Triple(0.5f, 0.27f, 0.037f), Triple(0.62f, 0.2f, 0.028f),
        Triple(0.725f, 0.145f, 0.02f), Triple(0.81f, 0.1f, 0.013f)
    )

    private fun tassel(c: Canvas, at: FloatArray, paper: Int, light: Int, sway: Float) {
        val (x, y) = at
        for (j in -3..3) c.drawPath(Path().apply {
            moveTo(x, y); cubicTo(x + j, y + 7f, x + j * 1.5f + sway * 0.4f, y + 16f, x + j * 1.7f + sway, y + 25f - abs(j))
        }, fill(if (j % 2 == 0) paper else mix(paper, light, 0.4f)).apply { style = Paint.Style.STROKE; strokeWidth = 1.7f })
        c.drawCircle(x, y + 1f, 3f, fill(light))
    }

    /** The same star as pixel art: drawn very small, then made big without smoothing. */
    private fun pixel(c: Canvas, paper: Int, light: Int, power: Float, reach: Float) {
        val cell = 6f
        val half = floor(reach / cell).toInt()
        val n = half * 2 + 1
        val tiny = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val slice = TURN / 5f
        val far = 102f
        val ix = 47f * cos(slice / 2f); val iy = 47f * sin(slice / 2f)
        for (gy in -half..half) for (gx in -half..half) {
            // Mirrored from one half, so left and right match
            val d = hypot(gx.toFloat(), gy.toFloat()) * cell
            val a = atan2(abs(gx).toFloat(), -gy.toFloat())
            val off = a - slice * floor(a / slice + 0.5f)
            val along = d * cos(off); val beside = abs(d * sin(off))
            val color = if ((far - along) * iy > (far - ix) * beside) {
                val onFold = beside < cell * 0.55f
                val bright = (off <= 0f) == (gx >= 0)
                val t = d / far
                val warm = if (t < 0.17f) 0.85f else if (t < 0.32f) 0.55f else if (t < 0.5f) 0.25f else 0f
                when {
                    onFold && (abs(along - far * 0.56f) < cell * 0.55f || abs(along - far * 0.76f) < cell * 0.55f) -> mix(light, WHITE, 0.4f)
                    else -> mix(if (bright) paper else mix(paper, BLACK, 0.3f), light, warm * power)
                }
            } else {
                // Light in steps, with a checked edge between them
                val strength = power * (1f - d / (reach * 0.98f))
                val step = floor(strength * 5f + if ((gx + gy) and 1 == 0) 0f else 0.5f) / 5f
                if (step <= 0f) continue
                faint(light, (120 * step * step).toInt())
            }
            tiny.setPixel(gx + half, gy + half, color)
        }
        val edge = n * cell / 2f
        c.drawBitmap(tiny, null, RectF(-edge, -edge, edge, edge), Paint().apply { isFilterBitmap = false; isAntiAlias = false })
    }
}
