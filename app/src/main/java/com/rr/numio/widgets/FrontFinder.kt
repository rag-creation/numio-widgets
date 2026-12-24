package com.rr.numio.widgets

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Finds the clean edge of something in a photo that was roughly rubbed over with a finger.
 *
 * Well inside the rubbed part is surely the thing, well outside is surely not. For the strip in
 * between, each pixel is compared with the colours of both sides, and then the answer spreads
 * between neighbours that look alike and stops where the photo has an edge.
 * No AI model, only arithmetic, so it runs on the phone in a moment.
 */
class FrontFinder(private val w: Int, private val h: Int, private val rgb: IntArray) {

    /**
     * [rub]: the rubbed part. [front], [back]: places that are certain, like the middle of a stroke.
     * Returns how much each pixel belongs to the front, 0 to 1.
     */
    fun find(rub: BooleanArray, front: BooleanArray, back: BooleanArray): FloatArray {
        val n = w * h
        val area = filled(BooleanArray(n) { rub[it] && !back[it] }, back)
        if (area.none { it }) return FloatArray(n)
        val k = max(w, h) / 480f
        val inside = distance(area, false)          // to the nearest pixel outside
        val outside = distance(area, true)
        val sureFront = BooleanArray(n) { (inside[it] > 12f * k || front[it]) && !back[it] }
        val sureBack = BooleanArray(n) { !sureFront[it] && (outside[it] > 22f * k || back[it]) }
        if (sureFront.none { it }) for (i in 0 until n) if (area[i] && inside[i] > 2f * k) sureFront[i] = true
        val a = FloatArray(n) { if (sureFront[it]) 1f else 0f }
        if (sureFront.none { it } || sureBack.none { it }) return FloatArray(n) { if (area[it]) 1f else 0f }

        // Only what is near the thing says something about its edge
        val near = BooleanArray(n) { sureBack[it] && outside[it] < 110f * k }
        val ours = Colours(sureFront); val theirs = Colours(if (near.count { it } > 50) near else sureBack)
        val open = (0 until n).filter { !sureFront[it] && !sureBack[it] }.toIntArray()
        val guess = FloatArray(n); val trust = FloatArray(n)
        for (i in open) {
            val colour = ln((ours.likely(i) + 1e-12) / (theirs.likely(i) + 1e-12)).coerceIn(-4.0, 4.0)
            val place = ((if (area[i]) inside[i] else -outside[i]) / (10f * k) + 0.35f).coerceIn(-1.3f, 1.6f)
            val p = (1.0 / (1.0 + exp(-(colour + 2.2 * place)))).toFloat()
            guess[i] = p; trust[i] = 0.08f * kotlin.math.abs(2 * p - 1) + 1e-6f; a[i] = p
        }
        spread(a, guess, trust, open)

        // Small holes in the middle are mistakes, unless they were rubbed out
        val solid = filled(BooleanArray(n) { a[it] > 0.5f }, back)
        for (i in 0 until n) {
            val t = ((a[i] - 0.35f) / 0.35f).coerceIn(0f, 1f)
            a[i] = if (back[i]) 0f else if (solid[i] && a[i] <= 0.5f) 1f else t * t * (3 - 2 * t)
        }
        return a
    }

    private fun difference(i: Int, j: Int): Float {
        val a = rgb[i]; val b = rgb[j]
        val r = (a shr 16 and 255) - (b shr 16 and 255); val g = (a shr 8 and 255) - (b shr 8 and 255); val u = (a and 255) - (b and 255)
        return (r * r + g * g + u * u).toFloat()
    }

    /** Lets neighbours agree with each other, as strongly as their colours are alike. */
    private fun spread(a: FloatArray, guess: FloatArray, trust: FloatArray, open: IntArray) {
        var sum = 0.0; var count = 0
        for (y in 0 until h step 2) for (x in 0 until w - 1 step 2) { sum += difference(y * w + x, y * w + x + 1); count++ }
        val beta = 1.5f / max(1f, (sum / max(1, count)).toFloat())
        val dx = intArrayOf(1, -1, 0, 0, 1, -1, 1, -1); val dy = intArrayOf(0, 0, 1, -1, 1, -1, -1, 1)
        val pull = FloatArray(open.size * 8)
        for ((k, i) in open.withIndex()) {
            val x = i % w; val y = i / w
            for (d in 0 until 8) {
                val nx = x + dx[d]; val ny = y + dy[d]
                if (nx in 0 until w && ny in 0 until h) pull[k * 8 + d] = (exp(-beta * difference(i, ny * w + nx)) + 1e-3f) * if (d < 4) 1f else 0.707f
            }
        }
        val step = IntArray(8) { dy[it] * w + dx[it] }
        repeat(140) { turn ->
            for (q in open.indices) {
                val k = if (turn % 2 == 0) q else open.size - 1 - q
                val i = open[k]
                var top = trust[i] * guess[i]; var under = trust[i]
                for (d in 0 until 8) { val p = pull[k * 8 + d]; if (p > 0f) { top += p * a[i + step[d]]; under += p } }
                a[i] = (a[i] + 1.6f * (top / under - a[i])).coerceIn(0f, 1f)
            }
        }
    }

    /** The main colours of a part of the photo. */
    private inner class Colours(part: BooleanArray) {
        private val m = 7
        private val c = Array(m) { FloatArray(3) }
        private val spreadOf = FloatArray(m); private val share = FloatArray(m)

        init {
            val rnd = Random(1)
            val all = part.indices.filter { part[it] }
            val some = if (all.size > 3000) List(3000) { all[rnd.nextInt(all.size)] } else all
            val v = some.map { floatArrayOf((rgb[it] shr 16 and 255).toFloat(), (rgb[it] shr 8 and 255).toFloat(), (rgb[it] and 255).toFloat()) }
            for (j in 0 until m) v[rnd.nextInt(v.size)].copyInto(c[j])
            val own = IntArray(v.size)
            repeat(10) {
                for (q in v.indices) own[q] = (0 until m).minBy { far(v[q], c[it]) }
                for (j in 0 until m) {
                    val mine = v.indices.filter { own[it] == j }
                    if (mine.isNotEmpty()) for (d in 0..2) c[j][d] = (mine.sumOf { v[it][d].toDouble() } / mine.size).toFloat()
                }
            }
            for (j in 0 until m) {
                val mine = v.indices.filter { own[it] == j }
                share[j] = mine.size / v.size.toFloat()
                spreadOf[j] = if (mine.isEmpty()) 1e9f else max(30f, (mine.sumOf { far(v[it], c[j]).toDouble() } / mine.size).toFloat())
            }
        }

        private fun far(a: FloatArray, b: FloatArray): Float { val x = a[0] - b[0]; val y = a[1] - b[1]; val z = a[2] - b[2]; return x * x + y * y + z * z }

        fun likely(i: Int): Double {
            val v = floatArrayOf((rgb[i] shr 16 and 255).toFloat(), (rgb[i] shr 8 and 255).toFloat(), (rgb[i] and 255).toFloat())
            var sum = 0.0
            for (j in 0 until m) sum += share[j] * exp(-1.5 * far(v, c[j]) / spreadOf[j]) / (spreadOf[j].toDouble() * sqrt(spreadOf[j].toDouble()))
            return sum
        }
    }

    /** For every pixel inside [area], how far the outside is; or the other way round with [flip]. */
    private fun distance(area: BooleanArray, flip: Boolean): FloatArray {
        val d = FloatArray(w * h) { if (area[it] != flip) 1e6f else 0f }
        fun look(i: Int, x: Int, y: Int, nx: Int, ny: Int, far: Float) { if (nx in 0 until w && ny in 0 until h) { val t = d[ny * w + nx] + far; if (t < d[i]) d[i] = t } }
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; if (d[i] > 0f) { look(i, x, y, x - 1, y, 1f); look(i, x, y, x, y - 1, 1f); look(i, x, y, x - 1, y - 1, 1.414f); look(i, x, y, x + 1, y - 1, 1.414f) } }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) { val i = y * w + x; if (d[i] > 0f) { look(i, x, y, x + 1, y, 1f); look(i, x, y, x, y + 1, 1f); look(i, x, y, x + 1, y + 1, 1.414f); look(i, x, y, x - 1, y + 1, 1.414f) } }
        return d
    }

    /** [area] without the holes that are closed all round, except where [keep] says there is one. */
    private fun filled(area: BooleanArray, keep: BooleanArray): BooleanArray {
        val open = BooleanArray(w * h)
        val todo = IntArray(w * h); var end = 0
        fun visit(i: Int) { if (!area[i] && !open[i]) { open[i] = true; todo[end++] = i } }
        for (x in 0 until w) { visit(x); visit((h - 1) * w + x) }
        for (y in 0 until h) { visit(y * w); visit(y * w + w - 1) }
        for (i in keep.indices) if (keep[i]) visit(i)
        var at = 0
        while (at < end) {
            val i = todo[at++]; val x = i % w; val y = i / w
            if (x > 0) visit(i - 1); if (x < w - 1) visit(i + 1); if (y > 0) visit(i - w); if (y < h - 1) visit(i + w)
        }
        return BooleanArray(w * h) { !open[it] }
    }

    companion object {
        /**
         * The front as a picture. At its soft edge the photo is mixed with the background, so there
         * the colour comes from the nearest pixels that surely belong to the front.
         */
        fun coloured(w: Int, h: Int, rgb: IntArray, a: FloatArray): IntArray {
            val out = rgb.clone()
            var known = BooleanArray(w * h) { a[it] > 0.93f }
            repeat(14) {
                val next = known.clone()
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (known[i] || a[i] <= 0f) continue
                    var r = 0; var g = 0; var b = 0; var n = 0
                    for (dy in -1..1) for (dx in -1..1) {
                        val nx = x + dx; val ny = y + dy
                        if (nx !in 0 until w || ny !in 0 until h || !known[ny * w + nx]) continue
                        val c = out[ny * w + nx]; r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255; n++
                    }
                    if (n > 0) { out[i] = (r / n shl 16) or (g / n shl 8) or (b / n); next[i] = true }
                }
                known = next
            }
            return IntArray(w * h) { ((a[it] * 255).toInt() shl 24) or (out[it] and 0xFFFFFF) }
        }
    }
}
