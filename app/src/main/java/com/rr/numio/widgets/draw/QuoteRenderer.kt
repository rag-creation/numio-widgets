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
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Quotes
import com.rr.numio.widgets.R
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Your own words as:
 *  - Neon: a glowing sign
 *  - Cinema: black letters on a lit board with bulbs
 *  - Ransom: letters cut from different papers
 *  - Lorry art: painted like the lorries of Kerala
 *  - Sticky note: handwriting on taped paper
 *  - Big type: every line as wide as the widget, with patterns inside the letters
 */
object QuoteRenderer {

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    val PATTERNS = listOf(
        "stacked" to "Mixed", "plain" to "Plain", "stripes" to "Stripes", "dots" to "Dots", "waves" to "Waves", "checks" to "Checks"
    )

    fun render(context: Context, width: Int, height: Int, look: Look, words: String = Quotes.today(look.texts)): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        val text = words.replace(Regex("[ \\t]+"), " ").trim()
        if (look.canSeeThrough && look.card) {
            board.drawCard(fill(look.backPaint))
            if (look.style == "neon" && !look.seeThrough) bricks(c, board, look.back)
            board.fitInside(round = false)
        }
        when (look.style) {
            "cinema" -> cinema(context, c, board, look, text)
            "ransom" -> ransom(context, c, board, look, text)
            "lorry" -> lorry(context, c, board, look, text)
            "note" -> note(context, c, board, look, text)
            "big" -> big(context, c, board, look, text)
            else -> neon(context, c, board, look, text)
        }
        return board.bitmap
    }

    private fun mix(a: Int, b: Int, t: Float) = ColorUtils.blendARGB(a, b, t)

    /** Letters that can stand alone. Others, like Malayalam, change shape together, so their words stay whole. */
    private fun simple(s: String) = s.all { it.code < 0x250 || it.code in 0x2010..0x2027 }

    private fun letters(s: String): List<String> {
        val cut = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(s) }
        val out = mutableListOf<String>()
        var from = cut.first(); var to = cut.next()
        while (to != BreakIterator.DONE) { out += s.substring(from, to); from = to; to = cut.next() }
        return out
    }

    /** Breaks [text] into lines no wider than [w]; the writer's own line breaks are kept. */
    private fun wrap(p: Paint, text: String, w: Float): List<String> = text.split("\n").flatMap { part ->
        val lines = mutableListOf<String>()
        for (word in part.split(" ").filter { it.isNotEmpty() }) {
            val longer = if (lines.isEmpty()) word else "${lines.last()} $word"
            if (lines.isNotEmpty() && p.measureText(longer) <= w) lines[lines.lastIndex] = longer else lines += word
        }
        lines
    }.ifEmpty { listOf("") }

    /** Makes [p] as big as it can be with [text] still inside [w] × [h]. */
    private fun fit(p: Paint, text: String, w: Float, h: Float, leading: Float, most: Float): List<String> {
        p.textSize = most
        while (true) {
            val lines = wrap(p, text, w)
            if (p.textSize < 7f || (lines.size * p.textSize * leading <= h && lines.all { p.measureText(it) <= w })) return lines
            p.textSize *= 0.96f
        }
    }

    // ── Neon ────────────────────────────────────────────────────────────────
    private fun bricks(c: Canvas, board: Board, back: Int) {
        c.save()
        c.clipPath(board.cardPath())
        val line = fill(faint(inkOn(back), 14)).apply { strokeWidth = 2f }
        var y = 0f; var row = 0
        while (y < board.h) {
            c.drawLine(0f, y, board.w, y, line)
            var x = if (row % 2 == 0) 0f else 33f
            while (x < board.w) { c.drawLine(x, y, x, y + 27f, line); x += 66f }
            y += 27f; row++
        }
        c.restore()
    }

    private fun neon(context: Context, c: Canvas, board: Board, look: Look, text: String) {
        val p = text(context, R.font.tilt_neon, 100f, look.first, Paint.Align.CENTER)
        val lines = fit(p, text, board.w - 92f, board.h - 84f, 1.12f, 130f)
        // Tubes glow in three steps: wide and faint, close and strong, then the bright gas itself
        fun lit(color: Int, size: Float, draw: (Paint) -> Unit) {
            val q = Paint(p)
            q.color = faint(color, 120); q.maskFilter = BlurMaskFilter(size * 0.3f, BlurMaskFilter.Blur.NORMAL); draw(q)
            q.color = faint(color, 230); q.maskFilter = BlurMaskFilter(size * 0.09f, BlurMaskFilter.Blur.NORMAL); draw(q)
            q.maskFilter = null; q.color = mix(color, WHITE, 0.62f); draw(q)
        }
        val step = p.textSize * 1.12f
        val top = (board.h - step * lines.size) / 2f
        lines.forEachIndexed { i, s ->
            lit(if (i % 2 == 0) look.first else look.second, p.textSize) { c.drawText(s, board.w / 2f, top + step * (i + 0.8f), it) }
        }
        // A tube around the sign, open at the bottom where the wires go in
        val r = RectF(24f, 24f, board.w - 24f, board.h - 24f)
        val around = Path().apply {
            moveTo(r.centerX() - 16f, r.bottom); lineTo(r.left + 34f, r.bottom)
            arcTo(RectF(r.left, r.bottom - 68f, r.left + 68f, r.bottom), 90f, 90f)
            arcTo(RectF(r.left, r.top, r.left + 68f, r.top + 68f), 180f, 90f)
            arcTo(RectF(r.right - 68f, r.top, r.right, r.top + 68f), 270f, 90f)
            arcTo(RectF(r.right - 68f, r.bottom - 68f, r.right, r.bottom), 0f, 90f)
            lineTo(r.centerX() + 16f, r.bottom)
        }
        lit(look.second, 46f) { c.drawPath(around, it.apply { style = Paint.Style.STROKE; strokeWidth = 4f; strokeCap = Paint.Cap.ROUND }) }
    }

    // ── Cinema ──────────────────────────────────────────────────────────────
    private fun cinema(context: Context, c: Canvas, board: Board, look: Look, text: String) {
        val outer = board.card
        c.drawRoundRect(outer, 34f, 34f, fill(0xFF1B1613.toInt()))
        c.drawRoundRect(RectF(outer).apply { inset(4f, 4f) }, 30f, 30f, fill(0xFF7A1F1B.toInt()))
        // Bulbs all the way round, evenly spaced on each side
        val far = 17f
        val across = ((board.w - 2 * far) / 25f).roundToInt(); val down = ((board.h - 2 * far) / 25f).roundToInt()
        val spots = (0..across).flatMap { val x = far + (board.w - 2 * far) * it / across; listOf(x to far, x to board.h - far) } +
            (1 until down).flatMap { val y = far + (board.h - 2 * far) * it / down; listOf(far to y, board.w - far to y) }
        val shine = fill(faint(look.first, 170)).apply { maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL) }
        for ((x, y) in spots) c.drawCircle(x, y, 8f, shine)
        for ((x, y) in spots) { c.drawCircle(x, y, 5.6f, fill(look.first)); c.drawCircle(x, y, 3.4f, fill(mix(look.first, WHITE, 0.75f))) }

        val panel = RectF(33f, 33f, board.w - 33f, board.h - 33f)
        c.drawRoundRect(RectF(panel).apply { inset(-3f, -3f) }, 9f, 9f, fill(0xFF1B1613.toInt()))
        c.drawRoundRect(panel, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, panel.top, 0f, panel.bottom, intArrayOf(0xFFF4E6C4.toInt(), 0xFFFFFAEC.toInt(), 0xFFF1E0B8.toInt()), null, Shader.TileMode.CLAMP)
        })
        val p = text(context, R.font.anton, 100f, INK, Paint.Align.CENTER).apply { letterSpacing = 0.04f }
        val shown = text.uppercase(Locale.getDefault())
        val lines = fit(p, shown, panel.width() - 32f, panel.height() - 10f, 1.24f, 96f)
        val step = panel.height() / lines.size
        val rail = fill(0x33201A12).apply { strokeWidth = 2f }
        val rnd = Random(text.hashCode())
        lines.forEachIndexed { i, s ->
            val y = panel.top + step * (i + 0.5f)
            val tall = p.textSize * 0.5f
            c.drawLine(panel.left, y - tall, panel.right, y - tall, rail); c.drawLine(panel.left, y + tall, panel.right, y + tall, rail)
            p.color = if (lines.size > 1 && i == lines.lastIndex) 0xFFB3261E.toInt() else INK
            if (!simple(s)) { c.drawText(s, board.w / 2f, middle(p, y), p); return@forEachIndexed }
            // Letters put up by hand never hang quite straight
            val parts = letters(s)
            val space = p.textSize * 0.04f
            val loose = Paint(p).apply { letterSpacing = 0f }
            var x = board.w / 2f - (parts.sumOf { loose.measureText(it).toDouble() }.toFloat() + space * (parts.size - 1)) / 2f
            for (ch in parts) {
                val wide = loose.measureText(ch)
                c.save(); c.rotate((rnd.nextFloat() - 0.5f) * 3.4f, x + wide / 2f, y)
                c.drawText(ch, x + wide / 2f, middle(p, y) + (rnd.nextFloat() - 0.5f) * 1.6f, loose); c.restore()
                x += wide + space
            }
        }
    }

    // ── Ransom ──────────────────────────────────────────────────────────────
    private val CUTTINGS = listOf(
        R.font.anton, R.font.dmserif_display, R.font.bungee, R.font.fraunces_bold, R.font.rubik_mono_one,
        R.font.pirata_one, R.font.cormorant_bold, R.font.baloo2_extrabold, R.font.shrikhand, R.font.joti_one
    )

    /** One cut-out: its sizes are for letters 1 unit high. */
    private class Piece(val s: String, val font: Int, val paper: Int, val wide: Float, val tall: Float, val turn: Float, val drop: Float, val seed: Int)

    private fun ransom(context: Context, c: Canvas, board: Board, look: Look, text: String) {
        val rnd = Random(text.hashCode())
        val papers = listOf(look.first, Look.CREAM, INK, look.first, WHITE, 0xFFC0392B.toInt(), Look.CREAM, 0xFFA8C8E8.toInt(), 0xFFF2A7BE.toInt(), 0xFFFFC21A.toInt())
        var lastFont = -1; var lastPaper = -1
        val words = text.split(" ", "\n").filter { it.isNotEmpty() }.map { word ->
            (if (simple(word)) letters(word) else listOf(word)).map { ch ->
                var f: Int; do { f = rnd.nextInt(CUTTINGS.size) } while (f == lastFont); lastFont = f
                var k: Int; do { k = rnd.nextInt(papers.size) } while (papers[k] == lastPaper); lastPaper = papers[k]
                val s = if (rnd.nextFloat() < 0.6f) ch.uppercase(Locale.getDefault()) else ch
                val p = text(context, CUTTINGS[f], 100f, INK, Paint.Align.CENTER)
                Piece(s, CUTTINGS[f], papers[k], (p.measureText(s) / 100f * 0.8f + 0.2f).coerceAtLeast(0.34f), 0.98f + rnd.nextFloat() * 0.16f,
                    (rnd.nextFloat() - 0.5f) * 10f, (rnd.nextFloat() - 0.5f) * 0.09f, rnd.nextInt())
            }
        }
        if (words.isEmpty()) return
        val gap = 0.035f; val space = 0.32f; val leading = 1.24f
        fun wide(word: List<Piece>) = word.sumOf { it.wide.toDouble() }.toFloat() + gap * (word.size - 1)
        val w = board.w - 48f; val h = board.h - 44f
        var size = 118f
        var rows: List<List<List<Piece>>>
        while (true) {
            val made = mutableListOf<MutableList<List<Piece>>>(); var x = 0f
            for (word in words) {
                val need = wide(word) * size
                if (made.isEmpty() || x + space * size + need > w) { made += mutableListOf(word); x = need }
                else { made.last() += word; x += space * size + need }
            }
            rows = made
            if (size < 9f || (made.size * leading * size <= h && words.all { wide(it) * size <= w })) break
            size *= 0.96f
        }
        var y = board.h / 2f - rows.size * leading * size / 2f + leading * size / 2f
        for (row in rows) {
            var x = board.w / 2f - (row.sumOf { wide(it).toDouble() }.toFloat() + space * (row.size - 1)) * size / 2f
            for (word in row) {
                for (piece in word) {
                    cutting(context, c, piece, x + piece.wide * size / 2f, y + piece.drop * size, size)
                    x += (piece.wide + gap) * size
                }
                x += (space - gap) * size
            }
            y += leading * size
        }
    }

    private fun cutting(context: Context, c: Canvas, piece: Piece, x: Float, y: Float, size: Float) {
        val rnd = Random(piece.seed)
        fun shake() = (rnd.nextFloat() - 0.5f) * 0.11f * size
        val hw = piece.wide * size / 2f; val hh = piece.tall * size / 2f
        c.save()
        c.translate(x, y); c.rotate(piece.turn)
        val paper = Path().apply {
            moveTo(-hw + shake(), -hh + shake()); lineTo(shake(), -hh + shake() * 0.4f); lineTo(hw + shake(), -hh + shake())
            lineTo(hw + shake(), hh + shake()); lineTo(shake(), hh + shake() * 0.4f); lineTo(-hw + shake(), hh + shake()); close()
        }
        c.drawPath(paper, fill(piece.paper).apply { setShadowLayer(size * 0.05f, size * 0.015f, size * 0.03f, 0x80000000.toInt()) })
        val p = text(context, piece.font, size * 0.8f, inkOn(piece.paper), Paint.Align.CENTER)
        fitWidth(p, piece.s, hw * 1.8f)
        c.drawText(piece.s, 0f, middle(p, 0f), p)
        c.restore()
    }

    // ── Lorry art ───────────────────────────────────────────────────────────
    private fun lorry(context: Context, c: Canvas, board: Board, look: Look, text: String) {
        val base = look.first
        val yellow = 0xFFFFC21A.toInt(); val green = 0xFF1E7A46.toInt(); val red = 0xFFC92A2A.toInt(); val blue = 0xFF1F4FA3.toInt()
        val all = board.card
        c.drawRoundRect(all, 40f, 40f, fill(yellow))
        c.save()
        c.clipPath(Path().apply { addRoundRect(all, 40f, 40f, Path.Direction.CW) })
        // Painted triangles all round the edge
        val across = ((board.w - 4f) / 19f).roundToInt(); val down = ((board.h - 4f) / 19f).roundToInt()
        for (i in 0 until across) {
            val a = 2f + (board.w - 4f) * i / across; val b = 2f + (board.w - 4f) * (i + 1) / across
            val paint = fill(if (i % 2 == 0) red else green)
            c.drawPath(Path().apply { moveTo(a, 2f); lineTo(b, 2f); lineTo((a + b) / 2f, 19f); close() }, paint)
            c.drawPath(Path().apply { moveTo(a, board.h - 2f); lineTo(b, board.h - 2f); lineTo((a + b) / 2f, board.h - 19f); close() }, paint)
        }
        for (i in 0 until down) {
            val a = 2f + (board.h - 4f) * i / down; val b = 2f + (board.h - 4f) * (i + 1) / down
            val paint = fill(if (i % 2 == 0) green else red)
            c.drawPath(Path().apply { moveTo(2f, a); lineTo(2f, b); lineTo(19f, (a + b) / 2f); close() }, paint)
            c.drawPath(Path().apply { moveTo(board.w - 2f, a); lineTo(board.w - 2f, b); lineTo(board.w - 19f, (a + b) / 2f); close() }, paint)
        }
        c.restore()
        val panel = RectF(23f, 23f, board.w - 23f, board.h - 23f)
        c.drawRoundRect(panel, 24f, 24f, fill(WHITE))
        panel.inset(3.5f, 3.5f); c.drawRoundRect(panel, 21f, 21f, fill(blue))
        panel.inset(4f, 4f); c.drawRoundRect(panel, 18f, 18f, fill(base))

        // Flowers in the corners, with leaves along the edge
        val r = 21f
        for (x in listOf(panel.left + r + 3f, panel.right - r - 3f)) for (y in listOf(panel.top + r + 3f, panel.bottom - r - 3f)) {
            val inX = if (x < board.w / 2f) 1f else -1f; val inY = if (y < board.h / 2f) 1f else -1f
            leaf(c, x + inX * r * 0.7f, y - inY * 4f, if (inX > 0) 0f else 180f, 34f, green)
            leaf(c, x - inX * 4f, y + inY * r * 0.7f, 90f * inY, 34f, green)
            flower(c, x, y, r, if (ColorUtils.calculateContrast(0xFFF2A7BE.toInt(), base) > 1.5) 0xFFF2A7BE.toInt() else WHITE, yellow, red)
        }

        val letters = listOf(yellow, WHITE, INK).first { ColorUtils.calculateContrast(it, base) > 3.2 }
        val p = text(context, R.font.shrikhand, 100f, letters, Paint.Align.CENTER)
        val lines = fit(p, text, panel.width() - if (panel.width() > 400f) 106f else 70f, panel.height() - 34f, 1.1f, 100f)
        val step = p.textSize * 1.1f
        val top = board.h / 2f - step * lines.size / 2f
        val deep = (p.textSize * 0.075f).coerceAtLeast(1.5f)
        val dark = if (letters == INK) WHITE else mix(base, BLACK, 0.72f)
        lines.forEachIndexed { i, s ->
            val y = top + step * (i + 0.76f)
            val q = Paint(p).apply { color = dark; style = Paint.Style.FILL_AND_STROKE; strokeWidth = p.textSize * 0.05f; strokeJoin = Paint.Join.ROUND }
            for (k in 6 downTo 0) c.drawText(s, board.w / 2f + deep * k / 6f, y + deep * k / 6f, q)
            c.drawText(s, board.w / 2f, y, p)
            // A lighter top half, like fresh paint
            c.save(); c.clipRect(0f, y - p.textSize, board.w, y - p.textSize * 0.3f)
            c.drawText(s, board.w / 2f, y, Paint(p).apply { color = mix(letters, WHITE, 0.45f) }); c.restore()
        }
    }

    private fun leaf(c: Canvas, x: Float, y: Float, turn: Float, long: Float, color: Int) {
        c.save(); c.translate(x, y); c.rotate(turn)
        c.drawPath(Path().apply { moveTo(0f, 0f); quadTo(long * 0.45f, -long * 0.34f, long, 0f); quadTo(long * 0.45f, long * 0.34f, 0f, 0f); close() }, fill(color))
        c.drawLine(4f, 0f, long * 0.8f, 0f, fill(mix(color, WHITE, 0.5f)).apply { strokeWidth = 1.6f })
        c.restore()
    }

    private fun flower(c: Canvas, x: Float, y: Float, r: Float, petal: Int, heart: Int, edge: Int) {
        c.save(); c.translate(x, y)
        for (k in 0 until 8) {
            c.save(); c.rotate(45f * k)
            val shape = Path().apply { moveTo(0f, 0f); cubicTo(-r * 0.62f, -r * 0.45f, -r * 0.3f, -r, 0f, -r); cubicTo(r * 0.3f, -r, r * 0.62f, -r * 0.45f, 0f, 0f); close() }
            c.drawPath(shape, fill(petal))
            c.drawPath(shape, fill(edge).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f })
            c.restore()
        }
        c.drawCircle(0f, 0f, r * 0.3f, fill(heart)); c.drawCircle(0f, 0f, r * 0.13f, fill(edge))
        c.restore()
    }

    // ── Sticky note ─────────────────────────────────────────────────────────
    private fun note(context: Context, c: Canvas, board: Board, look: Look, text: String) {
        val paper = look.first
        val ink = inkOn(paper)
        val w = board.w - 36f; val h = board.h - 44f
        c.save()
        c.translate(board.w / 2f, board.h / 2f + 6f)
        c.rotate(if (w > 400f) -1f else -2f)
        val r = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        val fold = 34f
        val sheet = Path().apply {
            moveTo(r.left, r.top); lineTo(r.right, r.top); lineTo(r.right, r.bottom - fold)
            lineTo(r.right - fold, r.bottom); quadTo(r.centerX(), r.bottom - 5f, r.left, r.bottom); close()
        }
        c.save(); c.translate(2f, 7f)
        c.drawPath(sheet, fill(0x66000000).apply { maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL) })
        c.restore()
        c.drawPath(sheet, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, r.top, 0f, r.bottom, mix(paper, BLACK, 0.05f), mix(paper, WHITE, 0.14f), Shader.TileMode.CLAMP)
        })
        c.drawPath(Path().apply { moveTo(r.right, r.bottom - fold); lineTo(r.right - fold, r.bottom - fold + 3f); lineTo(r.right - fold, r.bottom); close() },
            fill(mix(paper, BLACK, 0.2f)))

        val p = text(context, R.font.kalam_bold, 100f, ink, Paint.Align.CENTER)
        val lines = fit(p, text, w - 48f, h - 62f, 1.14f, 82f)
        val step = p.textSize * 1.14f
        val top = 4f - step * lines.size / 2f
        lines.forEachIndexed { i, s -> c.drawText(s, 0f, top + step * (i + 0.76f), p) }
        // Underlined by hand
        val long = (p.measureText(lines.last()) / 2f).coerceIn(20f, w * 0.4f); val y = top + step * lines.size + 1f
        if (y < r.bottom - 14f) c.drawPath(Path().apply { moveTo(-long, y); quadTo(-long * 0.2f, y - 7f, long, y - 1f) },
            fill(seenOn(0xFFC0392B.toInt(), paper)).apply { style = Paint.Style.STROKE; strokeWidth = 3.6f; strokeCap = Paint.Cap.ROUND })

        // Tape
        c.translate(0f, r.top); c.rotate(3f)
        val tape = Path().apply {
            moveTo(-46f, -13f); lineTo(46f, -13f)
            for (i in 0..5) lineTo(if (i % 2 == 0) 43f else 46f, -13f + 26f * (i + 1) / 6f)
            lineTo(-46f, 13f)
            for (i in 0..5) lineTo(if (i % 2 == 0) -43f else -46f, 13f - 26f * (i + 1) / 6f)
            close()
        }
        c.drawPath(tape, fill(0xB8F3EAD0.toInt()).apply { setShadowLayer(2f, 0f, 1f, 0x40000000) })
        c.restore()
    }

    // ── Big type ────────────────────────────────────────────────────────────
    private fun big(context: Context, c: Canvas, board: Board, look: Look, text: String) {
        val p = text(context, R.font.anton, 100f, look.first, Paint.Align.LEFT)
        val words = text.uppercase(Locale.getDefault()).split(" ", "\n").filter { it.isNotEmpty() }
        if (words.isEmpty()) return
        val pad = if (look.card) 24f else 8f
        val w = board.w - 2 * pad; val h = board.h - 2 * pad; val gap = 7f
        val caps = if (simple(text)) digitHeight(p) / 100f else 1.05f        // height of the letters, for size 1

        /** [n] lines that are about equally long. */
        fun split(n: Int): List<String> {
            val total = p.measureText(words.joinToString(" "))
            val out = mutableListOf<String>(); var used = 0f
            words.forEachIndexed { i, word ->
                val left = words.size - i
                val line = if (out.isEmpty()) 0 else out.size
                if (out.isEmpty() || (line < n && (used >= total * line / n - p.measureText(word) / 2f || left <= n - line))) out += word
                else out[out.lastIndex] = "${out.last()} $word"
                used += p.measureText("$word ")
            }
            return out
        }
        fun tall(lines: List<String>) = lines.sumOf { (w / p.measureText(it) * 100f * caps).toDouble() }.toFloat() + gap * (lines.size - 1)
        // The number of lines that needs the least stretching
        val lines = (1..words.size.coerceAtMost(8)).map { split(it) }.minBy { abs(kotlin.math.ln(tall(it) / h)) }
        val stretch = ((h - gap * (lines.size - 1)) / (tall(lines) - gap * (lines.size - 1))).coerceIn(0.5f, 1.45f)
        var y = (board.h - ((tall(lines) - gap * (lines.size - 1)) * stretch + gap * (lines.size - 1))) / 2f
        val kinds = listOf("stripes", "plain", "dots", "waves", "checks")
        // Two colours that can both be seen; if only one can, its pattern is a darker shade of it
        val first = if (look.card) seenOn(look.first, look.back) else look.first
        val second = if (look.card) seenOn(look.second, look.back) else look.second
        lines.forEachIndexed { i, s ->
            val natural = p.measureText(s)
            val size = w / natural * 100f * stretch
            val color = if (i % 2 == 0) first else second
            val other = if (i % 2 == 0) second else first
            val q = Paint(p).apply {
                textSize = size; textScaleX = 1f / stretch; this.color = color
                if (look.needsShadow) setShadowLayer(4f, 1f, 2f, SHADOW)
                shader = pattern(if (look.layout in listOf("stacked", "water")) kinds[i % kinds.size] else look.layout, color, if (ColorUtils.calculateContrast(color, other) > 1.2) other else mix(color, BLACK, 0.3f), size)
            }
            y += size * caps
            c.drawText(s, pad, y - if (simple(text)) 0f else size * 0.22f, q)
            y += gap
        }
    }

    /** A small tile, repeated inside the letters. */
    private fun pattern(kind: String, color: Int, other: Int, size: Float): Shader? {
        if (kind == "plain") return null
        val n = 64
        val tile = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(tile).apply { drawColor(color) }
        val p = fill(other)
        when (kind) {
            "dots" -> for ((x, y) in listOf(16f to 16f, 48f to 48f)) c.drawCircle(x, y, 9.5f, p)
            "checks" -> { c.drawRect(0f, 0f, 32f, 32f, p); c.drawRect(32f, 32f, 64f, 64f, p) }
            "waves" -> for (k in -1..2) c.drawPath(Path().apply {
                for (x in 0..n) { val y = k * 32f + 16f + 7f * sin(x / n.toFloat() * 2 * PI.toFloat()); if (x == 0) moveTo(-1f, y) else lineTo(x.toFloat(), y) }
            }, p.apply { style = Paint.Style.STROKE; strokeWidth = 11f })
            else -> { p.strokeWidth = 21f; for (k in -1..1) c.drawLine(k * 64f - 10f, -10f, k * 64f + 74f, 74f, p) }
        }
        val scale = (size * 0.17f).coerceIn(7f, 20f) / 32f
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(Matrix().apply { setScale(scale, scale) }) }
    }
}
