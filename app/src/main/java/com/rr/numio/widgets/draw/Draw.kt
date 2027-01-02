package com.rr.numio.widgets.draw

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.R

// Small drawing helpers shared by the clock and battery designs.

internal const val INK = 0xFF191815.toInt()
internal const val SHADOW = 0x99000000.toInt()

internal fun fill(color: Int, shadow: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    if (shadow) setShadowLayer(4f, 1f, 2f, SHADOW)
}

internal fun faint(color: Int, alpha: Int) = ColorUtils.setAlphaComponent(color, alpha)

/** Dark or cream, whichever reads better on [color]. */
internal fun inkOn(color: Int): Int {
    val solid = ColorUtils.setAlphaComponent(color, 255)
    return if (ColorUtils.calculateContrast(INK, solid) >= ColorUtils.calculateContrast(Look.CREAM, solid)) INK else Look.CREAM
}

internal fun text(context: Context, font: Int, size: Float, color: Int, align: Paint.Align, shadow: Boolean = false) =
    fill(color, shadow).apply {
        typeface = ResourcesCompat.getFont(context, font) ?: Typeface.DEFAULT_BOLD
        textSize = size; textAlign = align
    }

/** A small charging bolt centred on (x, y), [h] tall. */
internal fun bolt(c: Canvas, x: Float, y: Float, h: Float, paint: Paint) {
    val u = h / 20f
    c.drawPath(Path().apply {
        moveTo(x + 2f * u, y - 10f * u); lineTo(x - 6f * u, y + 2f * u); lineTo(x - 0.5f * u, y + 2f * u)
        lineTo(x - 2f * u, y + 10f * u); lineTo(x + 6f * u, y - 2.5f * u); lineTo(x + 0.5f * u, y - 2.5f * u)
        close()
    }, paint)
}

/** [color] if it can be seen on [back], otherwise the readable ink for [back]. */
internal fun seenOn(color: Int, back: Int): Int {
    val solid = ColorUtils.setAlphaComponent(back, 255)
    return if (ColorUtils.calculateContrast(ColorUtils.setAlphaComponent(color, 255), solid) >= 1.6) color else inkOn(back)
}

/**
 * The fonts here have European letters only. For another script the phone would mix its own letters with the spaces and
 * numbers of this font, so then all of [text] gets the phone's font, without extra room between letters that belong together.
 */
internal fun Paint.writes(text: String) = apply {
    val ours = setOf(Character.UnicodeScript.LATIN, Character.UnicodeScript.CYRILLIC, Character.UnicodeScript.GREEK)
    if (text.any { it.isLetter() && Character.UnicodeScript.of(it.code) !in ours }) { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); letterSpacing = 0f }
}

/** Shrink [p] until [text] is at most [width] wide. */
internal fun fitWidth(p: Paint, text: String, width: Float) {
    while (p.measureText(text) > width && p.textSize > 8f) p.textSize *= 0.96f
}

/** Height of the digits themselves, without the font's empty space. */
internal fun digitHeight(p: Paint): Float = Rect().also { p.getTextBounds("8", 0, 1, it) }.height().toFloat()

/** Baseline that puts the middle of the digits at [y]. */
internal fun middle(p: Paint, y: Float): Float = y - Rect().also { p.getTextBounds("8", 0, 1, it) }.exactCenterY()

/** Numbers as English words, like a headline. */
internal object Words {
    private val small = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val tens = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

    /** 0–99, one word per line: 47 is "forty", "seven". */
    fun number(n: Int): List<String> = when {
        n < 20 -> listOf(small[n])
        n % 10 == 0 -> listOf(tens[n / 10])
        else -> listOf(tens[n / 10], small[n % 10])
    }

    fun minutes(m: Int): List<String> = when (m) {
        0 -> listOf("o'clock")
        in 1..9 -> listOf("oh " + small[m])
        else -> number(m)
    }

    fun capital(s: String) = s.replaceFirstChar { it.uppercaseChar() }
}

/** Big serif words, one per line and left aligned, with an optional small note under them. */
internal fun wordLines(
    context: Context, board: Board, lines: List<Pair<String, Int>>, note: String?, ink: Int, shadow: Boolean
) {
    val pad = 34f
    // Wide widgets are low, so everything is scaled down more: start the note bigger
    val noteSize = if (board.wide) 37f else 27f
    val noteRoom = if (note != null) noteSize + 17f else 0f
    val p = text(context, R.font.dmserif_display, 120f, ink, Paint.Align.LEFT, shadow)
    lines.forEach { fitWidth(p, it.first, board.w - pad * 2) }
    val room = board.h - pad * 2 - noteRoom
    if (p.textSize * 0.98f * lines.size > room) p.textSize = room / lines.size / 0.98f
    val step = p.textSize * 0.98f
    val top = (board.h - noteRoom - step * lines.size) / 2f
    var y = top + step * 0.78f
    lines.forEach { (word, color) ->
        p.color = color
        board.canvas.drawText(word, pad, y, p)
        y += step
    }
    if (note != null) {
        val n = text(context, R.font.dmserif_display, noteSize, ink, Paint.Align.LEFT, shadow)
        fitWidth(n, note, board.w - pad * 2)
        board.canvas.drawText(note, pad + 2f, top + step * lines.size + noteRoom, n)
    }
}
