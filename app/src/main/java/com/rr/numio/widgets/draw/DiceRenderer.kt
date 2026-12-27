package com.rr.numio.widgets.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.rr.numio.widgets.Look
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * One dice. In the first design a man in a mundu runs on top while it rolls, and how he feels
 * about the number shows when it stops: a one costs him his mundu, a six makes him fly.
 */
object DiceRenderer {
    /** A roll goes over this many corners */
    const val TURNS = 5
    private const val GROUND = 266f
    private const val HALF = 50f
    private const val ROUND = 21f

    private const val HAIR = 0xFF1B1714.toInt()
    private const val STRAND = 0xFF5B4C43.toInt()
    private const val SKIN = 0xFFF0AE34.toInt()
    private const val SHIRT = 0xFFD9472F.toInt()
    private const val COLLAR = 0xFFA8321F.toInt()
    private const val CLOTH = 0xFFF4ECDC.toInt()
    private const val FOLD = 0xFFB5A687.toInt()
    private const val TAN = 0xFF8F5A10.toInt()
    private const val GOLD = 0xFFD08E12.toInt()
    private const val SHORTS = 0xFF6FA3DC.toInt()
    private const val SWEAT = 0xFFA9D3F2.toInt()
    private const val GLASSES = 0xFF0B0B0D.toInt()

    /**
     * [number] is what it shows. While it rolls, [angle] is how far it has turned, see [face].
     * [hop] is how high he is above his place.
     */
    fun render(width: Int, height: Int, look: Look, number: Int, small: Boolean = false, angle: Float? = null, hop: Float = 0f): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        if (look.card) {
            board.drawCard(fill(look.backPaint))
            board.fitInside(round = false)
        }
        val body = if (look.card) seenOn(look.first, look.back) else look.first
        c.translate(board.w / 2f - 150f, board.h / 2f - 150f)
        // How far the middle of a rolling dice is from the ground, for one of the normal size
        val r = (angle ?: 0f) * PI.toFloat() / 180f
        val middle = (HALF - ROUND) * (abs(cos(r)) + abs(sin(r))) + ROUND
        val turned = angle?.let { -(it - 90f * floor((it + 45f) / 90f)) } ?: 0f
        if (small || look.style != "man") {
            // Turning, its corners need more room
            val size = (if (small) 2.3f else 1.9f) * HALF / middle
            dice(c, 150f, 150f, size, turned, number, body, look.needsShadow)
            return board.bitmap
        }
        val line = if (look.card) inkOn(look.back) else body
        c.drawLine(38f, GROUND + 3f, 262f, GROUND + 3f, stroke(line, 5f).apply { if (look.needsShadow) setShadowLayer(4f, 1f, 2f, SHADOW) })
        dice(c, 150f, GROUND - middle, 1f, turned, number, body, look.needsShadow)
        // His hair is dark, so on a dark card it needs a light edge. The wallpaper can be dark too.
        fun lost(color: Int, below: Double) = look.card && ColorUtils.calculateContrast(color, ColorUtils.setAlphaComponent(look.back, 255)) < below
        // The same for his white mundu on a light card, and for his skin on a yellow one
        val edge = Rims(hair = !look.card || look.seeThrough || lost(HAIR, 1.9), cloth = lost(CLOTH, 1.3), skin = lost(SKIN, 1.35))
        c.save()
        if (angle == null) {
            c.translate(150f, GROUND - 2 * HALF - hop)
            man(c, POSES.getValue(number), number, edge)
        } else {
            c.translate(150f, GROUND - 2 * middle + 2f)
            man(c, between(RUN_1, RUN_2, (1f + sin(angle / 19f)) / 2f), 0, edge)
        }
        c.restore()
        return board.bitmap
    }

    /** Which of the [TURNS] + 1 faces of a roll is up at [angle]. */
    fun face(angle: Float) = floor((angle + 45f) / 90f).toInt().coerceIn(0, TURNS)

    private val DOTS = listOf(
        listOf(0 to 0), listOf(-1 to -1, 1 to 1), listOf(-1 to -1, 0 to 0, 1 to 1), listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1),
        listOf(-1 to -1, 1 to -1, 0 to 0, -1 to 1, 1 to 1), listOf(-1 to -1, 1 to -1, -1 to 0, 1 to 0, -1 to 1, 1 to 1)
    )

    private fun dice(c: Canvas, x: Float, y: Float, size: Float, turned: Float, number: Int, color: Int, shadow: Boolean) {
        c.save(); c.translate(x, y); c.scale(size, size); c.rotate(turned)
        c.drawRoundRect(RectF(-HALF, -HALF, HALF, HALF), ROUND, ROUND, fill(color, shadow))
        val dot = fill(inkOn(color))
        for ((dx, dy) in DOTS[number - 1]) c.drawCircle(dx * 25f, dy * 25f, 9.5f, dot)
        c.restore()
    }

    // The man. (0, 0) is where he stands.

    private class P(val x: Float, val y: Float)

    private fun p(vararg n: Int) = List(n.size / 2) { P(n[it * 2].toFloat(), n[it * 2 + 1].toFloat()) }

    /**
     * Head, shoulders and hips; from the shoulders the elbow and hand of the near and the far arm;
     * from the hips the knee, foot and toes of both legs; and the mundu, waist first. Without one he sits in his shorts.
     */
    private class Pose(val main: List<P>, val near: List<P>, val far: List<P>, val leg1: List<P>, val leg2: List<P>, val mundu: List<P>? = null) {
        val head get() = main[0]
        val neck get() = main[1]
        val hips get() = main[2]
    }

    private val RUN_1 = Pose(p(8, -86, 3, -59, -2, -36), p(-14, -49, -23, -38), p(18, -47, 30, -57), p(15, -26, 9, -6, 17, -6), p(-9, -20, -27, -18, -31, -11), p(-11, -40, 8, -40, 22, -24, -20, -13))
    private val RUN_2 = Pose(p(8, -90, 3, -63, -2, -40), p(17, -51, 30, -58), p(-13, -52, -25, -43), p(-7, -21, -24, -14, -28, -7), p(14, -25, 5, -3, 14, -3), p(-11, -44, 8, -44, 22, -22, -17, -17))

    private val POSES = mapOf(
        1 to Pose(p(38, -62, 27, -36, 20, -9), p(50, -17, 46, -41), p(13, -20, 4, -5), p(57, -7, 60, 20, 70, 20), p(61, -7, 71, 18, 81, 16)),
        2 to Pose(p(0, -86, 0, -59, 0, -34), p(-20, -47, -36, -58), p(20, -47, 36, -58), p(-8, -18, -9, -4, -19, -4), p(8, -18, 9, -4, 19, -4), p(-9, -38, 9, -38, 17, -11, -17, -11)),
        3 to Pose(p(2, -86, 0, -59, -1, -34), p(-20, -46, -8, -37), p(24, -45, 17, -65), p(-9, -18, -10, -4, -20, -4), p(8, -18, 9, -4, 19, -4), p(-10, -38, 9, -38, 17, -11, -18, -11)),
        4 to Pose(p(0, -86, 0, -59, 0, -34), p(-22, -46, -9, -36), p(22, -46, 9, -36), p(-9, -18, -11, -4, -21, -4), p(9, -18, 11, -4, 21, -4), p(-9, -38, 9, -38, 17, -19, -17, -19)),
        5 to Pose(p(-2, -86, 0, -59, -1, -34), p(-22, -46, -9, -36), p(25, -68, 31, -92), p(-9, -18, -11, -4, -21, -4), p(11, -20, 10, -4, 20, -4), p(-10, -38, 9, -38, 19, -19, -17, -19)),
        6 to Pose(p(0, -101, 0, -74, 0, -50), p(-23, -84, -33, -108), p(23, -84, 33, -108), p(-17, -38, -30, -21, -39, -27), p(17, -38, 30, -21, 39, -27), p(-9, -54, 9, -54, 30, -32, -30, -32))
    )

    private fun between(a: Pose, b: Pose, t: Float): Pose {
        fun mix(a: List<P>, b: List<P>) = a.zip(b) { m, n -> P(m.x + (n.x - m.x) * t, m.y + (n.y - m.y) * t) }
        return Pose(mix(a.main, b.main), mix(a.near, b.near), mix(a.far, b.far), mix(a.leg1, b.leg1), mix(a.leg2, b.leg2), mix(a.mundu!!, b.mundu!!))
    }

    private fun stroke(color: Int, width: Float) = fill(color).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private fun Canvas.line(path: String, color: Int, width: Float) = drawPath(PathParser.createPathFromPathData(path), stroke(color, width))

    /** Filled, with round corners made by a line of [width] around it. */
    private fun Canvas.shape(path: String, color: Int, width: Float = 0f) =
        drawPath(PathParser.createPathFromPathData(path), if (width == 0f) fill(color) else stroke(color, width).apply { style = Paint.Style.FILL_AND_STROKE })

    private fun Canvas.dot(x: Float, y: Float, r: Float, color: Int) = drawCircle(x, y, r, fill(color))

    private fun path(vararg points: P) = "M" + points.joinToString("L") { "${it.x},${it.y}" }

    /** What needs a thin line around it to be seen on the card. */
    private class Rims(val hair: Boolean, val cloth: Boolean, val skin: Boolean)

    /** [mood] is the number, or 0 while he runs. */
    private fun man(c: Canvas, q: Pose, mood: Int, rims: Rims) {
        if (rims.skin) {
            for ((from, limb) in listOf(q.hips to q.leg1, q.hips to q.leg2, q.neck to q.near, q.neck to q.far)) c.line(path(from, *limb.toTypedArray()), TAN, 10f)
            for (hand in listOf(q.near[1], q.far[1])) c.dot(hand.x, hand.y, 6.5f, TAN)
        }
        val s = q.neck; val h = q.hips
        fun sleeve(elbow: P) = path(s, P(s.x + (elbow.x - s.x) * 0.62f, s.y + (elbow.y - s.y) * 0.62f))
        for (leg in listOf(q.leg1, q.leg2)) c.line(path(h, *leg.toTypedArray()), SKIN, 7f)
        val m = q.mundu
        if (m != null) {
            if (rims.cloth) c.shape(path(*m.toTypedArray()) + "Z", FOLD, 8f)
            c.shape(path(*m.toTypedArray()) + "Z", CLOTH, 5f)
            c.line(path(m[2], m[3]), GOLD, 3.4f)
            c.line(path(P(m[1].x - 5f, m[1].y + 4f), P(m[2].x - 9f, m[2].y - 1f)), GOLD, 2.6f)
        } else {
            c.line("M22,-8L46,-8", SHORTS, 17f)
            for ((x, y) in listOf(25f to -12f, 33f to -5f, 41f to -12f, 48f to -5f)) c.dot(x, y, 2f, CLOTH)
            // And there it lies
            val fallen = "M54,101L60,96Q72,97 76,91Q84,87 90,93Q95,97 104,95L117,98L116,101Z"
            if (rims.cloth) c.shape(fallen, FOLD, 6f)
            c.shape(fallen, CLOTH, 3f)
            c.line("M60,97Q74,99 80,94Q86,91 90,96Q96,100 116,98.5", GOLD, 3f)
            c.line("M82,90L83,94", FOLD, 1.6f)
        }
        c.line(path(s, *q.far.toTypedArray()), SKIN, 7f)
        c.shape(path(P(s.x - 6f, s.y + 3f), P(s.x + 6f, s.y + 3f), P(h.x + 7f, h.y - 4f), P(h.x - 7f, h.y - 4f)) + "Z", SHIRT, 8f)
        c.line(sleeve(q.far[0]), SHIRT, 12f)
        c.line(path(s, *q.near.toTypedArray()), SKIN, 7f)
        c.line(sleeve(q.near[0]), SHIRT, 12f)
        c.line(path(P(s.x, s.y + 9f), P(s.x * 0.4f + h.x * 0.6f, s.y * 0.4f + h.y * 0.6f)), COLLAR, 2f)
        c.shape(path(P(s.x - 9f, s.y - 2f), P(s.x, s.y + 7f), P(s.x + 9f, s.y - 2f)) + "Z", COLLAR, 3f)
        c.shape(path(P(s.x - 4f, s.y - 2f), P(s.x, s.y + 3f), P(s.x + 4f, s.y - 2f)) + "Z", SKIN, 2f)
        c.save(); c.translate(q.head.x - 3f, q.head.y)
        head(c, mood, rims)
        c.restore()
        for (hand in listOf(q.near[1], q.far[1])) c.dot(hand.x, hand.y, 5f, SKIN)
    }

    private const val TOP = "M-13,5C-23,3 -25,-10 -18,-17C-19,-25 -6,-32 4,-29C13,-33 24,-25 23,-15C24,-12 22,-8 20,-6C19,-11 14,-14 9,-13C2,-11 -6,-12 -10,-6C-9,-1 -11,2 -13,5Z"
    private const val BEARD = "M-13.5,0Q-12,8 -5,9Q-1,4 5,6Q11,4 14,9Q20,8 21,0Q24,22 4,23Q-15,22 -13.5,0Z"

    private val BROWS = listOf(
        "M-5,-11L1,-12M9,-12L15,-10", "M-5,-8L1,-11M9,-11L15,-8", "M-5,-8L1,-8M9,-13Q12,-15 15,-12",
        "M-5,-10L1,-8M9,-10L15,-12", "M-5,-9L1,-10M9,-10L15,-9", "M-5,-11Q-2,-13 1,-11M9,-11Q12,-13 15,-11"
    )

    private fun head(c: Canvas, mood: Int, rims: Rims) {
        if (rims.skin) c.dot(-15f, 4f, 6.5f, TAN)
        if (rims.hair) { c.shape(TOP, CLOTH, 4f); c.shape(BEARD, CLOTH, 4f) }
        c.shape(TOP, HAIR, 1f)
        c.drawOval(RectF(-13f, -17f, 21f, 19f), fill(SKIN))
        c.dot(-15f, 4f, 5f, SKIN)
        c.shape(TOP, HAIR, 1f)
        c.line("M-18,-9C-15,-18 -4,-22 7,-19M-11,-22C-4,-27 6,-26 13,-21", STRAND, 2f)
        c.shape(BEARD, HAIR)
        when (mood) {
            6 -> {
                c.shape("M-7,-5h11v4q-5,6 -11,0ZM8,-5h10v4q-5,6 -10,0Z", GLASSES, 2f)
                c.line("M-13,-5H19", GLASSES, 2.6f)
                c.line("M-4,-3l2,2M11,-3l2,2", CLOTH, 1.6f)
            }
            5 -> c.line("M-5,-2Q-2,-6 1,-2M9,-2Q12,-6 15,-2", HAIR, 2.6f)
            0 -> for (x in listOf(-2f, 12f)) { c.dot(x, -3f, 4.6f, CLOTH); c.dot(x + 1f, -3f, 1.9f, HAIR) }
            else -> {
                // Thinking, he looks up; without his mundu, down
                val dx = if (mood == 3) 1.5f else 0f
                val dy = if (mood == 3) -1.5f else if (mood == 1) 1f else 0f
                for (x in listOf(-2f, 12f)) c.drawOval(RectF(x + dx - 2.3f, dy - 6.6f, x + dx + 2.3f, dy + 0.6f), fill(HAIR))
            }
        }
        BROWS.getOrNull(mood)?.let { c.line(it, HAIR, 2.6f) }
        when (mood) {
            0 -> c.drawOval(RectF(2f, 10.2f, 8f, 17.8f), fill(CLOTH))
            1 -> c.line("M0,15Q5,10 10,15", CLOTH, 2.4f)
            2 -> c.line("M1,13H9", CLOTH, 2.4f)
            3 -> c.line("M3,14L9,12.5", CLOTH, 2.4f)
            4 -> c.line("M0,12Q5,16 10,12", CLOTH, 2.4f)
            else -> c.shape("M-2,11H12Q11,18.5 5,18.5Q-1,18.5 -2,11Z", CLOTH)
        }
        if (mood == 0) c.line("M-31,-10l-8,-3M-29,-20l-6,-6M-31,1l-8,1", SWEAT, 3.2f)
    }
}
