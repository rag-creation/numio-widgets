package com.rr.numio.widgets

import androidx.annotation.StringRes
import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import org.json.JSONArray
import org.json.JSONObject

/** The widgets the launcher knows about. */
enum class Kind(@StringRes val label: Int, val size: String) {
    POSTER(R.string.widget_poster, "4×2"),
    TYPE(R.string.widget_type, "2×2"),
    CLOCK(R.string.widget_clock, "2×2"),
    BATTERY(R.string.widget_battery, "2×2"),
    MOON(R.string.widget_moon, "2×2"),
    YEAR(R.string.widget_year, "2×2"),
    DATE(R.string.widget_date, "2×2"),
    STAR(R.string.widget_star, "2×2"),
    COUNTDOWN(R.string.widget_countdown, "2×2"),
    PHOTO(R.string.widget_photo, "2×2"),
    QUOTE(R.string.widget_quote, "4×2"),
    MUTE(R.string.widget_mute, "1×1"),
    CAMERA(R.string.widget_camera, "1×1"),
    TORCH(R.string.widget_torch, "1×1"),
    ALARM(R.string.widget_alarm, "2×2"),
    CALC(R.string.widget_calc, "4×4"),
    TIDE(R.string.widget_tide, "4×2"),
    ASK(R.string.widget_ask, "4×1");

    /** One big button, one cell big */
    val isButton get() = this == MUTE || this == CAMERA || this == TORCH

    /** A tap does something, so it can't open the settings */
    val acts get() = isButton || this == ALARM || this == CALC || this == TIDE

    /** Only shows something, so a tap can open an app instead of the settings. See [Look.opens]. */
    val canOpen get() = !acts && this != ASK

    /** Takes a whole row in the app */
    val wide get() = this == POSTER || this == QUOTE || this == TIDE || this == ASK
}

/**
 * Everything one placed widget needs to draw itself.
 * Each widget on the home screen has its own Look, so two of the same kind can be different.
 */
data class Look(
    val kind: Kind,
    /** Type: the font. The others: the design. */
    val style: String,
    val first: Int = AMBER,
    val second: Int = CREAM,
    val back: Int = DARK,
    /** false = no background, straight on the wallpaper */
    val card: Boolean = true,
    /** The background colour lets the wallpaper show through */
    val seeThrough: Boolean = false,
    /** Type clock only */
    val layout: String = "stacked",
    val outline: Boolean = false,
    /** All but Poster and Date: one of the SHAPE_ values */
    val shape: String = SHAPE_FILL,
    /** Moon only: how it looks from the southern half of the world */
    val south: Boolean = false,
    /** Moon only: write the phase under it */
    val moonName: Boolean = true,
    /** Moon only, without a background: light around it, as strong as the phase */
    val glow: Boolean = false,
    /** Moon photo only: slightly blue, for night wallpapers */
    val cool: Boolean = false,
    /** Star only: write the time under it */
    val time: Boolean = true,
    /** Countdown only: the next celebration, New Year, Christmas or a date like 2027-04-15 */
    val day: String = Countdown.NEXT,
    /** Countdown only: the name of your own day */
    val title: String = "",
    /** Countdown only: your own day comes back every year */
    val yearly: Boolean = true,
    /** Countdown only: counts the days since [day] instead */
    val since: Boolean = false,
    /** High score only, counting up: a level for every 30 days */
    val levels: Boolean = true,
    /** Segments only: "thin", "normal" or "bold", and leaning to the right */
    val bars: String = "normal",
    val slant: Boolean = false,
    /** Quote only: your own words, one each day */
    val texts: List<String> = emptyList(),
    /** Quote only: who said each of [texts], or nothing */
    val authors: List<String> = emptyList(),
    /** Photo frame only: names of the copies in [Photos] */
    val photos: List<String> = emptyList(),
    /** Photo clock only: the font of its digits, and the pattern the photo is drawn in */
    val font: String = "tall",
    val pattern: String = "plain",
    /** Photo clock inside the photo: for each photo, the name of what stands in front. See [Photos.addFront]. */
    val fronts: Map<String, String> = emptyMap(),
    /** Where that clock is, from top (0) to bottom (1), how big it is, and hours over minutes */
    val place: Float = 0.2f,
    val size: Float = 0.9f,
    val twoRows: Boolean = false,
    /** false = without the background of the photo, only what stands in front */
    val scene: Boolean = true,
    /** Drawn digits grow down beside what stands in front */
    val long: Boolean = true,
    /** The date above that clock. Segments: the date beside or under the time. */
    val dated: Boolean = false,
    /** Photo frame only: the next photo every hour instead of every day */
    val hourly: Boolean = false,
    val hours: String = HOURS_PHONE,
    /** In the loop only: he is on the second hand, not on the minute hand */
    val seconds: Boolean = true,
    /** Mute: what it switches, see [Sound]. Camera: "photo" or "video". */
    val action: String = "",
    /** Mute, Camera and Flashlight: how much of the space the button takes. The whole space can still be tapped. */
    val zoom: Float = 1f,
    /** Ask bar only: package names of the picked apps, in order */
    val apps: List<String> = emptyList(),
    /** Ask bar only: use the one-colour version of app icons where there is one */
    val oneColour: Boolean = true,
    /** All that only show something: package name of the app a tap opens, or nothing for the settings of the widget */
    val opens: String = ""
) {
    fun is24(context: Context): Boolean = when (hours) {
        HOURS_12 -> false
        HOURS_24 -> true
        else -> DateFormat.is24HourFormat(context)
    }

    // Which options make sense for this design (the editor hides the rest)
    val usesFirst get() = !(kind == Kind.TIDE && style == "sea") && !(kind == Kind.POSTER && style == "sadhya") && !(kind == Kind.MOON && style == "photo") &&
        !(kind == Kind.PHOTO && (style == "pixel" || (style == "clock" && (layout == "cut" || (layout !in listOf("duo", "tiles", "dial", "behind", "depth") && pattern in listOf("plain", "blinds"))))))
    val usesSecond get() = kind == Kind.TYPE || kind == Kind.STAR || (kind == Kind.CLOCK && style in listOf("over", "sun", "stairs", "echo", "line")) || (kind == Kind.QUOTE && style in listOf("editorial", "big"))
    /** A Type clock or star mirrored in water. It is always straight on the wallpaper, so it has no card. */
    val isReflection get() = (kind == Kind.TYPE || kind == Kind.STAR) && layout == "water"

    /** These quotes and frames are a sign, a paper or a window themselves, so they need no background. */
    private val paintsBoard get() = (kind == Kind.QUOTE && style in listOf("swiss", "editorial", "card", "cinema")) || (kind == Kind.CLOCK && style == "pocket") || (kind == Kind.PHOTO && (style != "clock" || layout in listOf("cut", "tiles", "dial", "depth")))

    val canHideCard get() = when (kind) {
        Kind.POSTER -> style in listOf("sketch", "bubble", "bloom")
        Kind.DATE, Kind.TIDE -> false
        Kind.QUOTE, Kind.PHOTO, Kind.CLOCK -> !paintsBoard
        Kind.TYPE, Kind.STAR -> !isReflection
        else -> true
    }
    val canSeeThrough get() = kind != Kind.POSTER && kind != Kind.DATE && kind != Kind.TIDE && !isReflection && !paintsBoard
    val usesBack get() = canSeeThrough && card || kind == Kind.TIDE && style != "sea"

    /** The background as it is painted. [back] itself stays solid, for choosing readable text. */
    val backPaint get() = if (seeThrough) (back and 0xFFFFFF) or (0x80 shl 24) else back

    /** Light shadows help when the wallpaper is visible behind the text. */
    val needsShadow get() = !card || seeThrough
    val usesShape get() = (kind == Kind.PHOTO && style == "shape") || kind != Kind.ASK && kind != Kind.CALC && canSeeThrough && (card || fillsBoard || style in listOf("words", "quiet"))
    val canGlow get() = kind == Kind.MOON && !card
    val canBeCool get() = kind == Kind.MOON && style == "photo"
    val usesHemisphere get() = kind == Kind.MOON

    /** Drawn right up to the edges, so a flower or circle would cut it off. */
    private val fillsBoard get() = kind == Kind.YEAR ||
        (kind == Kind.BATTERY && style in listOf("tank", "dots")) ||
        (kind == Kind.CLOCK && style in listOf("split", "giant", "sun", "windows", "stairs", "led", "pocket", "bricks"))

    /** The card shapes this design can have. */
    val shapes get() = if (isReflection) SHAPES.take(1) else if (card && !fillsBoard) SHAPES else SHAPES.take(2)

    /** The shape to draw: one that doesn't suit this design becomes "fill". */
    val drawnShape get() = if (shapes.any { it.first == shape }) shape else SHAPE_FILL
    /** Counting up like a game, with a level to reach */
    val hasLevels get() = kind == Kind.COUNTDOWN && style == "score" && since && day !in Countdown.PRESETS
    val isLoop get() = kind == Kind.CLOCK && style == "loop"
    /** Has a second hand, which Android moves by itself since version 12 */
    val ticks get() = isLoop && seconds && Build.VERSION.SDK_INT >= 31
    val usesHours get() = !isLoop && (kind in listOf(Kind.POSTER, Kind.TYPE, Kind.CLOCK, Kind.ALARM)) || (kind == Kind.STAR && time && !isReflection) || (kind == Kind.PHOTO && style == "clock")

    /** An old battery "cell" as the design it looks like in a space of this [ratio], so that nothing changes when it is opened. */
    fun picked(ratio: Float): Look {
        if (kind != Kind.BATTERY || style != "cell") return this
        val space = if (drawnShape == SHAPE_FILL) ratio else 1f
        return copy(style = if (space in 1f / 1.2f..1.2f || space > 2.2f) "side" else "stand")
    }

    fun toJson(): String = JSONObject()
        .put("v", 1).put("kind", kind.name).put("style", style)
        .put("first", first).put("second", second).put("back", back)
        .put("card", card).put("see", seeThrough).put("layout", layout).put("outline", outline).put("shape", shape).put("south", south).put("moonName", moonName).put("glow", glow).put("cool", cool).put("time", time)
        .put("photos", JSONArray(photos)).put("hourly", hourly).put("fronts", JSONObject(fronts)).put("place", place.toDouble()).put("size", size.toDouble()).put("twoRows", twoRows).put("scene", scene).put("long", long).put("dated", dated).put("font", font).put("pattern", pattern).put("texts", JSONArray(texts)).put("authors", JSONArray(authors)).put("day", day).put("title", title).put("yearly", yearly).put("since", since).put("levels", levels).put("bars", bars).put("slant", slant).put("hours", hours).put("seconds", seconds).put("action", action).put("zoom", zoom.toDouble())
        .put("apps", JSONArray(apps)).put("oneColour", oneColour).put("opens", opens)
        .toString()

    companion object {
        const val AMBER = 0xFFFFC21A.toInt()
        const val CREAM = 0xFFF1EEE6.toInt()
        const val DARK = 0xFF1D1D25.toInt()

        const val BLACK = 0xFF191815.toInt()
        const val PAPER = 0xFFFBF3E2.toInt()
        const val FOREST = 0xFF24452F.toInt()

        const val NIGHT = 0xFF14213A.toInt()
        const val STAR_RED = 0xFFE0342B.toInt()
        const val STAR_LIGHT = 0xFFFFD66B.toInt()

        const val SHAPE_FILL = "fill"
        const val SHAPE_SQUARE = "square"
        const val SHAPE_CIRCLE = "circle"
        const val SHAPE_FLOWER = "flower"
        const val SHAPE_LEAF = "leaf"
        val SHAPES = listOf(
            SHAPE_FILL to R.string.shape_fill, SHAPE_SQUARE to R.string.shape_square,
            SHAPE_CIRCLE to R.string.shape_circle, SHAPE_FLOWER to R.string.shape_flower, SHAPE_LEAF to R.string.shape_leaf
        )

        const val SMALLEST = 0.35f

        const val HOURS_PHONE = "phone"
        const val HOURS_12 = "12"
        const val HOURS_24 = "24"

        /** key to label */
        fun styles(kind: Kind): List<Pair<String, Int>> = when (kind) {
            Kind.POSTER -> listOf(
                "sketch" to R.string.design_poster_sketch, "bubble" to R.string.design_poster_bubble, "bloom" to R.string.design_poster_bloom,
                "sadhya" to R.string.design_poster_sadhya, "marker" to R.string.design_poster_marker, "bold" to R.string.design_poster_bold
            )
            Kind.TYPE -> com.rr.numio.widgets.draw.TypeFonts.fonts.map { it.first to it.second }
            Kind.CLOCK -> listOf(
                "dial" to R.string.design_clock_dial, "loop" to R.string.design_clock_loop, "split" to R.string.design_clock_split, "giant" to R.string.design_clock_giant,
                "words" to R.string.design_clock_words, "orbit" to R.string.design_clock_orbit, "quiet" to R.string.design_clock_quiet,
                "fill" to R.string.design_clock_fill, "sun" to R.string.design_clock_sun, "windows" to R.string.design_clock_windows, "stairs" to R.string.design_clock_stairs,
                "echo" to R.string.design_clock_echo, "over" to R.string.design_clock_over, "line" to R.string.design_clock_line,
                "segments" to R.string.design_clock_segments, "led" to R.string.design_clock_led, "pocket" to R.string.design_clock_pocket, "bricks" to R.string.design_clock_bricks
            )
            Kind.BATTERY -> listOf(
                "cell" to R.string.design_battery_cell, "stand" to R.string.design_battery_stand, "side" to R.string.design_battery_side, "tank" to R.string.design_battery_tank, "dots" to R.string.design_battery_dots, "petals" to R.string.design_battery_petals, "ring" to R.string.design_battery_ring, "words" to R.string.design_battery_words, "symbol" to R.string.design_battery_symbol
            )
            Kind.MOON -> listOf("photo" to R.string.design_moon_photo, "drawn" to R.string.design_moon_drawn, "dots" to R.string.design_moon_dots)
            Kind.YEAR -> listOf("garden" to R.string.design_year_garden)
            Kind.DATE -> listOf("tearoff" to R.string.design_date_tearoff, "pill" to R.string.design_date_pill)
            Kind.STAR -> listOf("paper" to R.string.design_star_paper, "burst" to R.string.design_star_burst, "pixel" to R.string.design_star_pixel)
            Kind.COUNTDOWN -> listOf("fireworks" to R.string.design_countdown_fireworks, "pookalam" to R.string.design_countdown_pookalam, "flip" to R.string.design_countdown_flip, "words" to R.string.design_countdown_words, "score" to R.string.design_countdown_score)
            Kind.PHOTO -> listOf(
                "stamp" to R.string.design_photo_stamp, "film" to R.string.design_photo_film, "torn" to R.string.design_photo_torn, "pixel" to R.string.design_photo_pixel, "clock" to R.string.design_photo_clock, "shape" to R.string.design_photo_shape
            )
            Kind.QUOTE -> listOf(
                "swiss" to R.string.design_quote_swiss, "editorial" to R.string.design_quote_editorial, "cutout" to R.string.design_quote_cutout, "labels" to R.string.design_quote_labels,
                "card" to R.string.design_quote_card, "cinema" to R.string.design_quote_cinema, "big" to R.string.design_quote_big
            )
            Kind.MUTE -> listOf("speaker" to R.string.design_mute_speaker)
            Kind.CAMERA -> listOf("camera" to R.string.design_camera_camera)
            Kind.TORCH -> listOf("torch" to R.string.design_torch_torch)
            Kind.ALARM -> listOf("alarm" to R.string.design_alarm_alarm)
            Kind.CALC -> listOf("keys" to R.string.design_calc_keys)
            Kind.TIDE -> listOf("ink" to R.string.design_tide_ink, "sea" to R.string.design_tide_sea)
            Kind.ASK -> listOf("pill" to R.string.design_ask_pill, "leaf" to R.string.design_ask_leaf)
        }

        /** The designs to choose from. A battery "cell" from before stands or lies as its space asks for; now that is a choice, see [picked]. */
        fun designs(kind: Kind): List<Pair<String, Int>> = styles(kind).filter { kind != Kind.BATTERY || it.first != "cell" }

        fun default(kind: Kind, style: String = styles(kind).first().first) = Look(
            kind, style,
            first = when {
                kind.acts -> BLACK
                kind == Kind.STAR -> STAR_RED
                kind == Kind.CLOCK && style in listOf("segments", "led") -> 0xFFFF3B2F.toInt()
                kind == Kind.PHOTO && style in listOf("stamp", "shape") -> CREAM
                kind == Kind.PHOTO && style == "torn" -> 0xFFFF7A5C.toInt()
                kind == Kind.QUOTE && style in listOf("swiss", "cutout", "cinema") -> STAR_RED
                kind == Kind.QUOTE && style == "editorial" -> PAPER
                kind == Kind.QUOTE && style == "labels" -> 0xFF1F3A8A.toInt()
                kind == Kind.QUOTE && style == "card" -> 0xFFFFFDF6.toInt()
                else -> AMBER
            },
            second = when {
                kind == Kind.STAR -> STAR_LIGHT
                kind == Kind.QUOTE && style == "editorial" -> STAR_RED
                kind == Kind.CLOCK && style == "over" -> 0xFF7FA6D6.toInt()
                else -> CREAM
            },
            texts = if (kind == Kind.QUOTE) listOf(Quotes.example(style).text) else emptyList(),
            authors = if (kind == Kind.QUOTE) listOf(Quotes.example(style).by) else emptyList(),
            shape = if (kind.isButton) SHAPE_SQUARE else SHAPE_FILL,
            action = when (kind) { Kind.MUTE -> Sound.ALL; Kind.CAMERA -> "photo"; else -> "" },
            back = if (kind == Kind.CLOCK && style in listOf("segments", "led")) 0xFF140808.toInt() else if (kind == Kind.COUNTDOWN && style == "score") 0xFF1F3A8A.toInt() else if (kind.acts || (kind == Kind.CLOCK && style in listOf("sun", "over", "stairs"))) CREAM else if (kind == Kind.QUOTE && style in listOf("cutout", "labels")) AMBER else if (kind == Kind.STAR || (kind == Kind.COUNTDOWN && style == "fireworks")) NIGHT else if (kind == Kind.YEAR) FOREST else if (kind == Kind.MOON && style == "drawn") PAPER else DARK
        )

        /** Reads a saved look. Anything missing or unknown falls back to the default. */
        fun fromJson(text: String?): Look? = runCatching {
            val o = JSONObject(text ?: return null)
            val kind = Kind.valueOf(o.getString("kind"))
            val d = default(kind)
            Look(
                kind = kind,
                style = o.optString("style").takeIf { s -> styles(kind).any { it.first == s } } ?: d.style,
                first = o.optInt("first", d.first),
                second = o.optInt("second", d.second),
                back = o.optInt("back", d.back),
                card = o.optBoolean("card", d.card),
                seeThrough = o.optBoolean("see", d.seeThrough),
                layout = o.optString("layout", d.layout),
                outline = o.optBoolean("outline", d.outline),
                shape = o.optString("shape", if (o.optBoolean("square")) SHAPE_SQUARE else d.shape),
                south = o.optBoolean("south", d.south),
                moonName = o.optBoolean("moonName", d.moonName),
                glow = o.optBoolean("glow", d.glow),
                cool = o.optBoolean("cool", d.cool),
                time = o.optBoolean("time", d.time),
                day = o.optString("day", Countdown.NEW_YEAR),
                title = o.optString("title", d.title),
                yearly = o.optBoolean("yearly", d.yearly),
                since = o.optBoolean("since", d.since),
                levels = o.optBoolean("levels", d.levels),
                bars = o.optString("bars", d.bars),
                slant = o.optBoolean("slant", d.slant),
                photos = o.optJSONArray("photos")?.let { a -> List(a.length()) { a.optString(it) }.filter { it.isNotEmpty() } } ?: d.photos,
                fronts = o.optJSONObject("fronts")?.let { f -> f.keys().asSequence().associateWith { f.optString(it) } } ?: d.fronts,
                place = o.optDouble("place", d.place.toDouble()).toFloat().coerceIn(0f, 1f),
                size = o.optDouble("size", d.size.toDouble()).toFloat().coerceIn(0.3f, 1f),
                twoRows = o.optBoolean("twoRows", d.twoRows),
                scene = o.optBoolean("scene", d.scene),
                long = o.optBoolean("long", d.long),
                dated = o.optBoolean("dated", d.dated),
                font = o.optString("font", d.font),
                pattern = o.optString("pattern", d.pattern),
                hourly = o.optBoolean("hourly", d.hourly),
                texts = o.optJSONArray("texts")?.let { a -> List(a.length()) { a.optString(it) } } ?: d.texts,
                authors = o.optJSONArray("authors")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList(),
                hours = o.optString("hours", d.hours),
                seconds = o.optBoolean("seconds", d.seconds),
                action = o.optString("action", d.action).takeIf { a -> kind != Kind.MUTE || Sound.CHOICES.any { it.first == a } } ?: d.action,
                zoom = o.optDouble("zoom", 1.0).toFloat().coerceIn(SMALLEST, 1f),
                apps = o.optJSONArray("apps")?.let { a -> List(a.length()) { a.optString(it) }.filter { it.isNotEmpty() } } ?: d.apps,
                oneColour = o.optBoolean("oneColour", d.oneColour),
                opens = if (kind.canOpen) o.optString("opens", d.opens) else ""
            )
        }.getOrNull()
    }
}
