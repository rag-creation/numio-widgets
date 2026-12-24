package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.Photos
import com.rr.numio.widgets.R
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Your photos in frames that aren't just frames:
 *  - Boat window: seen from inside a kettuvallam
 *  - Stamp: with a postmark of today
 *  - Film: a strip of three
 *  - Torn: ripped out, taped and scribbled on
 *  - Pixel: turned into pixel art
 *  - Photo clock: the photo shows through the time
 *  - Shape: a circle, flower or leaf
 */
object PhotoRenderer {

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    fun render(context: Context, width: Int, height: Int, look: Look, small: Boolean = false): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        val pixels = max(board.bitmap.width, board.bitmap.height)
        val film = look.style == "film"
        val names = Photos.now(look, if (film) 3 else 1)
        val pictures = List(if (film) 3 else 1) { i -> names.getOrNull(i)?.let { Photos.load(context, it, pixels / if (film) 2 else 1) } ?: Scene.draw(i) }
        when (look.style) {
            "stamp" -> stamp(context, c, board, look, pictures[0], small)
            "film" -> film(context, c, board, look, pictures)
            "torn" -> torn(context, c, board, look, pictures[0])
            "pixel" -> pixel(c, board, pictures[0])
            "clock" -> clock(context, c, board, look, pictures[0])
            "shape" -> shape(c, board, look, pictures[0])
            else -> window(c, board, look, pictures[0])
        }
        return board.bitmap
    }

    private fun mix(a: Int, b: Int, t: Float) = ColorUtils.blendARGB(a, b, t)

    /** Paint that fills [box] with the photo. What doesn't fit is cut off, a little less at the top, where faces are. */
    private fun cover(photo: Bitmap, box: RectF) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        val s = max(box.width() / photo.width, box.height() / photo.height)
        shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(s, s)
                postTranslate(box.left + (box.width() - photo.width * s) / 2f, box.top + (box.height() - photo.height * s) * 0.4f)
            })
        }
    }

    private fun soft(alpha: Int, blur: Float) = fill(faint(BLACK, alpha)).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }

    // ── Shape ───────────────────────────────────────────────────────────────
    private fun shape(c: Canvas, board: Board, look: Look, photo: Bitmap) {
        val path = board.cardPath()
        val all = if (board.w == 300f && board.h == 300f) RectF(2f, 2f, 298f, 298f) else board.card
        c.drawPath(path, cover(photo, all))
        c.save(); c.clipPath(path)
        c.drawPath(path, fill(look.first).apply { style = Paint.Style.STROKE; strokeWidth = 20f })
        c.restore()
        // Smooths the outer edge that clipping leaves a little rough
        c.drawPath(path, fill(look.first).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f })
    }

    // ── Boat window ─────────────────────────────────────────────────────────
    private fun window(c: Canvas, board: Board, look: Look, photo: Bitmap) {
        // The wall is a mat of split bamboo, woven over and under
        c.save()
        c.clipPath(Path().apply { addRoundRect(board.card, 40f, 40f, Path.Direction.CW) })
        val cane = listOf(0xFFC79A5B, 0xFFB98848, 0xFFD3A96C).map { it.toInt() }
        c.drawColor(0xFF6E4A22.toInt())
        val u = 15f
        var row = 0; var y = 0f
        while (y < board.h) {
            var x = 0f; var col = 0
            while (x < board.w) {
                val along = ((row + col) / 2) % 2 == 0
                val color = cane[(row * 7 + col * 5) % 3]
                val r = if (along) RectF(x - 0.6f, y + 1f, x + u + 0.6f, y + u - 1f) else RectF(x + 1f, y - 0.6f, x + u - 1f, y + u + 0.6f)
                c.drawRect(r, Paint().apply {
                    shader = if (along) LinearGradient(0f, r.top, 0f, r.bottom, mix(color, WHITE, 0.22f), mix(color, BLACK, 0.24f), Shader.TileMode.CLAMP)
                    else LinearGradient(r.left, 0f, r.right, 0f, mix(color, WHITE, 0.12f), mix(color, BLACK, 0.34f), Shader.TileMode.CLAMP)
                })
                x += u; col++
            }
            y += u; row++
        }
        // Darker towards the corners: it is shady inside
        c.drawRect(board.card, Paint().apply {
            shader = RadialGradient(board.w / 2f, board.h / 2f, max(board.w, board.h) * 0.62f, 0x00000000, 0x8A1A0E04.toInt(), Shader.TileMode.CLAMP)
        })
        c.restore()

        // An arched opening, like the ones along the side of the boat
        val side = 34f
        val hole = RectF(side, 30f, board.w - side, board.h - 46f)
        fun arch(grow: Float) = Path().apply {
            val r = RectF(hole.left - grow, hole.top - grow, hole.right + grow, hole.bottom + grow)
            val rise = min(r.width() / 2f, r.height() * 0.62f)
            moveTo(r.left, r.bottom); lineTo(r.left, r.top + rise)
            arcTo(RectF(r.left, r.top, r.right, r.top + 2 * rise), 180f, 180f)
            lineTo(r.right, r.bottom); close()
        }
        c.save(); c.translate(0f, 4f); c.drawPath(arch(15f), soft(150, 8f)); c.restore()
        val wood = look.first
        for ((grow, shade) in listOf(14f to mix(wood, BLACK, 0.35f), 12f to wood, 7.5f to mix(wood, WHITE, 0.16f), 5f to mix(wood, BLACK, 0.12f), 1.5f to mix(wood, BLACK, 0.5f)))
            c.drawPath(arch(grow), fill(shade))
        c.drawPath(arch(0f), cover(photo, hole))
        // The frame throws its shade on the view
        c.save(); c.clipPath(arch(0f))
        c.drawPath(arch(3f), fill(faint(BLACK, 130)).apply { style = Paint.Style.STROKE; strokeWidth = 14f; maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL) })
        c.restore()
        // Brass nails along the arch
        val measure = android.graphics.PathMeasure(arch(8f), false)
        val base = hole.width() + 16f
        val n = ((measure.length - base) / 34f).roundToInt().coerceAtLeast(4)
        val at = FloatArray(2)
        for (i in 0..n) {
            measure.getPosTan((measure.length - base) * i / n, at, null)
            c.drawCircle(at[0], at[1], 2.6f, fill(0xFF5A3A10.toInt())); c.drawCircle(at[0] - 0.5f, at[1] - 0.6f, 1.9f, fill(0xFFE7BE5C.toInt()))
        }
        // The sill
        val sill = RectF(hole.left - 24f, hole.bottom, hole.right + 24f, hole.bottom + 20f)
        c.save(); c.translate(0f, 5f); c.drawRoundRect(sill, 5f, 5f, soft(150, 6f)); c.restore()
        c.drawRoundRect(sill, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, sill.top, 0f, sill.bottom, mix(wood, WHITE, 0.26f), mix(wood, BLACK, 0.3f), Shader.TileMode.CLAMP)
        })
        val grain = fill(faint(BLACK, 46)).apply { strokeWidth = 1.2f }
        for (k in 1..2) c.drawLine(sill.left + 12f * k, sill.top + 6f * k, sill.right - 20f * k, sill.top + 6f * k + 1f, grain)
    }

    // ── Stamp ───────────────────────────────────────────────────────────────
    private fun stamp(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap, small: Boolean) {
        val r = RectF(12f, 10f, board.w - 12f, board.h - 14f)
        val hole = 6.4f
        val across = (r.width() / 19f).roundToInt(); val down = (r.height() / 19f).roundToInt()
        val paper = Path().apply { addRect(r, Path.Direction.CW) }
        val holes = Path()
        for (i in 0..across) { val x = r.left + r.width() * i / across; holes.addCircle(x, r.top, hole, Path.Direction.CW); holes.addCircle(x, r.bottom, hole, Path.Direction.CW) }
        for (i in 1 until down) { val y = r.top + r.height() * i / down; holes.addCircle(r.left, y, hole, Path.Direction.CW); holes.addCircle(r.right, y, hole, Path.Direction.CW) }
        paper.op(holes, Path.Op.DIFFERENCE)
        c.save(); c.translate(1f, 4f); c.drawPath(paper, soft(120, 5f)); c.restore()
        c.drawPath(paper, fill(look.first))
        val ink = inkOn(look.first)
        val pad = 20f
        val foot = if (small) 0f else 34f
        val view = RectF(r.left + pad, r.top + pad, r.right - pad, r.bottom - pad - foot)
        c.drawRect(view, cover(photo, view))
        c.drawRect(view, fill(faint(ink, 60)).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f })
        if (small) return

        // The words, and today's date as the price
        val price = text(context, R.font.dmserif_display, 38f, ink, Paint.Align.RIGHT)
        val day = SimpleDateFormat("d", Locale.getDefault()).format(Now.date())
        val y = r.bottom - pad + 2f
        c.drawText(day, view.right, y, price)
        val name = text(context, R.font.dmserif_display, 24f, ink, Paint.Align.LEFT).apply { letterSpacing = 0.04f }
        val words = look.title.trim().ifEmpty { SimpleDateFormat("MMMM", Locale.getDefault()).format(Now.date()) }
        fitWidth(name, words, view.width() - price.measureText(day) - 14f)
        c.drawText(words, view.left, y - 3f, name)

        // The postmark, half on the photo
        c.save()
        c.clipPath(paper)
        val x = view.right - 34f; val top = view.top + 34f
        c.translate(x, top); c.rotate(-14f)
        val mark = fill(0xC2FFFFFF.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f }
        val under = Paint(mark).apply { color = 0x66000000; strokeWidth = 4.4f }
        val month = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Now.date()).uppercase(Locale.ENGLISH)
        val year = SimpleDateFormat("yyyy", Locale.ENGLISH).format(Now.date())
        for (p in listOf(under, mark)) {
            c.drawCircle(0f, 0f, 38f, p); c.drawCircle(0f, 0f, 31f, p)
            for (k in -2..2) c.drawPath(Path().apply {
                moveTo(-42f, k * 11f)
                var wx = -42f
                while (wx > -112f) { quadTo(wx - 5.8f, k * 11f - 6f, wx - 11.6f, k * 11f); quadTo(wx - 17.4f, k * 11f + 6f, wx - 23.2f, k * 11f); wx -= 23.2f }
            }, p)
            val t = text(context, R.font.anton, 17f, p.color, Paint.Align.CENTER).apply { if (p === under) { style = Paint.Style.FILL_AND_STROKE; strokeWidth = 2f } }
            c.drawText(month, 0f, -1f, t); c.drawText(year, 0f, 17f, t)
        }
        c.restore()
    }

    // ── Film ────────────────────────────────────────────────────────────────
    private fun film(context: Context, c: Canvas, board: Board, look: Look, photos: List<Bitmap>) {
        val across = board.w > board.h * 1.12f
        // Drawn as a strip that runs to the right, and turned for tall widgets
        val long = if (across) board.w else board.h
        val short = if (across) board.h else board.w
        c.save()
        if (!across) { c.translate(board.w, 0f); c.rotate(90f) }
        val strip = RectF(2f, 2f, long - 2f, short - 2f)
        val edge = short * 0.135f
        c.drawRoundRect(strip, 10f, 10f, fill(0xFF14110F.toInt()))
        val hole = edge * 0.46f
        val count = (long / (hole * 2.1f)).roundToInt()
        for (i in 0 until count) {
            val x = long * (i + 0.5f) / count
            for (y in listOf(edge * 0.56f, short - edge * 0.56f)) {
                val h = RectF(x - hole * 0.5f, y - hole * 0.42f, x + hole * 0.5f, y + hole * 0.42f)
                c.drawRoundRect(h, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
            }
        }
        // As many whole pictures as fit well, never more than three
        val room = long - 16f
        val n = (room / (short * 0.74f)).roundToInt().coerceIn(1, 3)
        val gap = 8f
        val w = (room - gap * (n - 1)) / n
        for (i in 0 until n) {
            val k = if (across) i else n - 1 - i        // turned strips read from the other end
            val box = RectF(8f + k * (w + gap), edge * 1.12f, 8f + k * (w + gap) + w, short - edge * 1.12f)
            c.save()
            c.clipPath(Path().apply { addRoundRect(box, 5f, 5f, Path.Direction.CW) })
            if (!across) {
                // Photos themselves stay upright
                c.translate(box.centerX(), box.centerY()); c.rotate(-90f)
                val up = RectF(-box.height() / 2f, -box.width() / 2f, box.height() / 2f, box.width() / 2f)
                c.drawRect(up, cover(photos[i], up))
            } else c.drawRect(box, cover(photos[i], box))
            c.restore()
            c.drawRoundRect(box, 5f, 5f, fill(0x33000000).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f })
            // The marks at the very edge
            val t = text(context, R.font.anton, edge * 0.26f, look.first, Paint.Align.LEFT).apply { letterSpacing = 0.1f }
            c.drawText("${i + 1}", box.left + 6f, edge * 0.27f, t)
            c.drawText("${i + 1}A", box.left + 6f, short - edge * 0.07f, t)
            c.drawText("NUMIO 400", box.centerX() - 10f, short - edge * 0.07f, t)
        }
        c.restore()
    }

    // ── Torn ────────────────────────────────────────────────────────────────
    private fun ragged(r: RectF, seed: Int, by: Float) = Path().apply {
        val rnd = Random(seed)
        var first = true
        fun go(x: Float, y: Float) { if (first) moveTo(x, y) else lineTo(x, y); first = false }
        fun edge(x0: Float, y0: Float, x1: Float, y1: Float) {
            val n = (max(kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0)) / 6f).roundToInt()
            var drift = 0f
            for (i in 0 until n) {
                drift = (drift + (rnd.nextFloat() - 0.5f) * by).coerceIn(-by, by)
                val t = i / n.toFloat(); val out = drift + (rnd.nextFloat() - 0.5f) * by * 0.5f
                if (y0 == y1) go(x0 + (x1 - x0) * t, y0 + out) else go(x0 + out, y0 + (y1 - y0) * t)
            }
        }
        edge(r.left, r.top, r.right, r.top); edge(r.right, r.top, r.right, r.bottom)
        edge(r.right, r.bottom, r.left, r.bottom); edge(r.left, r.bottom, r.left, r.top)
        close()
    }

    private fun torn(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap) {
        val named = look.title.isNotBlank()
        c.save()
        c.rotate(-2.2f, board.w / 2f, board.h / 2f)
        val sheet = RectF(20f, 24f, board.w - 20f, board.h - 20f)
        val paper = ragged(sheet, 5, 6f)
        c.save(); c.translate(2f, 6f); c.drawPath(paper, soft(130, 7f)); c.restore()
        c.drawPath(paper, fill(0xFFFBF6E9.toInt()))
        val view = RectF(sheet.left + 13f, sheet.top + 13f, sheet.right - 13f, sheet.bottom - if (named) 52f else 14f)
        c.drawPath(ragged(view, 9, 5f), cover(photo, view))

        // Drawn on with a marker
        val pen = fill(look.first).apply { style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        val dark = Paint(pen).apply { color = 0x55000000; strokeWidth = 7f }
        val heart = Path().apply {
            val x = view.right - 34f; val y = view.top + 40f
            moveTo(x, y + 20f); cubicTo(x - 34f, y - 2f, x - 18f, y - 27f, x, y - 8f); cubicTo(x + 19f, y - 28f, x + 33f, y - 1f, x - 1f, y + 21f)
        }
        val rays = Path().apply {
            for (k in 0..2) { val a = PI.toFloat() * (1.12f + k * 0.13f); val x = view.left + 46f; val y = view.bottom - 12f - k * 4f
                moveTo(x + 18f * cos(a) - 6f, y + 18f * sin(a) + 2f - k * 9f); lineTo(x + 38f * cos(a) - 6f, y + 38f * sin(a) + 2f - k * 9f) }
        }
        for (p in listOf(dark, pen)) { c.drawPath(heart, p); c.drawPath(rays, p) }
        if (named) {
            val p = text(context, R.font.kalam_bold, 34f, INK, Paint.Align.CENTER)
            fitWidth(p, look.title.trim(), view.width() - 20f)
            c.drawText(look.title.trim(), view.centerX(), sheet.bottom - 17f, p)
        }
        // Tape over two corners
        for ((x, y, turn) in listOf(Triple(sheet.left + 16f, sheet.top + 10f, -42f), Triple(sheet.right - 18f, sheet.top + 8f, 38f))) {
            c.save(); c.translate(x, y); c.rotate(turn)
            c.drawPath(ragged(RectF(-36f, -11f, 36f, 11f), 3, 1.4f), fill(faint(mix(look.first, 0xFFFFF6DA.toInt(), 0.62f), 205)).apply { setShadowLayer(2f, 0f, 1f, 0x40000000) })
            c.restore()
        }
        c.restore()
    }

    // ── Pixel ───────────────────────────────────────────────────────────────
    /** Order in which dots of a 4 × 4 square switch to the next colour */
    private val DITHER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    private fun pixel(c: Canvas, board: Board, photo: Bitmap) {
        val cell = 5f
        val nw = (board.w / cell).roundToInt(); val nh = (board.h / cell).roundToInt()
        // Shrink in steps, so every pixel is a true average of its part of the photo
        val s = max(nw.toFloat() / photo.width, nh.toFloat() / photo.height)
        val cw = (nw / s).roundToInt().coerceAtMost(photo.width); val ch = (nh / s).roundToInt().coerceAtMost(photo.height)
        var tiny = Bitmap.createBitmap(photo, (photo.width - cw) / 2, ((photo.height - ch) * 0.4f).toInt(), cw, ch)
        while (tiny.width > nw * 2 && tiny.height > nh * 2) tiny = Bitmap.createScaledBitmap(tiny, tiny.width / 2, tiny.height / 2, true)
        tiny = Bitmap.createScaledBitmap(tiny, nw, nh, true)
        val px = IntArray(nw * nh)
        tiny.getPixels(px, 0, nw, 0, 0, nw, nh)
        val levels = 5
        fun step(v: Int, d: Float): Int {
            val lively = ((v - 128) * 1.16f + 128).coerceIn(0f, 255f) / 255f * levels
            return ((lively + d).toInt().coerceIn(0, levels) * 255f / levels).roundToInt()
        }
        val corner = 7
        for (y in 0 until nh) for (x in 0 until nw) {
            // Corners cut in steps
            val dx = min(x, nw - 1 - x); val dy = min(y, nh - 1 - y)
            val out = dx < corner && dy < corner && (corner - dx - 0.5f) * (corner - dx - 0.5f) + (corner - dy - 0.5f) * (corner - dy - 0.5f) > corner * corner
            val i = y * nw + x
            val d = 0.12f + DITHER[(y % 4) * 4 + x % 4] / 16f * 0.8f
            val p = px[i]
            px[i] = if (out) 0 else BLACK or (step(p shr 16 and 255, d) shl 16) or (step(p shr 8 and 255, d) shl 8) or step(p and 255, d)
        }
        val done = Bitmap.createBitmap(px, nw, nh, Bitmap.Config.ARGB_8888)
        c.drawBitmap(done, Rect(0, 0, nw, nh), RectF(0f, 0f, board.w, board.h), Paint().apply { isFilterBitmap = false; isAntiAlias = false })
    }

    // ── Photo clock ─────────────────────────────────────────────────────────
    private fun clock(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap) {
        if (look.card) { board.drawCard(fill(look.backPaint)); board.fitInside(round = false) }
        val hour = SimpleDateFormat(if (look.is24(context)) "HH" else "hh", Locale.ENGLISH).format(Now.date())
        val minute = SimpleDateFormat("mm", Locale.ENGLISH).format(Now.date())
        val pad = if (look.card) 22f else 6f
        val w = board.w - 2 * pad; val h = board.h - 2 * pad; val gap = 9f
        val rows = if (board.wide) listOf("$hour:$minute") else listOf(hour, minute)
        val tall = (h - gap * (rows.size - 1)) / rows.size
        val photoPaint = cover(photo, RectF(pad, pad, board.w - pad, board.h - pad))
        val p = text(context, R.font.anton, 100f, WHITE, Paint.Align.LEFT)
        rows.forEachIndexed { i, s ->
            val path = Path(); p.getTextPath(s, 0, s.length, 0f, 0f, path)
            val b = RectF(); path.computeBounds(b, true)
            // The number 1 is narrow: don't stretch it out of shape
            val sy = tall / b.height(); val sx = min(w / b.width(), sy * 1.55f)
            path.transform(Matrix().apply {
                postTranslate(-b.centerX(), -b.top); postScale(sx, sy)
                postTranslate(board.w / 2f, pad + i * (tall + gap))
            })
            if (look.needsShadow) { c.save(); c.translate(1f, 3f); c.drawPath(path, soft(140, 4f)); c.restore() }
            c.drawPath(path, photoPaint)
            // A thin light edge keeps the digits readable where the photo is dark
            c.drawPath(path, fill(faint(if (look.card) inkOn(look.back) else WHITE, 130)).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f })
        }
    }

    /** Shown until photos are chosen: a small painted river, at three times of the day. */
    private object Scene {
        private val made = arrayOfNulls<Bitmap>(3)

        @Synchronized
        fun draw(i: Int): Bitmap = made[i % 3] ?: paint(i % 3).also { made[i % 3] = it }

        private fun paint(i: Int): Bitmap {
            val sky = listOf(listOf(0xFF3B2A6B, 0xFFE8605A, 0xFFFFC76B), listOf(0xFF0B1430, 0xFF1D3566, 0xFF4F77A8), listOf(0xFF6EC3E8, 0xFFBDE7F0, 0xFFFFF1C9))[i].map { it.toInt() }
            val far = listOf(0xFF7A3358, 0xFF152A4E, 0xFF5FA08C)[i].toInt()
            val near = listOf(0xFF24122E, 0xFF060D1E, 0xFF1F4D3A)[i].toInt()
            val light = listOf(0xFFFFF0B8, 0xFFF1F4FF, 0xFFFFFFFF)[i].toInt()
            val b = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawRect(0f, 0f, 600f, 390f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, 390f, sky.toIntArray(), null, Shader.TileMode.CLAMP) })
            c.drawRect(0f, 390f, 600f, 600f, Paint().apply { shader = LinearGradient(0f, 390f, 0f, 600f, mix(sky[2], far, 0.25f), mix(sky[0], near, 0.3f), Shader.TileMode.CLAMP) })
            val sx = 380f; val sy = listOf(318f, 150f, 130f)[i]
            c.drawCircle(sx, sy, 120f, Paint().apply { shader = RadialGradient(sx, sy, 120f, faint(light, 130), faint(light, 0), Shader.TileMode.CLAMP) })
            c.drawCircle(sx, sy, 44f, fill(light))
            c.drawPath(Path().apply { moveTo(0f, 392f); lineTo(0f, 330f); quadTo(120f, 280f, 250f, 340f); quadTo(400f, 385f, 600f, 325f); lineTo(600f, 392f); close() }, fill(far))
            val rnd = Random(i)
            val glint = fill(faint(light, 150))
            repeat(26) { val y = 402f + rnd.nextFloat() * 180f; val w = 14f + rnd.nextFloat() * 50f * (y - 380f) / 200f + 8f
                val x = sx + (rnd.nextFloat() - 0.5f) * (60f + (y - 390f) * 0.9f); c.drawRoundRect(RectF(x - w / 2f, y, x + w / 2f, y + 4f), 2f, 2f, glint) }
            // A boat with a round roof
            c.drawPath(Path().apply { moveTo(300f, 452f); quadTo(410f, 486f, 540f, 446f); quadTo(500f, 498f, 420f, 498f); quadTo(340f, 498f, 300f, 452f); close() }, fill(near))
            c.drawPath(Path().apply { moveTo(345f, 466f); quadTo(352f, 420f, 420f, 418f); quadTo(488f, 420f, 496f, 464f); close() }, fill(mix(near, far, 0.3f)))
            for (k in 0..2) c.drawRoundRect(RectF(378f + k * 32f, 438f, 396f + k * 32f, 456f), 4f, 4f, fill(if (i == 2) mix(near, WHITE, 0.4f) else 0xFFFFC21A.toInt()))
            // A palm leaning over the water
            c.drawPath(Path().apply { moveTo(40f, 600f); quadTo(90f, 400f, 168f, 218f); lineTo(182f, 222f); quadTo(122f, 400f, 88f, 600f); close() }, fill(near))
            for (a in listOf(-168f, -140f, -108f, -74f, -40f, -12f, 14f, 166f)) {
                val t = a * PI.toFloat() / 180f; val ex = 175f + 138f * cos(t); val ey = 220f + 92f * sin(t) + 46f
                val mx = 175f + 82f * cos(t); val my = 220f + 98f * sin(t) - 22f
                c.drawPath(Path().apply { moveTo(175f, 214f); quadTo(mx, my, ex, ey); quadTo(mx, my + 30f, 175f, 230f); close() }, fill(near))
            }
            return b
        }
    }
}
