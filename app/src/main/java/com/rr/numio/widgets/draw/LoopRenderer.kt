package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.rr.numio.widgets.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * In the loop: a clock with a little man who can't get off. He hangs from the hand on the way down, pulls himself up,
 * walks on top of it on the way up, climbs to the tip and waves. Then it all starts again. He is on the second hand,
 * or on the minute hand, and has sixty poses, see [LoopPoses].
 * The middle of the clock is (0, 0), and all hands are drawn pointing up.
 */
internal class LoopRenderer(private val context: Context, val man: Int, private val ink: Int, val face: Int, private val shadow: Boolean, private val small: Boolean) {

    private fun line(color: Int, width: Float) = fill(color, shadow).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    /** The whole clock. Without a [second], he is on the minute hand. */
    fun all(c: Canvas, hour: Int, minute: Int, second: Int?) {
        dial(c)
        fun turned(degrees: Float, draw: (Canvas) -> Unit) { c.save(); c.rotate(degrees); draw(c); c.restore() }
        turned((hour % 12) * 30f + minute * 0.5f, ::hourHand)
        turned(minute * 6f + (second ?: 0) * 0.1f, ::minuteHand)
        man(c, second ?: minute)
    }

    fun dial(c: Canvas) {
        c.drawCircle(0f, 0f, 139f, line(ink, 5.5f))
        val number = text(context, R.font.inter_tight, if (small) 34f else 28f, ink, Paint.Align.CENTER, shadow)
        for (i in 0 until 12) {
            val a = i * PI.toFloat() / 6f; val x = sin(a); val y = -cos(a)
            if (i % 3 == 0) c.drawText(if (i == 0) "12" else "$i", x * 114f, middle(number, y * 114f), number)
            else c.drawLine(x * 112f, y * 112f, x * 124f, y * 124f, line(ink, 4.8f))
        }
    }

    fun hourHand(c: Canvas) = c.drawLine(0f, 0f, 0f, -52f, line(ink, 12f))

    fun minuteHand(c: Canvas) {
        c.drawLine(0f, 0f, 0f, -86f, line(ink, 8f))
        c.drawCircle(0f, 0f, 11f, fill(ink))
    }

    /** He and the thin hand he holds on to, at one of its sixty places. */
    fun man(c: Canvas, at: Int) {
        val (x, y) = LoopPoses.heads[at]
        c.drawCircle(x, y, LoopPoses.HEAD, fill(face))
        val (left, top, w, h) = LoopPoses.boxes[at]
        // As sharp as the clock itself: a drawable only has whole pixels
        val fine = 8
        context.getDrawable(LoopPoses.pictures[at])!!.mutate().apply {
            setTint(man)
            setBounds(0, 0, w * fine, h * fine)
            c.save()
            c.translate(left.toFloat(), top.toFloat())
            c.scale(1f / fine, 1f / fine)
            draw(c)
            c.restore()
        }
    }

    /** For phones whose second hand glides: one pose that turns with it. */
    fun fixedMan(c: Canvas) {
        c.save(); c.rotate(-60f); man(c, 10); c.restore()
    }
}
