package com.rr.numio.widgets.ui

import androidx.compose.ui.graphics.Color
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.draw.PhotoRenderer

/** One widget on the wall in the app: how it looks there, and how tall it stands. */
data class Show(val look: Look, val ratio: Float = 1f, val behind: Color? = null) {
    val key = "${look.kind}_${look.style}_${look.layout}_${look.font}_${look.pattern}"
}

/** The filters above the wall. */
enum class Group(val label: String, vararg val kinds: Kind) {
    ALL("All", *Kind.entries.toTypedArray()),
    CLOCKS("Clocks", Kind.POSTER, Kind.TYPE, Kind.CLOCK),
    BATTERY("Battery", Kind.BATTERY),
    SKY("Moon and days", Kind.MOON, Kind.YEAR, Kind.DATE),
    FESTIVE("Festive", Kind.STAR, Kind.COUNTDOWN),
    PHOTOS("Photos", Kind.PHOTO),
    QUOTES("Quotes", Kind.QUOTE),
    ASK("Ask bar", Kind.ASK)
}

object Showcase {
    private const val INK = 0xFF191815.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val AMBER = Look.AMBER
    private const val CREAM = Look.CREAM
    private const val NIGHT = 0xFF14213A.toInt()
    private const val FOREST = Look.FOREST
    private const val PLUM = 0xFF4A3B73.toInt()
    private const val BRICK = 0xFF7A2E2A.toInt()
    private const val COBALT = 0xFF1F3A8A.toInt()
    private const val CORAL = 0xFFFF7A5C.toInt()
    private const val PINK = 0xFFF2A7BE.toInt()
    private const val LAVENDER = 0xFFB9A3F0.toInt()
    private const val MOONLIGHT = 0xFFA8C8E8.toInt()
    private const val LEAF = 0xFF7FB069.toInt()

    private const val TALL = 0.72f

    private fun type(font: String, first: Int, second: Int, back: Int, layout: String = "stacked", shape: String = Look.SHAPE_FILL) =
        Look(Kind.TYPE, font, first = first, second = second, back = back, layout = layout, shape = shape)

    private fun photoClock(layout: String = "stacked", font: String = "tall", pattern: String = "plain") =
        Look.default(Kind.PHOTO, "clock").copy(layout = layout, font = font, pattern = pattern)

    private fun of(kind: Kind, style: String, first: Int, back: Int, shape: String = Look.SHAPE_FILL) =
        Look(kind, style, first = first, back = back, shape = shape)

    /** Every design once. The wall takes them in this order, see [arrange]. */
    private val designs: List<Show> = listOf(
        Show(Look.default(Kind.STAR), TALL),
        Show(Look.default(Kind.STAR, "burst").copy(first = AMBER, second = 0xFFFFF1C0.toInt(), back = BRICK, time = false)),
        Show(Look.default(Kind.STAR, "pixel").copy(back = INK), TALL),
        Show(Look.default(Kind.COUNTDOWN, "pookalam").copy(back = FOREST)),
        Show(Look.default(Kind.COUNTDOWN, "fireworks"), TALL),
        Show(Look.default(Kind.COUNTDOWN, "flip").copy(first = INK, back = CREAM)),
        Show(Look.default(Kind.COUNTDOWN, "words").copy(first = BRICK, back = PINK), TALL),
        Show(Look.default(Kind.PHOTO, "stamp"), 1f, Color(COBALT)),
        Show(Look.default(Kind.PHOTO, "torn"), TALL, Color(0xFF33503F)),
        Show(Look.default(Kind.PHOTO, "pixel")),
        Show(Look.default(Kind.QUOTE, "swiss"), 2f),
        Show(Look.default(Kind.QUOTE, "editorial"), 2f),
        Show(type("pixel", CORAL, WHITE, NIGHT), TALL),
        Show(of(Kind.MOON, "photo", AMBER, NIGHT, Look.SHAPE_CIRCLE)),
        Show(of(Kind.BATTERY, "petals", PINK, PLUM)),
        Show(Look(Kind.POSTER, "sketch"), 2f),
        Show(of(Kind.CLOCK, "words", CORAL, CREAM), TALL),
        Show(of(Kind.BATTERY, "tank", MOONLIGHT, NIGHT)),
        Show(of(Kind.YEAR, "garden", AMBER, FOREST), TALL),
        Show(of(Kind.CLOCK, "dial", AMBER, INK, Look.SHAPE_FLOWER)),
        Show(Look(Kind.ASK, "pill", first = AMBER), 4.6f, Color(0xFF33503F)),
        Show(type("choko", AMBER, CREAM, BRICK), TALL),
        Show(Look(Kind.DATE, "tearoff", first = CORAL), 1f, Color(MOONLIGHT)),
        Show(of(Kind.CLOCK, "split", AMBER, INK), TALL),
        Show(of(Kind.BATTERY, "ring", AMBER, COBALT, Look.SHAPE_CIRCLE)),
        Show(Look(Kind.POSTER, "bloom"), 2f),
        Show(of(Kind.CLOCK, "giant", LAVENDER, INK)),
        Show(of(Kind.MOON, "drawn", AMBER, Look.PAPER), TALL),
        Show(type("pixel", MOONLIGHT, WHITE, NIGHT, layout = "water"), 1f, Color(NIGHT)),
        Show(type("tall", LEAF, CREAM, FOREST), TALL),
        Show(of(Kind.BATTERY, "words", INK, AMBER, Look.SHAPE_LEAF)),
        Show(Look(Kind.POSTER, "sadhya"), 2f, Color(0xFF7A2E2A)),
        Show(of(Kind.BATTERY, "dots", LEAF, INK), TALL),
        Show(of(Kind.CLOCK, "orbit", CORAL, CREAM, Look.SHAPE_CIRCLE)),
        Show(Look(Kind.DATE, "pill", first = LAVENDER), TALL, Color(0xFF2C2540)),
        Show(type("serif", INK, BRICK, PINK), TALL),
        Show(Look(Kind.POSTER, "bubble"), 2f),
        Show(Look.default(Kind.QUOTE, "labels").copy(first = INK), 2f),
        Show(Look.default(Kind.QUOTE, "card"), 2f),
        Show(Look.default(Kind.QUOTE, "cutout").copy(back = PINK), 2f),
        Show(Look.default(Kind.QUOTE, "big").copy(second = CORAL, back = FOREST), 2f),
        Show(Look.default(Kind.QUOTE, "cinema"), 2f),
        Show(type("joti", CORAL, INK, CREAM, shape = Look.SHAPE_LEAF)),
        Show(of(Kind.CLOCK, "quiet", AMBER, FOREST), TALL),
        Show(of(Kind.MOON, "dots", MOONLIGHT, INK)),
        Show(type("block", AMBER, WHITE, COBALT), TALL),
        Show(Look(Kind.ASK, "leaf", first = CORAL), 4.6f, Color(NIGHT)),
        Show(type("pirata", CREAM, AMBER, INK), TALL),
        Show(type("mono", INK, PLUM, LAVENDER), 1f),
        Show(Look(Kind.POSTER, "marker"), 2f, Color(0xFF1F5A5E)),
        Show(Look.default(Kind.PHOTO, "film"), TALL, Color(LAVENDER)),
        Show(photoClock(font = "serif", pattern = "two").copy(first = AMBER, back = FOREST), TALL),
        Show(photoClock().copy(back = CREAM)),
        Show(photoClock(font = "round", pattern = "dots").copy(first = CORAL, back = NIGHT), TALL),
        Show(photoClock("tiles", "block").copy(first = CORAL)),
        Show(photoClock(font = "wide", pattern = "stripes").copy(first = LAVENDER, back = INK)),
        Show(photoClock("cut"), TALL, Color(MOONLIGHT)),
        Show(photoClock("behind").copy(first = AMBER, back = NIGHT)),
        Show(photoClock("dial"), 1f, Color(BRICK)),
        Show(photoClock("duo", "joti").copy(first = AMBER, back = NIGHT), TALL),
        Show(Look.default(Kind.PHOTO, "shape").copy(shape = Look.SHAPE_FLOWER), 1f, Color(PLUM)),
        Show(type("moirai", AMBER, CREAM, PLUM), 1f),
        Show(type("tall", INK, BRICK, AMBER, layout = "badge"), TALL),
        Show(Look(Kind.POSTER, "bold"), 2f, Color(PLUM))
    )

    /**
     * Two columns that always end level: tall and square, then square under tall and tall under
     * square, and a wide one across. That way there are no holes above the wide ones.
     */
    private fun arrange(shows: List<Show>): List<Show> {
        val wide = ArrayDeque(shows.filter { it.look.kind.wide })
        val tall = ArrayDeque(shows.filter { !it.look.kind.wide && it.ratio < 1f })
        val square = ArrayDeque(shows.filter { !it.look.kind.wide && it.ratio == 1f })
        return buildList {
            while (tall.size >= 2 && square.size >= 2) {
                repeat(2) { add(tall.removeFirst()); add(square.removeFirst()) }
                wide.removeFirstOrNull()?.let { add(it) }
            }
            // What's left goes in equal pairs
            for (rest in listOf(tall, square)) while (rest.size >= 2) {
                repeat(2) { add(rest.removeFirst()) }
                wide.removeFirstOrNull()?.let { add(it) }
            }
            addAll(wide); addAll(tall); addAll(square)
        }
    }

    val all: List<Show> = arrange(designs)

    fun of(group: Group): List<Show> = if (group == Group.ALL) all else arrange(designs.filter { it.look.kind in group.kinds || (group == Group.CLOCKS && it.look.kind == Kind.PHOTO && it.look.style == "clock") })

    /** Short names under the pictures. Clocks go by their design alone. */
    fun name(look: Look): String {
        val style = Look.styles(look.kind).firstOrNull { it.first == look.style }?.second ?: ""
        return when {
            look.isReflection && look.kind == Kind.TYPE -> "Water reflection"
            look.kind == Kind.PHOTO && look.style == "clock" -> "Photo clock, " + when {
                look.layout != "stacked" -> PhotoRenderer.CLOCKS.firstOrNull { it.first == look.layout }?.second?.lowercase() ?: ""
                look.pattern != "plain" -> PhotoRenderer.PATTERNS.firstOrNull { it.first == look.pattern }?.second?.lowercase() ?: ""
                else -> "digits"
            }
            look.kind == Kind.YEAR -> "Year garden"
            look.kind in listOf(Kind.BATTERY, Kind.MOON, Kind.DATE, Kind.COUNTDOWN, Kind.PHOTO, Kind.ASK) -> "${look.kind.label}, ${style.lowercase()}"
            else -> style
        }
    }
}
