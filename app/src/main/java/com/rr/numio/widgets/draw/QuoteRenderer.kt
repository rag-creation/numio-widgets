package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Now
import com.rr.numio.widgets.Quote
import com.rr.numio.widgets.Quotes
import com.rr.numio.widgets.R
import java.text.BreakIterator
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/**
 * Your own words. The letters do the work: flat colours, no effects.
 *  - Swiss: one big grotesque, flush left on a grid
 *  - Editorial: a magazine pull quote with a hanging quotation mark
 *  - Cut-out: letters cut from three papers
 *  - Labels: strips from a label maker
 *  - Index card: typed on ruled lines
 *  - Cinema: black letters on a rail board
 *  - Big type: every line as wide as the widget
 */
object QuoteRenderer {

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    val PATTERNS = listOf(
        "stacked" to R.string.pattern_stacked, "stripes" to R.string.pattern_stripes, "dots" to R.string.pattern_dots, "waves" to R.string.pattern_waves, "checks" to R.string.pattern_checks, "mixed" to R.string.pattern_mixed
    )

    fun render(context: Context, width: Int, height: Int, look: Look, quote: Quote = Quotes.today(look)): Bitmap {
        val board = Board(width, height, look.drawnShape)
        val c = board.canvas
        if (look.canSeeThrough && look.card) {
            board.drawCard(fill(look.backPaint))
            board.fitInside(round = false)
        }
        when (look.style) {
            "swiss" -> swiss(context, c, board, look, quote)
            "editorial" -> editorial(context, c, board, look, quote)
            "cutout" -> cutout(context, c, board, look, quote)
            "labels" -> labels(context, c, board, look, quote)
            "card" -> card(context, c, board, look, quote)
            "cinema" -> cinema(context, c, board, look, quote)
            else -> big(context, c, board, look, quote)
        }
        return board.bitmap
    }

    // ── Setting text ────────────────────────────────────────────────────────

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

    /** Makes [p] as big as it can be, up to [most], with [text] still inside [w] × [h]. */
    private fun fit(p: Paint, text: String, w: Float, h: Float, leading: Float, most: Float): List<String> {
        p.textSize = most
        while (true) {
            val lines = wrap(p, text, w)
            if (p.textSize < 7f || (lines.size * p.textSize * leading <= h && lines.all { p.measureText(it) <= w })) return balance(p, text, w, lines)
            p.textSize *= 0.97f
        }
    }

    /** The same number of lines, but as even as possible, so no word is left alone on the last one. */
    private fun balance(p: Paint, text: String, w: Float, lines: List<String>): List<String> {
        if (lines.size < 2) return lines
        var low = w * 0.4f; var high = w; var best = lines
        repeat(10) {
            val mid = (low + high) / 2f
            val made = wrap(p, text, mid)
            if (made.size <= lines.size && made.all { p.measureText(it) <= mid }) { high = mid; best = made } else low = mid
        }
        return best
    }

    /** The name under or beside the quote: small, but never too small to read. */
    private fun byline(context: Context, by: String, color: Int, w: Float, size: Float = 19f, align: Paint.Align = Paint.Align.LEFT) =
        text(context, R.font.inter_tight, size, color, align).also { fitWidth(it, by, w) }

    private fun ground(c: Canvas, board: Board, color: Int) = c.drawRoundRect(board.card, Board.CORNER, Board.CORNER, fill(color))

    // ── Swiss ───────────────────────────────────────────────────────────────
    private fun swiss(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        ground(c, board, look.first)
        val ink = inkOn(look.first)
        val pad = 30f
        val named = quote.by.isNotEmpty()
        // Wide widgets have a narrow column for the name; others keep it at the foot
        val column = if (named && board.wide) (board.w - 2 * pad) * 0.24f else 0f
        val foot = if (named && !board.wide) 34f else 0f
        val p = text(context, R.font.inter_tight, 100f, ink, Paint.Align.LEFT).apply { letterSpacing = -0.035f }
        val x = pad + column
        val lines = fit(p, quote.text, board.w - pad - x, board.h - 2 * pad - foot, 0.98f, if (board.wide) 98f else 88f)
        val step = p.textSize * 0.98f
        val caps = p.textSize * 0.73f
        lines.forEachIndexed { i, s -> c.drawText(s, x - p.textSize * 0.04f, pad + caps + i * step, p) }
        if (!named) return
        if (board.wide) {
            val b = byline(context, "", ink, 1f)
            val parts = wrap(b, quote.by, column - 16f)
            parts.forEach { fitWidth(b, it, column - 16f) }
            // Its first line stands on the first line of the quote
            parts.forEachIndexed { i, s -> c.drawText(s, pad, pad + caps + i * b.textSize * 1.15f, b) }
        } else c.drawText(quote.by, pad, board.h - pad, byline(context, quote.by, ink, board.w - 2 * pad))
    }

    // ── Editorial ───────────────────────────────────────────────────────────
    private fun editorial(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        ground(c, board, look.first)
        val ink = inkOn(look.first)
        val accent = seenOn(look.second, look.first)
        val pad = 30f
        val hang = if (board.wide) 62f else 40f
        val foot = if (quote.by.isNotEmpty()) 40f else 0f
        val words = quote.text.removePrefix("“").removeSuffix("”")
        val p = text(context, R.font.instrument_serif, 100f, ink, Paint.Align.LEFT).apply { letterSpacing = -0.015f }
        val x = pad + hang
        val lines = fit(p, words, board.w - pad - x, board.h - 2 * pad - foot, 1.03f, if (board.wide) 78f else 66f)
        val step = p.textSize * 1.03f
        val top = (board.h - step * lines.size - foot) / 2f
        lines.forEachIndexed { i, s -> c.drawText(s, x, top + step * (i + 0.76f), p) }
        // The mark hangs outside the text, level with the first line
        val m = text(context, R.font.instrument_serif, if (board.wide) 150f else 104f, accent, Paint.Align.RIGHT)
        c.drawText("“", x - 10f, top + step * 0.76f - p.textSize * 0.66f + m.textSize * 0.68f, m)
        if (foot > 0f) {
            val y = top + step * lines.size + 30f
            c.drawRect(x, y - 6.8f, x + 22f, y - 5f, fill(accent))
            c.drawText(quote.by, x + 31f, y, byline(context, quote.by, ink, board.w - pad - x - 31f))
        }
    }

    // ── Cut-out ─────────────────────────────────────────────────────────────
    private val CUTTINGS = listOf(R.font.anton, R.font.inter_tight, R.font.dmserif_display, R.font.rubik_mono_one, R.font.courier_prime)

    /** One cut-out: its sizes are for letters 1 unit high. */
    private class Piece(val s: String, val font: Int, val paper: Int, val wide: Float, val tall: Float, val turn: Float, val drop: Float, val seed: Int)

    private fun cutout(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        val rnd = Random(quote.text.hashCode())
        // Only three papers, and the coloured one is rare
        val papers = listOf(WHITE, INK, WHITE, look.first, INK, WHITE)
        var lastFont = -1; var lastPaper = 0
        val words = quote.text.split(" ", "\n").filter { it.isNotEmpty() }.map { word ->
            (if (simple(word)) letters(word) else listOf(word)).map { ch ->
                var f: Int; do { f = rnd.nextInt(CUTTINGS.size) } while (f == lastFont); lastFont = f
                var paper: Int; do { paper = papers[rnd.nextInt(papers.size)] } while (paper == lastPaper); lastPaper = paper
                val s = if (rnd.nextFloat() < 0.65f) ch.uppercase(Locale.getDefault()) else ch
                val p = text(context, CUTTINGS[f], 100f, INK, Paint.Align.CENTER)
                Piece(s, CUTTINGS[f], paper, (p.measureText(s) / 100f * 0.84f + 0.2f).coerceAtLeast(0.32f), 1f + rnd.nextFloat() * 0.14f,
                    (rnd.nextFloat() - 0.5f) * 7f, (rnd.nextFloat() - 0.5f) * 0.08f, rnd.nextInt())
            }
        }
        val gap = 0.03f; val space = 0.3f; val leading = 1.22f
        fun wide(word: List<Piece>) = word.sumOf { it.wide.toDouble() }.toFloat() + gap * (word.size - 1)
        val foot = if (quote.by.isNotEmpty()) 30f else 0f
        val pad = if (look.card) 24f else 8f
        val w = board.w - 2 * pad; val h = board.h - 2 * pad - foot
        var size = 124f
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
            size *= 0.97f
        }
        val top = (board.h - foot - rows.size * leading * size) / 2f
        rows.forEachIndexed { i, row ->
            var x = pad + 2f                    // flush left, like a letter
            for (word in row) {
                for (piece in word) {
                    cutting(context, c, piece, x + piece.wide * size / 2f, top + leading * size * (i + 0.5f) + piece.drop * size, size)
                    x += (piece.wide + gap) * size
                }
                x += (space - gap) * size
            }
        }
        if (foot > 0f) {
            val ink = if (look.card) inkOn(look.back) else Look.CREAM
            c.drawText(quote.by, pad + 4f, top + leading * size * rows.size + 22f,
                byline(context, quote.by, ink, w).apply { if (look.needsShadow) setShadowLayer(4f, 1f, 2f, SHADOW) })
        }
    }

    private fun cutting(context: Context, c: Canvas, piece: Piece, x: Float, y: Float, size: Float) {
        val rnd = Random(piece.seed)
        fun shake() = (rnd.nextFloat() - 0.5f) * 0.1f * size
        val hw = piece.wide * size / 2f; val hh = piece.tall * size / 2f
        c.save()
        c.translate(x, y); c.rotate(piece.turn)
        c.drawPath(Path().apply {
            moveTo(-hw + shake(), -hh + shake()); lineTo(hw + shake(), -hh + shake()); lineTo(hw + shake(), hh + shake()); lineTo(-hw + shake(), hh + shake()); close()
        }, fill(piece.paper))
        val p = text(context, piece.font, size * 0.86f, inkOn(piece.paper), Paint.Align.CENTER)
        fitWidth(p, piece.s, hw * 1.8f)
        c.drawText(piece.s, 0f, middle(p, 0f), p)
        c.restore()
    }

    // ── Labels ──────────────────────────────────────────────────────────────
    private fun labels(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        val pad = if (look.card) 26f else 8f
        val named = quote.by.isNotEmpty()
        val p = text(context, R.font.b612_mono, 100f, inkOn(look.first), Paint.Align.LEFT).apply { letterSpacing = 0.1f }
        val shown = quote.text.uppercase(Locale.getDefault())
        val tape = 1.62f; val gap = 0.24f; val end = 0.6f            // for letters 1 unit high
        val rnd = Random(quote.text.hashCode())
        val foot = if (named) 1f else 0f
        // Fitted by hand: the strips need room for their ends
        p.textSize = 60f
        var lines: List<String>
        while (true) {
            val w = board.w - 2 * pad - 2 * end * p.textSize - 14f
            lines = wrap(p, shown, w)
            val tall = (lines.size + foot * 0.72f) * (tape + gap) * p.textSize
            if (p.textSize < 7f || (tall <= board.h - 2 * pad && lines.all { p.measureText(it) <= w })) { lines = balance(p, shown, w, lines); break }
            p.textSize *= 0.97f
        }
        val step = (tape + gap) * p.textSize
        var y = (board.h - step * (lines.size + foot * 0.72f) + gap * p.textSize) / 2f
        fun strip(s: String, q: Paint, color: Int, x: Float) {
            val h = tape * q.textSize
            c.save(); c.rotate((rnd.nextFloat() - 0.5f) * 0.9f, x, y + h / 2f)
            c.drawRect(x, y, x + q.measureText(s) + 2 * end * q.textSize, y + h, fill(color))
            c.drawText(s, x + (end + 0.05f) * q.textSize, middle(q, y + h / 2f), q)
            c.restore()
        }
        for (s in lines) { strip(s, p, look.first, pad + rnd.nextFloat() * 12f); y += step }
        if (named) {
            // The name on a smaller tape in the opposite colour
            val other = if (inkOn(look.first) == INK) INK else Look.CREAM
            val q = Paint(p).apply { textSize = (p.textSize * 0.66f).coerceIn(11f, 26f); color = inkOn(other) }
            val s = quote.by.uppercase(Locale.getDefault())
            fitWidth(q, s, board.w - 2 * pad - 2 * end * q.textSize - 14f)
            strip(s, q, other, pad + rnd.nextFloat() * 12f)
        }
    }

    // ── Index card ──────────────────────────────────────────────────────────
    private fun card(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        val paper = look.first
        val ink = inkOn(paper)
        val r = board.card
        c.drawRoundRect(r, 16f, 16f, fill(paper))
        val rule = if (ink == INK) 0xFF8FB4D9.toInt() else ColorUtils.blendARGB(paper, WHITE, 0.35f)
        val red = seenOn(0xFFD0342C.toInt(), paper)
        val head = 46f; val pad = 24f
        val p = text(context, R.font.courier_prime, 100f, ink, Paint.Align.LEFT)
        // The line height decides the rules, so every line of type stands on one
        val leading = 1.3f
        val room = r.bottom - head - 14f
        val lines = fit(p, quote.text, board.w - 2 * pad, room, leading, 52f)
        val pitch = p.textSize * leading
        var y = head + pitch
        val blue = fill(rule).apply { strokeWidth = 1.3f }
        while (y < r.bottom - 5f) { c.drawLine(r.left, y, r.right, y, blue); y += pitch }
        c.drawRect(r.left, head - 1f, r.right, head + 1f, fill(red))
        lines.forEachIndexed { i, s -> c.drawText(s, pad, head + pitch * (i + 1) - p.textSize * 0.05f, p) }
        // The heading: whose words, and the day
        val small = text(context, R.font.courier_prime, 19f, ink, Paint.Align.RIGHT)
        val day = SimpleDateFormat("d MMM", Locale.getDefault()).format(Now.date())
        c.drawText(day, board.w - pad, head - 13f, small)
        if (quote.by.isNotEmpty()) {
            val room2 = board.w - 2 * pad - small.measureText(day) - 14f
            val name = Paint(small).apply { textAlign = Paint.Align.LEFT }
            fitWidth(name, quote.by, room2)
            c.drawText(quote.by, pad, head - 13f, name)
        }
    }

    // ── Cinema ──────────────────────────────────────────────────────────────
    private fun cinema(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        val r = board.card
        c.drawRoundRect(r, 16f, 16f, fill(INK))
        val panel = RectF(r).apply { inset(9f, 9f) }
        val light = 0xFFF7F3E8.toInt()
        c.drawRoundRect(panel, 8f, 8f, fill(light))
        val p = text(context, R.font.anton, 100f, INK, Paint.Align.CENTER)
        val shown = quote.text.uppercase(Locale.getDefault())
        val track = 0.045f
        val named = quote.by.isNotEmpty()
        val foot = if (named) 44f else 0f
        val lines = fit(p.apply { letterSpacing = track }, shown, panel.width() - 34f, panel.height() - foot - 8f, 1.2f, 100f)
        p.letterSpacing = 0f
        val step = (panel.height() - foot) / lines.size
        val rail = fill(0xFFCFC8B6.toInt()).apply { strokeWidth = 2f }
        val rnd = Random(quote.text.hashCode())
        fun row(s: String, y: Float, q: Paint) {
            val half = digitHeight(q) * 0.62f
            c.drawLine(panel.left, y - half, panel.right, y - half, rail); c.drawLine(panel.left, y + half, panel.right, y + half, rail)
            if (!simple(s)) { fitWidth(q, s, panel.width() - 34f); c.drawText(s, board.w / 2f, middle(q, y), q); return }
            // Letters put up by hand never hang quite straight
            val parts = letters(s); val space = q.textSize * track
            var x = board.w / 2f - (parts.sumOf { q.measureText(it).toDouble() }.toFloat() + space * (parts.size - 1)) / 2f
            for (ch in parts) {
                val wide = q.measureText(ch)
                c.save(); c.rotate((rnd.nextFloat() - 0.5f) * 2.6f, x + wide / 2f, y)
                c.drawText(ch, x + wide / 2f, middle(q, y), q); c.restore()
                x += wide + space
            }
        }
        lines.forEachIndexed { i, s -> row(s, panel.top + step * (i + 0.5f), p) }
        if (named) {
            val s = quote.by.uppercase(Locale.getDefault())
            val q = Paint(p).apply { textSize = 28f; color = seenOn(look.first, light) }
            fitWidth(q, s, panel.width() - 60f)
            row(s, panel.bottom - foot / 2f, q)
        }
    }

    // ── Big type ────────────────────────────────────────────────────────────
    private fun big(context: Context, c: Canvas, board: Board, look: Look, quote: Quote) {
        val text = quote.text
        val p = text(context, R.font.anton, 100f, look.first, Paint.Align.LEFT)
        val words = text.uppercase(Locale.getDefault()).split(" ", "\n").filter { it.isNotEmpty() }
        if (words.isEmpty()) return
        val pad = if (look.card) 24f else 8f
        val foot = if (quote.by.isNotEmpty()) 26f else 0f
        val w = board.w - 2 * pad; val h = board.h - 2 * pad - foot; val gap = 7f
        val caps = if (simple(text)) digitHeight(p) / 100f else 1.05f        // height of the letters, for size 1

        /** [n] lines that are about equally long. */
        fun split(n: Int): List<String> {
            val total = p.measureText(words.joinToString(" "))
            val out = mutableListOf<String>(); var used = 0f
            words.forEachIndexed { i, word ->
                val left = words.size - i
                val line = out.size
                if (out.isEmpty() || (line < n && (used >= total * line / n - p.measureText(word) / 2f || left <= n - line))) out += word
                else out[out.lastIndex] = "${out.last()} $word"
                used += p.measureText("$word ")
            }
            return out
        }
        fun tall(lines: List<String>) = lines.sumOf { (w / p.measureText(it) * 100f * caps).toDouble() }.toFloat() + gap * (lines.size - 1)
        // The number of lines that needs the least stretching
        val lines = (1..words.size.coerceAtMost(8)).map { split(it) }.minBy { abs(ln(tall(it) / h)) }
        val gaps = gap * (lines.size - 1)
        val stretch = ((h - gaps) / (tall(lines) - gaps)).coerceIn(0.5f, 1.35f)
        var y = (board.h - foot - ((tall(lines) - gaps) * stretch + gaps)) / 2f
        val kinds = listOf("stripes", "plain", "dots", "waves", "checks")
        // Two colours that can both be seen
        val first = if (look.card) seenOn(look.first, look.back) else look.first
        val second = if (look.card) seenOn(look.second, look.back) else look.second
        lines.forEachIndexed { i, s ->
            val size = w / p.measureText(s) * 100f * stretch
            val color = if (i % 2 == 0) first else second
            val other = if (i % 2 == 0) second else first
            val kind = when (look.layout) { "mixed" -> kinds[i % kinds.size]; "stacked", "water" -> "plain"; else -> look.layout }
            val q = Paint(p).apply {
                textSize = size; textScaleX = 1f / stretch; this.color = color
                if (look.needsShadow) setShadowLayer(4f, 1f, 2f, SHADOW)
                shader = pattern(kind, color, if (ColorUtils.calculateContrast(color, other) > 1.2) other else ColorUtils.blendARGB(color, BLACK, 0.3f), size)
            }
            y += size * caps
            c.drawText(s, pad, y - if (simple(text)) 0f else size * 0.22f, q)
            y += gap
        }
        if (foot > 0f) c.drawText(quote.by, pad + 1f, y + 15f, byline(context, quote.by, second, w).apply { if (look.needsShadow) setShadowLayer(4f, 1f, 2f, SHADOW) })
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
