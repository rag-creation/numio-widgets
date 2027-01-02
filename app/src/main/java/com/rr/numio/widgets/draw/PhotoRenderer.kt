package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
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
 *  - Stamp: with a postmark of today
 *  - Film: a strip of three
 *  - Torn: ripped out and taped
 *  - Pixel: turned into pixel art
 *  - Photo clock: the photo shows through the time
 *  - Shape: a circle, flower or leaf
 */
object PhotoRenderer {

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    /** Which example photo suits which frame */
    private val EXAMPLES = mapOf("stamp" to People.BUN, "clock" to People.NEAR, "shape" to People.CAP, "pixel" to People.CAP)

    fun render(context: Context, width: Int, height: Int, look: Look, small: Boolean = false): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        val pixels = max(board.bitmap.width, board.bitmap.height)
        val film = look.style == "film"
        val behind = look.style == "clock" && look.layout == "behind"
        val alone = look.style == "clock" && look.layout == "depth"
        val names = Photos.now(look, if (film) 3 else 1)
        val pictures = List(if (film) 3 else 1) { i -> names.getOrNull(i)?.let { Photos.load(context, it, pixels / if (film) 2 else 1)?.let { b -> if (behind || (alone && Photos.isCutOut(it))) b else Photos.onWhite(b) } } 
            ?: if (behind) People.cutOut(look.card && ColorUtils.calculateLuminance(look.back) < 0.2)
            else People.picture(if (look.style == "clock" && look.layout == "depth") People.FRONT else (EXAMPLES[look.style] ?: People.CURLS) + i) }
        when (look.style) {
            "stamp" -> stamp(context, c, board, look, pictures[0], small)
            "film" -> film(context, c, board, look, pictures)
            "torn" -> torn(context, c, board, look, pictures[0])
            "pixel" -> pixel(c, board, pictures[0])
            "clock" -> clock(context, c, board, look, pictures[0])
            else -> shape(c, board, look, pictures[0])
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
        // As round as the phone cuts it anyway, so nothing is lost at the corners
        c.drawRoundRect(strip, Board.CORNER, Board.CORNER, fill(0xFF14110F.toInt()))
        val hole = edge * 0.46f
        val from = Board.CORNER * 0.62f
        val count = ((long - 2 * from) / (hole * 2.1f)).roundToInt()
        for (i in 0 until count) {
            val x = from + (long - 2 * from) * (i + 0.5f) / count
            for (y in listOf(edge * 0.66f, short - edge * 0.66f)) {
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
            val box = RectF(8f + i * (w + gap), edge * 1.12f, 8f + i * (w + gap) + w, short - edge * 1.12f)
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
            val t = text(context, R.font.anton, edge * 0.27f, look.first, Paint.Align.LEFT).apply { letterSpacing = 0.1f }
            val x = max(box.left + 8f, Board.CORNER)
            c.drawText("${i + 1}", x, edge * 0.36f, t)
            c.drawText("${i + 1}A", x, short - edge * 0.13f, t)
            c.drawText("NUMIO 400", box.centerX(), short - edge * 0.13f, t)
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
        val levels = 7
        // Only the brightness goes in steps. Stepping red, green and blue apart puts coloured specks on greys.
        fun step(color: Int, d: Float): Int {
            val r = color shr 16 and 255; val g = color shr 8 and 255; val b = color and 255
            val grey = 0.3f * r + 0.59f * g + 0.11f * b
            val lively = ((grey - 128f) * 1.16f + 128f).coerceIn(0f, 255f) / 255f * levels
            val k = (lively + d).toInt().coerceIn(0, levels) * 255f / levels / grey.coerceAtLeast(1f)
            fun part(v: Int) = (v * k).roundToInt().coerceIn(0, 255)
            return BLACK or (part(r) shl 16) or (part(g) shl 8) or part(b)
        }
        val corner = 7
        for (y in 0 until nh) for (x in 0 until nw) {
            // Corners cut in steps
            val dx = min(x, nw - 1 - x); val dy = min(y, nh - 1 - y)
            val out = dx < corner && dy < corner && (corner - dx - 0.5f) * (corner - dx - 0.5f) + (corner - dy - 0.5f) * (corner - dy - 0.5f) > corner * corner
            val i = y * nw + x
            val d = 0.12f + DITHER[(y % 4) * 4 + x % 4] / 16f * 0.8f
            px[i] = if (out) 0 else step(px[i], d)
        }
        val done = Bitmap.createBitmap(px, nw, nh, Bitmap.Config.ARGB_8888)
        c.drawBitmap(done, Rect(0, 0, nw, nh), RectF(0f, 0f, board.w, board.h), Paint().apply { isFilterBitmap = false; isAntiAlias = false })
    }

    // ── Photo clock ─────────────────────────────────────────────────────────
    val CLOCKS = listOf("stacked" to R.string.photo_clock_stacked, "depth" to R.string.photo_clock_depth, "behind" to R.string.photo_clock_behind, "duo" to R.string.photo_clock_duo, "cut" to R.string.photo_clock_cut, "tiles" to R.string.photo_clock_tiles, "dial" to R.string.photo_clock_dial)

    val FONTS = listOf(
        "tube" to R.string.font_tube, "slim" to R.string.font_slim, "frame" to R.string.font_frame, "inline" to R.string.font_inline, "hollow" to R.string.font_hollow,
        "soft" to R.string.font_soft, "bodoni" to R.string.font_bodoni, "deco" to R.string.font_deco, "retro" to R.string.font_retro, "lines" to R.string.font_lines,
        "tall" to R.string.font_tall, "serif" to R.string.font_serif, "round" to R.string.font_round, "plain" to R.string.font_plain, "wide" to R.string.font_wide,
        "block" to R.string.font_block, "joti" to R.string.font_joti, "pirata" to R.string.font_pirata, "choko" to R.string.font_choko, "marker" to R.string.font_marker
    )

    /** Fonts that can be any height */
    val GROWING = listOf("tube", "slim", "frame", "inline", "hollow")

    val PATTERNS = listOf(
        "plain" to R.string.photo_look_plain, "two" to R.string.photo_look_two, "blinds" to R.string.photo_look_blinds
    )

    /** The font of a clock, and how far its digits may be stretched before they look wrong. */
    private fun face(font: String): Pair<Int, Float> = when (font) {
        "serif" -> R.font.dmserif_display to 1.2f
        "round" -> R.font.baloo2_extrabold to 1.15f
        "plain" -> R.font.inter_tight to 1.15f
        "wide" -> R.font.rubik_mono_one to 1f
        "block" -> R.font.bungee to 1.1f
        "joti" -> R.font.joti_one to 1.15f
        "pirata" -> R.font.pirata_one to 1.15f
        "choko" -> R.font.chokokutai to 1.15f
        "soft" -> R.font.unbounded_digits to 1.1f
        "bodoni" -> R.font.bodoni_digits to 1.15f
        "deco" -> R.font.limelight_digits to 1.15f
        "retro" -> R.font.righteous_digits to 1.15f
        "lines" -> R.font.monoton_digits to 1.1f
        "marker" -> R.font.permanent_marker to 1.1f
        else -> R.font.anton to 1.55f
    }

    /** A tile of [shape], repeated inside whatever is painted with it. [size] is its side in board units. */
    private fun repeated(size: Float, color: Int, shape: (Canvas, Paint) -> Unit) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        val tile = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        shape(Canvas(tile), fill(color))
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(Matrix().apply { setScale(size / 96f, size / 96f) }) }
    }

    /** Fills [path] with the photo, in the chosen pattern. */
    private fun fillWithPhoto(c: Canvas, path: Path, picture: Paint, look: Look) {
        val color = look.first
        when (look.pattern) {
            "two" -> c.drawPath(path, Paint(picture).apply {
                // Dark parts become ink, light parts the colour
                val r = (color shr 16 and 255) / 255f; val g = (color shr 8 and 255) / 255f; val b = (color and 255) / 255f
                fun row(light: Float, dark: Float) = floatArrayOf(0.3f * (light - dark), 0.59f * (light - dark), 0.11f * (light - dark), 0f, dark * 255f)
                colorFilter = ColorMatrixColorFilter(ColorMatrix(row(r, 0.08f) + row(g, 0.07f) + row(b, 0.1f) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
            })
            "blinds" -> {
                c.saveLayer(null, null)
                c.drawPath(path, picture)
                c.drawPath(path, repeated(13f, BLACK) { t, p -> t.drawRect(0f, 0f, 96f, 25f, p) }.apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
                c.restore()
            }
            else -> c.drawPath(path, picture)
        }
    }

    /** The rows of digits as outlines, as big as fits in [box] and centred in it. */
    private fun digits(context: Context, rows: List<String>, box: RectF, name: String): List<Path> {
        TubeDigits.style(name)?.let { return tubes(rows, box, it) }
        val (font, most) = face(name)
        val p = text(context, font, 100f, WHITE, Paint.Align.LEFT)
        val gap = 9f
        val tall = (box.height() - gap * (rows.size - 1)) / rows.size
        val made = rows.map { s ->
            val path = Path(); p.getTextPath(s, 0, s.length, 0f, 0f, path)
            val b = RectF(); path.computeBounds(b, true)
            var sy = tall / b.height()
            // The number 1 is narrow: don't stretch it out of shape
            val sx = min(box.width() / b.width(), sy * most)
            sy = min(sy, sx * most)
            path.transform(Matrix().apply { postTranslate(-b.centerX(), -b.top); postScale(sx, sy) })
            path to b.height() * sy
        }
        var y = box.centerY() - (made.sumOf { it.second.toDouble() }.toFloat() + gap * (rows.size - 1)) / 2f
        return made.map { (path, h) -> path.offset(box.centerX(), y); y += h + gap; path }
    }

    /** The same for digits that are drawn, not typed. They are fitted by changing their height alone. */
    private fun tubes(rows: List<String>, box: RectF, style: TubeDigits.Style): List<Path> {
        val gap = 14f
        val room = (box.height() - gap * (rows.size - 1)) / rows.size
        // All rows get the same line, the widest one decides
        val units = rows.maxOf { tubeUnits(it, style) }
        val unit = min(box.width() / units, room / (1.75f + style.thick))
        val h = min(room, unit * (2.7f + style.thick))
        var y = box.centerY() - (h * rows.size + gap * (rows.size - 1)) / 2f
        return rows.map { s -> tubeRow(s, box.centerX(), y, unit, style) { h }.also { y += h + gap } }
    }

    private fun tubeUnits(s: String, style: TubeDigits.Style) = s.sumOf { TubeDigits.wide(it, style).toDouble() }.toFloat() + TubeDigits.gap(style) * (s.length - 1)

    /** One row centred on [cx]; [height] gives each character its own, from its left and right side. */
    private fun tubeRow(s: String, cx: Float, y: Float, unit: Float, style: TubeDigits.Style, height: (ClosedFloatingPointRange<Float>) -> Float): Path {
        // The holes in 6 and 9 stay open
        val all = Path().apply { fillType = Path.FillType.EVEN_ODD }
        var x = cx - tubeUnits(s, style) * unit / 2f
        for (ch in s) {
            val w = TubeDigits.wide(ch, style) * unit
            all.addPath(TubeDigits.outline(ch, unit, height(x..x + w), style), x, y)
            x += w + TubeDigits.gap(style) * unit
        }
        return all
    }

    private fun clock(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap) {
        val hour = SimpleDateFormat(if (look.is24(context)) "HH" else "hh", Locale.ENGLISH).format(Now.date())
        val minute = SimpleDateFormat("mm", Locale.ENGLISH).format(Now.date())
        when (look.layout) {
            "cut" -> return cut(context, c, board, look, photo, hour, minute)
            "tiles" -> return tiles(context, c, board, look, photo, hour + minute)
            "dial" -> return dial(c, board, look, photo)
            "depth" -> return if (photo.hasAlpha() && Photos.now(look).firstOrNull()?.let { Photos.isCutOut(it) } == true) {
                // Someone cut out already stands in front, and there is no background to keep
                val set = standing(photo, board)
                depth(context, c, board, look.copy(scene = false), set, hour, minute, set)
            } else depth(context, c, board, look, photo, hour, minute, null)
            "behind" -> return behind(context, c, board, look, photo, "$hour:$minute")
        }
        if (look.card) { board.drawCard(fill(look.backPaint)); board.fitInside(round = false) }
        val pad = if (look.card) 22f else 6f
        val box = RectF(pad, pad, board.w - pad, board.h - pad)
        val duo = look.layout == "duo"
        val across = board.wide && !duo
        val paths = if (board.wide && duo) {
            // Hours on the left, minutes on the right
            val mid = board.w / 2f
            digits(context, listOf(hour), RectF(box.left, box.top, mid - 8f, box.bottom), look.font) +
                digits(context, listOf(minute), RectF(mid + 8f, box.top, box.right, box.bottom), look.font)
        } else digits(context, if (across) listOf("$hour:$minute") else listOf(hour, minute), box, look.font)
        // Half photo: the photo belongs to the hours alone
        val area = if (duo) RectF().also { paths[0].computeBounds(it, true) } else box
        val picture = cover(photo, area)
        val edge = if (look.card) inkOn(look.back) else WHITE
        paths.forEachIndexed { i, path ->
            if (look.needsShadow) { c.save(); c.translate(1f, 3f); c.drawPath(path, soft(140, 4f)); c.restore() }
            if (duo && i == 1) c.drawPath(path, fill(if (look.card) seenOn(look.first, look.back) else look.first))
            else {
                fillWithPhoto(c, path, picture, look)
                // A thin light edge keeps the digits readable where the photo is dark
                c.drawPath(path, fill(faint(edge, 130)).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f })
            }
        }
    }

    /** The whole photo, with the time cut out of it: the wallpaper shows through the digits. */
    private fun cut(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap, hour: String, minute: String) {
        c.drawRoundRect(board.card, Board.CORNER, Board.CORNER, cover(photo, board.card))
        val box = RectF(26f, 26f, board.w - 26f, board.h - 26f)
        val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        for (path in digits(context, if (board.wide) listOf("$hour:$minute") else listOf(hour, minute), box, look.font)) {
            c.drawPath(path, hole)
            c.drawPath(path, fill(0x8CFFFFFF.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f })
        }
    }

    /** The clock inside the photo: behind what was rubbed in, and in front of everything else. */
    private fun depth(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap, hour: String, minute: String, cutOut: Bitmap?) {
        val name = Photos.now(look).firstOrNull()
        val mask = cutOut ?: if (name == null) People.front() else look.fronts[name]?.let { Photos.load(context, it, 700) }
        val front = mask?.takeIf { it.hasAlpha() }
        val all = board.card
        c.saveLayer(null, null)
        if (look.scene) c.drawRect(all, cover(photo, all))

        val w = (board.w - 28f) * look.size
        val left = (board.w - w) / 2f
        val color = fill(look.first).apply { if (!look.scene) setShadowLayer(4f, 1f, 2f, SHADOW) }
        val date = if (look.dated) text(context, R.font.inter_tight, (w * 0.088f).coerceIn(13f, 34f), look.first, Paint.Align.CENTER) else null
        val head = if (date != null) date.textSize * 1.25f else 0f
        val room = board.h - 40f - head
        val stacked = look.twoRows && !board.wide
        val rows = if (stacked) listOf(hour, minute) else listOf("$hour:$minute")
        val most = if (stacked) room * 0.9f * look.size else room * if (board.wide) 0.86f else 0.5f
        val tube = TubeDigits.style(look.font)
        val paths = digits(context, rows, RectF(left, 0f, left + w, most), look.font).toMutableList()
        val b = RectF(); val one = RectF()
        paths.forEachIndexed { i, p -> p.computeBounds(one, true); if (i == 0) b.set(one) else b.union(one) }
        val top = 20f + head + (room - b.height()).coerceAtLeast(0f) * look.place
        if (tube != null && look.long && front != null && !stacked) {
            // Each digit grows down until it meets what stands in front, or stays behind it
            val unit = b.width() / tubeUnits(rows[0], tube); val base = b.height()
            val space = Space(front, board, all)
            val floor = min(board.h - 22f, top + base * 2.4f)
            var k = 0
            paths[0] = tubeRow(rows[0], board.w / 2f, top, unit, tube) { x ->
                if (rows[0][k++] == ':') base
                else (space.free(x, top + base * 0.3f) - 12f - top).let { if (it < base) base else min(it, floor - top) }
            }
        } else paths.forEach { it.offset(0f, top - b.top) }
        paths.forEach { c.drawPath(it, color) }
        // Written last if there is no free place for it at all, so it can always be read
        var onTop: (() -> Unit)? = null
        if (date != null) {
            if (!look.scene) date.setShadowLayer(4f, 1f, 2f, SHADOW)
            fun day(skeleton: String) = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton), Locale.getDefault()).format(Now.date())
            fitWidth(date, day("EEEdMMMM"), w)
            val y = top - date.textSize * 0.42f
            val free = front?.let { Space(it, board, all).gaps(y - date.textSize, y + date.textSize * 0.25f, left, left + w) } ?: listOf(left..left + w)
            // Over the middle of the clock, or in the widest free place. A shorter date if the long one doesn't fit.
            val place = listOf("EEEdMMMM", "EEEdMMM", "EEEd").firstNotNullOfOrNull { skeleton ->
                val words = day(skeleton); val half = date.measureText(words) / 2f + 4f
                val middle = board.w / 2f
                if (free.any { it.start <= middle - half && it.endInclusive >= middle + half }) words to middle
                else free.filter { it.endInclusive - it.start >= half * 2f }.maxByOrNull { it.endInclusive - it.start }?.let {
                    words to when {
                        it.start <= left -> left + half
                        it.endInclusive >= left + w -> left + w - half
                        else -> (it.start + it.endInclusive) / 2f
                    }
                }
            }
            if (place != null) c.drawText(place.first, place.second, y, date)
            else onTop = {
                date.setShadowLayer(4f, 1f, 2f, SHADOW)
                c.drawText(day("EEEdMMMM"), board.w / 2f, y, date)
            }
        }

        if (front != null) {
            // First the soft edge in the colours of the thing itself, then the photo where it is certain.
            // So nothing of the old background is left around hair.
            c.drawRect(all, cover(front, all))
            c.saveLayer(null, null)
            c.drawRect(all, cover(photo, all))
            c.saveLayer(null, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
            c.drawRect(all, cover(front, all).apply {
                colorFilter = ColorMatrixColorFilter(floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 3f, -510f))
            })
            c.restore()
            c.restore()
        }
        onTop?.invoke()
        // Rounded at the very end, so every edge is smooth
        if (look.scene || front == null) c.drawPath(Path().apply { fillType = Path.FillType.INVERSE_WINDING; addRoundRect(all, Board.CORNER, Board.CORNER, Path.Direction.CW) },
            Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        c.restore()
    }

    /** A cut-out on a see-through picture as big as the board, standing at the bottom with room for the clock above. */
    private fun standing(photo: Bitmap, board: Board): Bitmap {
        val all = board.card
        val k = min(board.bitmap.width, board.bitmap.height) / min(board.w, board.h)
        val out = Bitmap.createBitmap((all.width() * k).roundToInt(), (all.height() * k).roundToInt(), Bitmap.Config.ARGB_8888)
        val s = min(out.height * (if (board.wide) 0.84f else 0.72f) / photo.height, out.width * 0.94f / photo.width)
        val w = photo.width * s; val h = photo.height * s
        Canvas(out).drawBitmap(photo, null, RectF((out.width - w) / 2f, out.height - h, (out.width + w) / 2f, out.height.toFloat()),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Where the thing in front is on the board, one step per unit. */
    private class Space(front: Bitmap, private val board: Board, all: RectF) {
        private val w = board.w.toInt(); private val h = board.h.toInt()
        private val px = IntArray(w * h).also { px ->
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(b).drawRect(all, cover(front, all))
            b.getPixels(px, 0, w, 0, 0, w, h)
        }

        /** How far down it is free between these sides, looking from [from]. */
        fun free(x: ClosedFloatingPointRange<Float>, from: Float): Float {
            val a = x.start.toInt().coerceIn(0, w - 1); val b = x.endInclusive.toInt().coerceIn(0, w - 1)
            for (y in from.toInt().coerceIn(0, h - 1) until h) for (i in a..b) if (px[y * w + i] ushr 24 > 110) return y.toFloat()
            return h.toFloat()
        }

        /** The free places between these heights and sides, a little away from the thing in front. */
        fun gaps(top: Float, bottom: Float, left: Float, right: Float): List<ClosedFloatingPointRange<Float>> {
            val rows = top.toInt().coerceIn(0, h - 1)..bottom.toInt().coerceIn(0, h - 1)
            val gaps = mutableListOf<ClosedFloatingPointRange<Float>>()
            var start = left; var x = left.toInt().coerceAtLeast(0)
            val end = right.toInt().coerceAtMost(w - 1)
            while (x <= end) {
                if (rows.any { px[it * w + x] ushr 24 > 60 }) {
                    if (x - AWAY > start) gaps += start..x - AWAY
                    start = x + AWAY
                }
                x++
            }
            if (right > start) gaps += start..right
            return gaps
        }
    }

    private const val AWAY = 5f

    /** The time at the back, and the photo standing in front of it. Best with a person cut out of the background. */
    private fun behind(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap, time: String) {
        c.save()
        if (look.card) { board.drawCard(fill(look.backPaint)); c.clipPath(board.cardPath()) }
        val pad = if (look.card) 24f else 6f
        val box = RectF(pad, pad, board.w - pad, pad + (board.h - 2 * pad) * if (board.wide) 0.74f else 0.55f)
        val digits = digits(context, listOf(time), box, look.font)[0]
        val b = RectF().also { digits.computeBounds(it, true) }
        digits.offset(0f, box.top - b.top); b.offset(0f, box.top - b.top)
        if (look.needsShadow) { c.save(); c.translate(1f, 3f); c.drawPath(digits, soft(120, 4f)); c.restore() }
        c.drawPath(digits, fill(if (look.card) seenOn(look.first, look.back) else look.first))

        // Tall enough to cover the lower part of the digits, but never so much that they can't be read
        val floor = if (look.card) board.h else board.h - 2f
        // On wide ones a cut-out stands over the colon, so it can be bigger
        val top = b.bottom - b.height() * if (board.wide && photo.hasAlpha()) 0.88f else 0.42f
        val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (photo.hasAlpha()) {
            val s = min((floor - top) / photo.height, board.w * 0.94f / photo.width)
            val w = photo.width * s; val h = photo.height * s
            val at = RectF(board.w / 2f - w / 2f, floor - h, board.w / 2f + w / 2f, floor)
            // A soft shade on the digits, so the photo really stands in front
            val small = Bitmap.createScaledBitmap(photo, (w / 3f).roundToInt().coerceAtLeast(1), (h / 3f).roundToInt().coerceAtLeast(1), true)
            val shade = Bitmap.createBitmap(small.width + 16, small.height + 16, Bitmap.Config.ARGB_8888)
            Canvas(shade).drawBitmap(small.extractAlpha(), 8f, 8f, soft(150, 3.5f))
            c.save(); c.clipPath(digits)
            c.drawBitmap(shade, null, RectF(at.left - 24f, at.top - 22f, at.right + 24f, at.bottom + 26f), smooth)
            c.restore()
            c.drawBitmap(photo, null, at, smooth)
        } else {
            val side = if (board.wide) board.w * 0.31f else board.w * 0.15f
            val at = RectF(side, top, board.w - side, floor - if (look.card) pad else 4f)
            c.save(); c.translate(0f, 4f); c.drawRoundRect(at, 24f, 24f, soft(130, 7f)); c.restore()
            c.drawRoundRect(at, 24f, 24f, cover(photo, at))
        }
        c.restore()
    }

    /** Four tiles: a digit on the photo, or the photo in a digit, taking turns. */
    private fun tiles(context: Context, c: Canvas, board: Board, look: Look, photo: Bitmap, time: String) {
        val columns = if (board.wide) 4 else 2; val rows = 4 / columns
        val gap = 9f
        val w = (board.w - 4f - gap * (columns - 1)) / columns; val h = (board.h - 4f - gap * (rows - 1)) / rows
        val picture = cover(photo, board.card)
        for (i in 0..3) {
            val col = i % columns; val row = i / columns
            val tile = RectF(2f + col * (w + gap), 2f + row * (h + gap), 2f + col * (w + gap) + w, 2f + row * (h + gap) + h)
            val onPhoto = (col + row) % 2 == 0
            c.drawRoundRect(tile, 30f, 30f, if (onPhoto) picture else fill(look.first))
            val inside = RectF(tile).apply { inset(w * 0.2f, h * 0.15f) }
            val digit = digits(context, listOf(time[i].toString()), inside, look.font)[0]
            if (onPhoto) {
                c.save(); c.translate(0f, 2f); c.drawPath(digit, soft(110, 5f)); c.restore()
                c.drawPath(digit, fill(Look.CREAM))
            } else c.drawPath(digit, picture)
        }
    }

    /** A round photo with hands. */
    private fun dial(c: Canvas, board: Board, look: Look, photo: Bitmap) {
        val x = board.w / 2f; val y = board.h / 2f; val r = 147f
        c.drawCircle(x, y, r, cover(photo, RectF(x - r, y - r, x + r, y + r)))
        c.drawCircle(x, y, r, fill(0x2E000000))          // so the marks and hands stand out
        val now = Now.calendar()
        val minute = now.get(java.util.Calendar.MINUTE)
        val hour = now.get(java.util.Calendar.HOUR) + minute / 60f
        fun hand(turn: Float, long: Float, thick: Float, color: Int) {
            val p = fill(color).apply { strokeWidth = thick; strokeCap = Paint.Cap.ROUND; setShadowLayer(5f, 0f, 2f, 0x80000000.toInt()) }
            c.save(); c.rotate(turn, x, y); c.drawLine(x, y, x, y - long, p); c.restore()
        }
        for (k in 0 until 12) {
            c.save(); c.rotate(30f * k, x, y)
            c.drawLine(x, y - r + 12f, x, y - r + if (k % 3 == 0) 32f else 21f, fill(Look.CREAM).apply { strokeWidth = if (k % 3 == 0) 6f else 3f; strokeCap = Paint.Cap.ROUND })
            c.restore()
        }
        hand(hour * 30f, 66f, 13f, Look.CREAM)
        hand(minute * 6f, 102f, 8f, look.first)
        c.drawCircle(x, y, 11f, fill(look.first)); c.drawCircle(x, y, 4f, fill(inkOn(look.first)))
    }
}
