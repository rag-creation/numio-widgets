package com.rr.numio.widgets.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look

/** The widgets that are one big button: Mute and Flashlight, which turn their colours around when off, and Camera. */
object ButtonRenderer {

    fun render(width: Int, height: Int, look: Look, off: Boolean): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        c.scale(look.zoom, look.zoom, board.w / 2f, board.h / 2f)
        var color = if (look.card) seenOn(look.first, look.back) else look.first
        if (look.card) {
            var card = look.back
            if (off) card = color.also { color = card }
            board.drawCard(fill(if (look.seeThrough) faint(card, 0x80) else card))
            board.fitInside(round = true)
        }
        // A dark shadow under a dark icon only blurs it
        val shadow = look.needsShadow && inkOn(color) == INK
        c.translate(board.w / 2f - 150f, board.h / 2f - 150f)
        when (look.kind) {
            Kind.CAMERA -> camera(c, color, shadow)
            Kind.TORCH -> torch(c, color, shadow, on = !off)
            else -> speaker(c, color, shadow, muted = off)
        }
        return board.bitmap
    }

    private fun line(color: Int, width: Float, shadow: Boolean) = fill(color, shadow).apply {
        style = Paint.Style.STROKE; strokeWidth = width
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private fun speaker(c: Canvas, color: Int, shadow: Boolean, muted: Boolean) {
        c.drawPath(Path().apply {
            moveTo(66f, 126f); lineTo(98f, 126f); lineTo(142f, 88f); lineTo(142f, 212f); lineTo(98f, 174f); lineTo(66f, 174f); close()
        }, line(color, 12f, shadow).apply { style = Paint.Style.FILL_AND_STROKE })
        val p = line(color, 13f, shadow)
        if (muted) {
            c.drawLine(182f, 126f, 230f, 174f, p); c.drawLine(230f, 126f, 182f, 174f, p)
        } else c.drawPath(Path().apply {
            moveTo(174f, 122f); quadTo(192f, 150f, 174f, 178f)
            moveTo(202f, 98f); quadTo(236f, 150f, 202f, 202f)
        }, p)
    }

    private fun torch(c: Canvas, color: Int, shadow: Boolean, on: Boolean) {
        val p = line(color, 13f, shadow)
        c.drawPath(Path().apply {
            moveTo(102f, 98f); lineTo(198f, 98f); lineTo(198f, 122f); lineTo(176f, 152f); lineTo(176f, 230f); quadTo(176f, 244f, 162f, 244f)
            lineTo(138f, 244f); quadTo(124f, 244f, 124f, 230f); lineTo(124f, 152f); lineTo(102f, 122f); close()
        }, p)
        c.drawLine(150f, 176f, 150f, 194f, p)
        if (on) { c.drawLine(150f, 46f, 150f, 66f, p); c.drawLine(98f, 52f, 108f, 68f, p); c.drawLine(202f, 52f, 192f, 68f, p) }
    }

    private fun camera(c: Canvas, color: Int, shadow: Boolean) {
        val p = line(color, 13f, shadow)
        c.drawPath(Path().apply {
            moveTo(62f, 118f); quadTo(62f, 100f, 80f, 100f); lineTo(106f, 100f); lineTo(120f, 78f); lineTo(180f, 78f); lineTo(194f, 100f)
            lineTo(220f, 100f); quadTo(238f, 100f, 238f, 118f); lineTo(238f, 202f); quadTo(238f, 220f, 220f, 220f)
            lineTo(80f, 220f); quadTo(62f, 220f, 62f, 202f); close()
        }, p)
        c.drawCircle(150f, 158f, 34f, p)
        c.drawCircle(208f, 128f, 7f, fill(color, shadow))
    }
}
