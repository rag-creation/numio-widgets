package com.rr.numio.widgets.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.rr.numio.widgets.Look
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The drawing board of the 2×2 widgets. Its shorter side is always 300 units;
 * the longer side follows the shape of the widget, so a card can fill the whole space.
 */
internal class Board(width: Int, height: Int, private val shape: String) {
    private val pw = width.coerceAtLeast(60)
    private val ph = height.coerceAtLeast(60)
    private val scale = min(pw, ph) / 300f
    private val fills = shape == Look.SHAPE_FILL

    val w = if (fills) pw / scale else 300f
    val h = if (fills) ph / scale else 300f

    /** Clearly wider than tall, like 2×1 or 4×1 */
    val wide = w > 1.3f * h
    val card = RectF(2f, 2f, w - 2f, h - 2f)

    val bitmap: Bitmap = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply {
        translate((pw - w * scale) / 2f, (ph - h * scale) / 2f)
        scale(scale, scale)
    }

    fun cardPath() = Path().apply {
        when (shape) {
            Look.SHAPE_CIRCLE -> addCircle(150f, 150f, 148f, Path.Direction.CW)
            Look.SHAPE_LEAF -> addRoundRect(card, floatArrayOf(14f, 14f, 130f, 130f, 14f, 14f, 130f, 130f), Path.Direction.CW)
            Look.SHAPE_FLOWER -> {
                addCircle(150f, 150f, 90f, Path.Direction.CW)
                for (i in 0 until 6) {
                    val a = i * PI.toFloat() / 3f - PI.toFloat() / 2f
                    // Joined into one outline, so a see-through card has no darker overlaps
                    op(Path().apply { addCircle(150f + 88f * cos(a), 150f + 88f * sin(a), 60f, Path.Direction.CW) }, Path.Op.UNION)
                }
            }
            else -> addRoundRect(card, CORNER, CORNER, Path.Direction.CW)
        }
    }

    fun drawCard(paint: Paint) = canvas.drawPath(cardPath(), paint)

    /** Makes the content smaller so it stays inside the card's shape. [round] content fits more easily. */
    fun fitInside(round: Boolean) {
        val s = when (shape) {
            Look.SHAPE_CIRCLE -> if (round) 0.92f else 0.76f
            Look.SHAPE_FLOWER -> if (round) 0.8f else 0.72f
            Look.SHAPE_LEAF -> if (round) 0.92f else 0.84f
            else -> return
        }
        canvas.scale(s, s, 150f, 150f)
    }

    companion object {
        /** Close to the corners of the phone's own widgets */
        const val CORNER = 54f
    }
}
