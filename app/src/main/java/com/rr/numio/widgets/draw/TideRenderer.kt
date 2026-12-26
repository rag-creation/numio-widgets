package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.toArgb
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.R
import com.rr.numio.widgets.tide.Day
import com.rr.numio.widgets.tide.Night
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The widget of the game TIDE: the sea, with the best run on it. The boat crosses once a day,
 * and the water comes up and goes down twice, like a real tide.
 */
object TideRenderer {

    fun render(context: Context, width: Int, height: Int, look: Look, best: Int, now: Calendar = Now.calendar()): Bitmap {
        val board = Board(width, height, Look.SHAPE_FILL)
        val c = board.canvas; val w = board.w; val h = board.h
        val hour = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f
        val night = hour < 6f || hour >= 19f
        val sea = look.style == "sea"
        val p = if (night) Night else Day

        val sky = if (sea) p.sky.toArgb() else look.back
        val water = if (sea) p.water.toArgb() else seenOn(look.first, look.back)
        val ink = if (sea) p.ink.toArgb() else inkOn(sky)
        val foam = if (sea) p.sail.toArgb() else inkOn(water)
        val hull = if (sea) p.boat.toArgb() else sky
        val sail = if (sea) p.sail.toArgb() else sky
        val edge = if (sea) p.boatDark.toArgb() else water
        val light = if (sea) p.boat.toArgb() else water

        val level = h * (0.64f - 0.05f * cos(hour / 12f * 2f * PI.toFloat()))
        fun surface(x: Float) = level + 5f * sin(x / 34f + hour)
        /** Everything on the card above the water, or below it, starting [by] lower. */
        fun part(above: Boolean, by: Float) = Path().apply {
            val end = if (above) 0f else h
            moveTo(0f, end); var x = 0f
            while (x <= w + 4f) { lineTo(x, surface(x) + by); x += 4f }
            lineTo(w + 4f, end); close()
            op(board.cardPath(), Path.Op.INTERSECT)
        }
        // Only down to the water, or a light line would show around the dark corners
        c.drawPath(part(above = true, by = 3f), fill(sky))
        // Sun or moon
        val sx = w - 62f; val sy = 66f
        if (night) c.drawPath(Path().apply {
            addCircle(sx, sy, 24f, Path.Direction.CW)
            op(Path().apply { addCircle(sx - 11f, sy - 7f, 21f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }, fill(light)) else c.drawCircle(sx, sy, 24f, fill(light))

        // The boat goes from left to right in a day. It is drawn before the water, which hides its keel.
        val bx = 74f + (w - 148f) * hour / 24f
        val by = surface(bx)
        c.save(); c.rotate(6f * cos(bx / 34f + hour), bx, by); c.scale(0.8f, 0.8f, bx, by)
        val rim = fill(edge).apply { style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        c.drawLine(bx, by - 12f, bx, by - 84f, rim)
        val cloth = Path().apply { moveTo(bx + 7f, by - 82f); lineTo(bx + 42f, by - 24f); lineTo(bx + 7f, by - 24f); close() }
        c.drawPath(cloth, fill(sail)); c.drawPath(cloth, rim)
        val body = Path().apply { moveTo(bx - 48f, by - 14f); lineTo(bx + 48f, by - 14f); lineTo(bx + 32f, by + 18f); lineTo(bx - 32f, by + 18f); close() }
        c.drawPath(body, fill(hull)); c.drawPath(body, rim)
        c.restore()

        c.drawPath(part(above = false, by = 0f), fill(water))
        val waves = fill(faint(if (sea) p.wave.toArgb() else foam, if (sea) 0xFF else 0x66)).apply { style = Paint.Style.STROKE; strokeWidth = 4f; strokeCap = Paint.Cap.ROUND }
        var x = 46f
        while (x < w - 60f) { c.drawLine(x, level + 26f, x + 26f, level + 26f, waves); x += 78f }

        c.drawText("TIDE", 36f, 82f, text(context, R.font.inter_tight, 46f, ink, Paint.Align.LEFT))
        val score = if (best > 0) "Best $best m" else "Tap to play"
        val t = text(context, R.font.inter_tight, 32f, foam, Paint.Align.LEFT)
        fitWidth(t, score, w - 72f)
        c.drawText(score, 36f, h - 32f, t)
        return board.bitmap
    }
}
