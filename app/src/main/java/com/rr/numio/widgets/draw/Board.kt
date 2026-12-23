package com.rr.numio.widgets.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import kotlin.math.min

/**
 * The drawing board of the 2×2 widgets. Its shorter side is always 300 units;
 * the longer side follows the shape of the widget, so a card can fill the whole space.
 */
internal class Board(width: Int, height: Int, square: Boolean) {
    private val pw = width.coerceAtLeast(60)
    private val ph = height.coerceAtLeast(60)
    private val scale = min(pw, ph) / 300f

    val w = if (square) 300f else pw / scale
    val h = if (square) 300f else ph / scale
    /** Clearly wider than tall, like 2×1 or 4×1 */
    val wide = w > 1.3f * h
    val card = RectF(2f, 2f, w - 2f, h - 2f)

    val bitmap: Bitmap = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply {
        translate((pw - w * scale) / 2f, (ph - h * scale) / 2f)
        scale(scale, scale)
    }

    companion object {
        /** Close to the corners of the phone's own widgets */
        const val CORNER = 54f
    }
}
