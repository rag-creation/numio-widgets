package com.rr.numio.widgets.ui

import com.rr.numio.widgets.R
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.draw.PhotoRenderer

/** One widget on the wall in the app: how it looks there, and how tall it stands. */
data class Show(val look: Look, val ratio: Float = 1f, val behind: Color? = null) {
    val key = "${look.kind}_${look.style}_${look.layout}_${look.font}_${look.pattern}"
}

/** The filters above the wall. The first shows a few of the best, the others every design. */
enum class Group(@StringRes val label: Int, vararg val kinds: Kind) {
    BEST(R.string.group_best, *Kind.entries.toTypedArray()),
    CLOCKS(R.string.group_clocks, Kind.POSTER, Kind.TYPE, Kind.CLOCK),
    PHOTOS(R.string.group_photos, Kind.PHOTO),
    WORDS(R.string.group_words, Kind.QUOTE),
    DAYS(R.string.group_days, Kind.MOON, Kind.STAR, Kind.COUNTDOWN, Kind.YEAR, Kind.DATE),
    HANDY(R.string.group_handy, Kind.BATTERY, Kind.ALARM, Kind.CALC, Kind.MUTE, Kind.CAMERA, Kind.TORCH, Kind.TIDE, Kind.ASK)
}

/** A big one at the top, on its own colour and with a line about it. */
data class Hero(val show: Show, @StringRes val title: Int, @StringRes val about: Int, val back: Color, val sways: Boolean = false)

/** A group of tiles on the first page. */
sealed interface Block {
    val shows: List<Show>

    data class Wide(val show: Show) : Block { override val shows get() = listOf(show) }
    /** Next to each other, equally big */
    data class Row(override val shows: List<Show>) : Block
    /** One big one with two small ones beside it */
    data class Side(val big: Show, val top: Show, val bottom: Show, val left: Boolean = true) : Block { override val shows get() = listOf(big, top, bottom) }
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

    /** Without a name, it says the day itself */
    private fun daysSince() = Look.default(Kind.COUNTDOWN, "score").copy(day = java.time.LocalDate.now().minusDays(140).toString(), since = true)

    /** Every design once, for the filters. They come in this order, see [arrange]. */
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
        Show(Look(Kind.ASK, "pill", first = AMBER, back = INK), 4.6f, Color(AMBER)),
        Show(type("choko", AMBER, CREAM, BRICK), TALL),
        Show(Look(Kind.DATE, "tearoff", first = CORAL), 1f, Color(MOONLIGHT)),
        Show(of(Kind.CLOCK, "split", AMBER, INK), TALL),
        Show(of(Kind.CLOCK, "loop", INK, CREAM)),
        Show(of(Kind.BATTERY, "ring", AMBER, COBALT, Look.SHAPE_CIRCLE)),
        Show(Look(Kind.POSTER, "bloom"), 2f),
        Show(of(Kind.CLOCK, "giant", LAVENDER, INK)),
        Show(of(Kind.MOON, "drawn", AMBER, Look.PAPER), TALL),
        Show(type("pixel", MOONLIGHT, WHITE, NIGHT, layout = "water"), 1f, Color(NIGHT)),
        Show(type("tall", LEAF, CREAM, FOREST), TALL),
        Show(of(Kind.BATTERY, "words", INK, AMBER, Look.SHAPE_LEAF)),
        Show(Look(Kind.POSTER, "sadhya"), 2f, Color(0xFF7A2E2A)),
        Show(of(Kind.BATTERY, "dots", LEAF, INK), TALL),
        Show(of(Kind.BATTERY, "stand", INK, CREAM), TALL),
        Show(of(Kind.BATTERY, "side", LEAF, INK)),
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
        Show(photoClock(font = "serif").copy(back = FOREST), TALL),
        Show(photoClock().copy(back = CREAM)),
        Show(photoClock(font = "round").copy(back = NIGHT), TALL),
        Show(photoClock("tiles", "block").copy(first = CORAL)),
        Show(photoClock(font = "wide", pattern = "blinds").copy(back = LAVENDER)),
        Show(photoClock("cut"), TALL, Color(MOONLIGHT)),
        Show(photoClock("depth", "tube")),
        Show(photoClock("dial"), 1f, Color(BRICK)),
        Show(photoClock("duo", "joti").copy(first = AMBER, back = NIGHT), TALL),
        Show(Look.default(Kind.PHOTO, "shape").copy(shape = Look.SHAPE_FLOWER), 1f, Color(PLUM)),
        Show(type("moirai", AMBER, CREAM, PLUM), 1f),
        Show(type("tall", INK, BRICK, AMBER, layout = "badge"), TALL),
        Show(of(Kind.BATTERY, "symbol", INK, MOONLIGHT, Look.SHAPE_SQUARE)),
        Show(Look.default(Kind.MUTE)),
        Show(Look.default(Kind.CAMERA).copy(first = CREAM, back = Look.BLACK)),
        Show(Look.default(Kind.TORCH).copy(first = Look.BLACK, back = AMBER)),
        Show(Look.default(Kind.CALC), TALL),
        Show(Look.default(Kind.ALARM)),
        Show(Look.default(Kind.TIDE), 2f),
        Show(Look.default(Kind.TIDE, "sea"), 2f),
        Show(of(Kind.CLOCK, "fill", AMBER, INK), TALL),
        Show(Look.default(Kind.CLOCK, "sun")),
        Show(of(Kind.CLOCK, "windows", AMBER, NIGHT), TALL),
        Show(Look.default(Kind.CLOCK, "stairs").copy(first = CORAL)),
        Show(of(Kind.CLOCK, "echo", LAVENDER, INK)),
        Show(Look.default(Kind.CLOCK, "over"), TALL),
        Show(of(Kind.CLOCK, "line", AMBER, FOREST)),
        Show(Look.default(Kind.CLOCK, "pocket"), TALL),
        Show(Look.default(Kind.CLOCK, "segments").copy(dated = true)),
        Show(Look.default(Kind.CLOCK, "led"), TALL),
        Show(Look.default(Kind.CLOCK, "bricks")),
        Show(daysSince(), TALL),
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

    val heroes = listOf(
        Hero(Show(photoClock("depth", "tube").copy(scene = false, place = 0f, size = 1f)), R.string.hero_behind, R.string.hero_behind_about, Color(BRICK)),
        Hero(Show(Look.default(Kind.STAR).copy(card = false, time = false)), R.string.hero_star, R.string.hero_star_about, Color(NIGHT), sways = true),
        Hero(Show(of(Kind.CLOCK, "loop", INK, AMBER)), R.string.hero_loop, R.string.hero_loop_about, Color(AMBER)),
        Hero(Show(Look.default(Kind.PHOTO, "torn")), R.string.hero_torn, R.string.hero_torn_about, Color(FOREST)),
        Hero(Show(Look.default(Kind.QUOTE, "big").copy(card = false, first = CREAM, second = AMBER), 1f), R.string.hero_big, R.string.hero_big_about, Color(BRICK)),
        Hero(Show(Look.default(Kind.COUNTDOWN, "fireworks").copy(card = false)), R.string.hero_day, R.string.hero_day_about, Color(PLUM))
    )

    /** The first page: every kind of widget, few of each, in different sizes. */
    val blocks: List<Block> = listOf(
        Block.Side(Show(type("pixel", CORAL, WHITE, NIGHT), TALL), Show(of(Kind.MOON, "photo", AMBER, NIGHT, Look.SHAPE_CIRCLE)), Show(of(Kind.BATTERY, "ring", AMBER, COBALT, Look.SHAPE_CIRCLE))),
        Block.Row(listOf(Show(of(Kind.CLOCK, "windows", AMBER, INK), TALL), Show(of(Kind.CLOCK, "fill", CORAL, FOREST), TALL))),
        Block.Wide(Show(Look(Kind.POSTER, "marker"), 1.45f, Color(COBALT))),
        Block.Side(Show(Look.default(Kind.CLOCK, "pocket"), TALL), Show(Look.default(Kind.CLOCK, "segments").copy(dated = true)), Show(Look.default(Kind.CLOCK, "bricks"))),
        Block.Row(listOf(Show(Look.default(Kind.COUNTDOWN, "pookalam").copy(back = FOREST)), Show(daysSince()))),
        Block.Wide(Show(Look.default(Kind.QUOTE, "editorial"), 2f)),
        Block.Side(Show(photoClock("depth", "tube").copy(place = 0f, size = 1f, dated = true), TALL), Show(Look.default(Kind.PHOTO, "stamp"), 1f, Color(COBALT)),
            Show(Look(Kind.DATE, "tearoff", first = CORAL), 1f, Color(MOONLIGHT)), left = false),
        Block.Wide(Show(Look(Kind.ASK, "pill", first = AMBER, back = INK), 4.6f, Color(AMBER))),
        Block.Row(listOf(Show(Look.default(Kind.MUTE)), Show(Look.default(Kind.TORCH).copy(first = Look.BLACK, back = AMBER)), Show(Look.default(Kind.CAMERA)), Show(of(Kind.BATTERY, "symbol", INK, MOONLIGHT, Look.SHAPE_SQUARE)))),
        Block.Wide(Show(Look.default(Kind.QUOTE, "swiss"), 2f)),
        Block.Side(Show(Look.default(Kind.CALC), TALL), Show(Look.default(Kind.ALARM)), Show(of(Kind.YEAR, "garden", AMBER, FOREST))),
        Block.Wide(Show(Look.default(Kind.TIDE), 2f))
    )

    fun of(group: Group): List<Show> = if (group == Group.BEST) blocks.flatMap { it.shows } else arrange(designs.filter { it.look.kind in group.kinds || (group == Group.CLOCKS && it.look.kind == Kind.PHOTO && it.look.style == "clock") })

    /** The heading of the settings screen */
    @Composable
    fun title(look: Look): String = stringResource(if (look.kind == Kind.PHOTO && look.style == "clock") R.string.design_photo_clock else look.kind.label)

    /** Short names under the pictures. Clocks go by their design alone. */
    @Composable
    fun name(look: Look): String {
        val style = Look.styles(look.kind).firstOrNull { it.first == look.style }?.second
        return when {
            look.isReflection && look.kind == Kind.TYPE -> stringResource(R.string.layout_type_water)
            look.kind == Kind.PHOTO && look.style == "clock" -> both(R.string.design_photo_clock, when {
                look.layout != "stacked" -> PhotoRenderer.CLOCKS.firstOrNull { it.first == look.layout }?.second
                look.pattern != "plain" -> PhotoRenderer.PATTERNS.firstOrNull { it.first == look.pattern }?.second
                else -> R.string.photo_clock_stacked
            })
            look.kind.acts && look.kind != Kind.TIDE -> stringResource(look.kind.label)
            look.kind == Kind.YEAR -> stringResource(look.kind.label)
            look.kind in listOf(Kind.BATTERY, Kind.MOON, Kind.DATE, Kind.COUNTDOWN, Kind.PHOTO, Kind.TIDE, Kind.ASK) -> both(look.kind.label, style)
            else -> style?.let { stringResource(it) } ?: ""
        }
    }

    /** "Battery, petals" */
    @Composable
    private fun both(@StringRes kind: Int, @StringRes design: Int?): String {
        val name = design?.let { stringResource(it) } ?: ""
        // Some languages, like German, keep their capitals inside a sentence
        return stringResource(R.string.kind_and_design, stringResource(kind), if (booleanResource(R.bool.small_design_names)) name.lowercase() else name)
    }
}
