package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import com.rr.numio.widgets.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * In the loop: a clock with a little man who can't get off.
 *  - On the second hand he holds on while it turns him around, once a minute.
 *  - On the minute hand he has a pose for every minute: he hangs from it on the way down, walks on top of it
 *    on the way up, climbs to the tip and waves at the full hour. Then it all starts again.
 * The middle of the clock is (0, 0), and all hands are drawn pointing up.
 */
internal class LoopRenderer(private val context: Context, private val man: Int, private val ink: Int, private val face: Int, private val shadow: Boolean, private val small: Boolean) {

    private fun line(color: Int, width: Float) = fill(color, shadow).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    /** The whole clock. Without a [second], he is on the minute hand. */
    fun all(c: Canvas, hour: Int, minute: Int, second: Int?) {
        dial(c)
        fun turned(degrees: Float, draw: (Canvas) -> Unit) { c.save(); c.rotate(degrees); draw(c); c.restore() }
        turned((hour % 12) * 30f + minute * 0.5f, ::hourHand)
        if (second != null) {
            turned(minute * 6f + second * 0.1f, ::minuteHand)
            turned(second * 6f, ::secondHand)
        } else onMinuteHand(c, minute)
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

    fun minuteHand(c: Canvas) = c.drawLine(0f, 0f, 0f, -86f, line(ink, 8f))

    fun secondHand(c: Canvas) {
        c.save()
        // Thought out for ten seconds past, when he simply hangs down
        c.rotate(-60f)
        val u = PointF(sin(PI.toFloat() / 3f), -0.5f)
        c.drawLine(0f, 0f, u.x * 99f, u.y * 99f, line(man, 4.5f))
        val p = line(man, if (small) 6f else 4.8f)
        val body = Path().apply {
            moveTo(39f, -22.5f); quadTo(43f, 10f, 65f, 17f)            // one arm
            moveTo(71f, -41f); quadTo(80f, 8f, 65f, 17f)               // the other
            quadTo(75f, 31f, 66f, 46f)                                 // the back
            lineTo(46f, 34f); lineTo(37f, 56f); lineTo(29f, 51f)       // legs that kick
            moveTo(66f, 46f); lineTo(51f, 60f); lineTo(67f, 78f); lineTo(60f, 84f)
        }
        c.drawPath(body, p)
        c.drawCircle(39f, -22.5f, 5f, fill(man)); c.drawCircle(71f, -41f, 5f, fill(man))
        head(c, 61f, 2f, 15f, -1f, -0.4f)
        c.restore()
        c.drawCircle(0f, 0f, 11f, fill(ink))
    }

    private fun head(c: Canvas, x: Float, y: Float, r: Float, lookX: Float, lookY: Float) {
        c.drawCircle(x, y, r, fill(face))
        c.drawCircle(x, y, r, line(man, if (small) 5.5f else 4.5f))
        for (k in listOf(-0.24f, 0.24f)) {
            val ex = x + r * (lookX * 0.28f + k); val ey = y + r * lookY * 0.28f
            c.drawLine(ex, ey - r * 0.13f, ex, ey + r * 0.13f, fill(man).apply { style = Paint.Style.STROKE; strokeWidth = r * 0.2f; strokeCap = Paint.Cap.ROUND })
        }
    }

    private fun onMinuteHand(c: Canvas, minute: Int) {
        c.save()
        c.scale(0.94f, 0.94f)
        val pose = pose(minute)
        c.drawLine(0f, 0f, pose.hand.x * 90f, pose.hand.y * 90f, line(ink, 6f))
        c.drawCircle(0f, 0f, 12f, fill(ink))
        val body = Path()
        for (l in pose.lines) l.forEachIndexed { i, p -> if (i == 0) body.moveTo(p.x, p.y) else body.lineTo(p.x, p.y) }
        c.drawPath(body, line(man, if (small) 6f else 4.8f))
        pose.fists.forEach { c.drawCircle(it.x, it.y, 5f, fill(man)) }
        head(c, pose.head.x, pose.head.y, 12f, pose.look.x, pose.look.y)
        c.restore()
    }

    class Pose(val hand: PointF, val lines: List<List<PointF>>, val fists: List<PointF>, val head: PointF, val look: PointF)

    companion object {
    /** An arm or leg of two equal bones between [a] and [b]; [side] says which way the elbow or knee points. */
    private fun limb(a: PointF, b: PointF, bone: Float, side: Int): List<PointF> {
        val dx = b.x - a.x; val dy = b.y - a.y
        val d = hypot(dx, dy).coerceAtLeast(0.01f)
        val half = min(d, bone * 1.998f) / 2f
        val out = sqrt((bone * bone - half * half).coerceAtLeast(0f)) * side
        return listOf(a, PointF(a.x + dx / d * half - dy / d * out, a.y + dy / d * half + dx / d * out), b)
    }

    fun pose(m: Int): Pose {
        val t = m * PI.toFloat() / 30f
        val u = PointF(sin(t), -cos(t))
        /** A point on the hand, [r] from the middle and [n] beside it */
        fun at(r: Float, n: Float = 0f) = PointF(u.x * r - u.y * n, u.y * r + u.x * n)
        val odd = m % 2 == 1
        return when (m) {
            // Hangs from it, legs kicking. When it points down he holds on closer to the middle.
            in 5..39 -> {
                val steep = (if (m < 30) (m - 17) / 8f else (41 - m) / 5f).coerceIn(0f, 1f)
                val r = 62f - 27f * steep
                val beside = if (m < 30) -9f else 9f
                val sway = (if (odd) -4f else 4f) * (1f - 0.6f * steep)
                val h1 = at(r - 13f + 4f * steep); val h2 = at(r + 13f - 4f * steep)
                val mid = at(r)
                val neck = PointF(mid.x + sway * 0.4f + beside * steep + ((8 - m) / 3f).coerceAtLeast(0f) * 6f, mid.y + 30f - 3f * steep)
                val hip = PointF(neck.x + sway * 1.1f, neck.y + 21f)
                val low = 27f - 9f * (mid.y / 60f).coerceIn(0f, 1f)
                val f1 = PointF(hip.x - if (odd) 13f else 9f, hip.y + low - if (odd) 6f else 0f)
                val f2 = PointF(hip.x + if (odd) 8f else 12f, hip.y + low - if (odd) 0f else 6f)
                Pose(u, listOf(limb(neck, h1, 18f, 1), limb(neck, h2, 18f, -1), listOf(neck, hip),
                    limb(hip, f1, 16f, -1) + PointF(f1.x - 6f, f1.y - 1f), limb(hip, f2, 16f, -1) + PointF(f2.x + 6f, f2.y - 1f)),
                    listOf(h1, h2), PointF(neck.x - sway * 0.2f + beside / 4.5f * steep, neck.y - 10f),
                    if (odd) PointF(0.6f, -0.8f) else PointF(0.8f, 0.8f))
            }
            // Walks up along the top of it, arms out
            in 40..51 -> {
                val s = if (odd) 6f else 0f
                val f1 = at(48f + s, 5.5f); val f2 = at(72f - s, 5.5f)
                val hip = PointF((f1.x + f2.x) / 2f + 2f, (f1.y + f2.y) / 2f - 24f)
                val neck = PointF(hip.x - 3f, hip.y - 21f)
                val w = if (odd) 6f else -6f
                Pose(u, listOf(listOf(neck, hip),
                    limb(hip, f1, 17f, 1) + PointF(f1.x + u.x * 6f, f1.y + u.y * 6f), limb(hip, f2, 17f, 1) + PointF(f2.x + u.x * 6f, f2.y + u.y * 6f),
                    listOf(neck, PointF(neck.x - 13f, neck.y + 5f + w * 0.3f), PointF(neck.x - 24f, neck.y - 4f + w)),
                    listOf(neck, PointF(neck.x + 13f, neck.y + 5f - w * 0.3f), PointF(neck.x + 24f, neck.y - 4f - w))),
                    emptyList(), PointF(neck.x - 2f, neck.y - 14f), PointF(-1f, -0.3f))
            }
            // Climbs it like a pole, and waves at the full hour
            else -> {
                val s = if (odd) 3f else -3f
                val top = m >= 59 || m <= 1
                val neck = at(55f, 14f); val hip = at(34f, 16f)
                val h1 = at(80f + s); val h2 = at(62f - s)
                Pose(u, listOf(listOf(neck, hip), listOf(neck, at(63f, 2f), h2),
                    if (top) listOf(neck, at(58f, 30f), at(74f + s, 37f + s)) else listOf(neck, at(66f, 5f), h1),
                    listOf(hip, at(41f, 3f), at(26f + s, 2f)), listOf(hip, at(30f, 25f), at(17f - s, 8f), at(17f - s, 2f))),
                    if (top) listOf(h2) else listOf(h1, h2), at(70f, 17f), if (top) PointF(0.3f, 0.2f) else PointF(-0.8f, -0.8f))
            }
        }
    }
    }
}
