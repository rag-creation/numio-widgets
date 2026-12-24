package com.rr.numio.widgets.ui

import androidx.compose.ui.graphics.Color
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look

/** One widget on the wall in the app: how it looks there, and how tall it stands. */
data class Show(val look: Look, val ratio: Float = 1f, val behind: Color? = null) {
    val key = "${look.kind}_${look.style}_${look.layout}"
}

/** The filters above the wall. */
enum class Group(val label: String, vararg val kinds: Kind) {
    ALL("All", *Kind.entries.toTypedArray()),
    CLOCKS("Clocks", Kind.POSTER, Kind.TYPE, Kind.CLOCK),
    BATTERY("Battery", Kind.BATTERY),
    SKY("Moon and days", Kind.MOON, Kind.YEAR, Kind.DATE),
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

    private fun of(kind: Kind, style: String, first: Int, back: Int, shape: String = Look.SHAPE_FILL) =
        Look(kind, style, first = first, back = back, shape = shape)

    /** Every design once, in an order that mixes colours, shapes and sizes. */
    val all: List<Show> = listOf(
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
        Show(type("water", 0, 0, 0).copy(style = "tall", layout = "water", first = MOONLIGHT, second = WHITE), 1f, Color(NIGHT)),
        Show(type("tall", LEAF, CREAM, FOREST), TALL),
        Show(of(Kind.BATTERY, "words", INK, AMBER, Look.SHAPE_LEAF)),
        Show(Look(Kind.POSTER, "sadhya"), 2f, Color(0xFF7A2E2A)),
        Show(of(Kind.BATTERY, "dots", LEAF, INK), TALL),
        Show(of(Kind.CLOCK, "orbit", CORAL, CREAM, Look.SHAPE_CIRCLE)),
        Show(Look(Kind.DATE, "pill", first = LAVENDER), TALL, Color(0xFF2C2540)),
        Show(type("serif", INK, BRICK, PINK), 1f),
        Show(Look(Kind.POSTER, "bubble"), 2f),
        Show(type("joti", CORAL, INK, CREAM, shape = Look.SHAPE_LEAF)),
        Show(of(Kind.CLOCK, "quiet", AMBER, FOREST), TALL),
        Show(of(Kind.MOON, "dots", MOONLIGHT, INK)),
        Show(type("block", AMBER, WHITE, COBALT), TALL),
        Show(Look(Kind.ASK, "leaf", first = CORAL), 4.6f, Color(NIGHT)),
        Show(type("pirata", CREAM, AMBER, INK), 1f),
        Show(type("mono", INK, PLUM, LAVENDER), 1f),
        Show(Look(Kind.POSTER, "marker"), 2f, Color(0xFF1F5A5E)),
        Show(type("moirai", AMBER, CREAM, PLUM), 1f),
        Show(type("tall", INK, BRICK, AMBER, layout = "badge"), 1f),
        Show(Look(Kind.POSTER, "bold"), 2f, Color(PLUM))
    )

    fun of(group: Group): List<Show> = all.filter { it.look.kind in group.kinds }

    fun name(look: Look): String =
        if (look.isReflection) "Water reflection"
        else Look.styles(look.kind).firstOrNull { it.first == look.style }?.second ?: look.kind.label
}
