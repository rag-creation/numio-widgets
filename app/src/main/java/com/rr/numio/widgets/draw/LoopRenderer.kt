package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import com.rr.numio.widgets.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * In the loop: a clock with a little man on the minute hand. He hangs from it on the way down, walks on
 * top of it on the way up, climbs to the tip, waves at the full hour, and then it all starts again.
 * Every minute has its own pose. The middle of the clock is (0, 0).
 */
internal object LoopRenderer {

    fun draw(context: Context, c: Canvas, hour: Int, minute: Int, man: Int, ink: Int, eyes: Int, shadow: Boolean, small: Boolean) {
        fun line(color: Int, width: Float) = fill(color, shadow).apply {
            style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val number = text(context, R.font.inter_tight, if (small) 40f else 32f, ink, Paint.Align.CENTER, shadow)
        for (i in 0 until 12) {
            val a = i * PI.toFloat() / 6f; val x = sin(a); val y = -cos(a)
            if (i % 3 == 0) c.drawText(if (i == 0) "12" else "$i", x * 121f, middle(number, y * 121f), number)
            else c.drawLine(x * 117f, y * 117f, x * 128f, y * 128f, line(ink, 5f))
        }
        val turn = (hour % 12 + minute / 60f) * PI.toFloat() / 6f
        c.drawLine(0f, 0f, sin(turn) * 50f, -cos(turn) * 50f, line(ink, 13f))

        val pose = pose(minute)
        c.drawLine(0f, 0f, pose.hand.x * 90f, pose.hand.y * 90f, line(ink, 6f))
        c.drawCircle(0f, 0f, 12f, fill(ink))
        val limb = line(man, if (small) 6.5f else 5.2f)
        val body = Path()
        for (l in pose.lines) l.forEachIndexed { i, p -> if (i == 0) body.moveTo(p.x, p.y) else body.lineTo(p.x, p.y) }
        c.drawPath(body, limb)
        pose.fists.forEach { c.drawCircle(it.x, it.y, 5f, fill(man)) }
        c.drawCircle(pose.head.x, pose.head.y, 12f, fill(man))
        for (k in listOf(-3.5f, 3.5f)) {
            val x = pose.head.x + pose.look.x * 3f + k; val y = pose.head.y + pose.look.y * 3f - 1f
            c.drawOval(RectF(x - 1.8f, y - 3.1f, x + 1.8f, y + 3.1f), fill(eyes))
        }
    }

    class Pose(val hand: PointF, val lines: List<List<PointF>>, val fists: List<PointF>, val head: PointF, val look: PointF)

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
