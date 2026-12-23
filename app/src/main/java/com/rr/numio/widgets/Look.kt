package com.rr.numio.widgets

import android.content.Context
import android.text.format.DateFormat
import org.json.JSONObject

/** The widgets the launcher knows about. */
enum class Kind(val label: String, val size: String) {
    POSTER("Poster clock", "4×2"),
    TYPE("Type clock", "2×2"),
    CLOCK("Shape clock", "2×2"),
    BATTERY("Battery", "2×2")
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
    /** All but Poster: true = always square, false = fill the space the launcher gives */
    val square: Boolean = false,
    val hours: String = HOURS_PHONE
) {
    fun is24(context: Context): Boolean = when (hours) {
        HOURS_12 -> false
        HOURS_24 -> true
        else -> DateFormat.is24HourFormat(context)
    }

    // Which options make sense for this design (the editor hides the rest)
    val usesFirst get() = !(kind == Kind.POSTER && style == "sadhya")
    val usesSecond get() = kind == Kind.TYPE
    val canHideCard get() = when (kind) {
        Kind.POSTER -> style in listOf("sketch", "bubble", "bloom")
        else -> true
    }
    val canSeeThrough get() = kind != Kind.POSTER
    val usesBack get() = kind != Kind.POSTER && card

    /** The background as it is painted. [back] itself stays solid, for choosing readable text. */
    val backPaint get() = if (seeThrough) (back and 0xFFFFFF) or (0x80 shl 24) else back

    /** Light shadows help when the wallpaper is visible behind the text. */
    val needsShadow get() = !card || seeThrough
    val usesShape get() = kind != Kind.POSTER && (card || style in listOf("dots", "words", "quiet", "tank", "split", "giant"))
    val usesHours get() = kind != Kind.BATTERY

    fun toJson(): String = JSONObject()
        .put("v", 1).put("kind", kind.name).put("style", style)
        .put("first", first).put("second", second).put("back", back)
        .put("card", card).put("see", seeThrough).put("layout", layout).put("outline", outline).put("square", square).put("hours", hours)
        .toString()

    companion object {
        const val AMBER = 0xFFFFC21A.toInt()
        const val CREAM = 0xFFF1EEE6.toInt()
        const val DARK = 0xFF1D1D25.toInt()

        const val HOURS_PHONE = "phone"
        const val HOURS_12 = "12"
        const val HOURS_24 = "24"

        /** key to label */
        fun styles(kind: Kind): List<Pair<String, String>> = when (kind) {
            Kind.POSTER -> listOf(
                "sketch" to "Sketch", "bubble" to "Bubble", "bloom" to "Bloom",
                "sadhya" to "Sadhya", "marker" to "Marker", "bold" to "Bold"
            )
            Kind.TYPE -> com.rr.numio.widgets.draw.TypeFonts.fonts.map { it.first to it.second }
            Kind.CLOCK -> listOf(
                "dial" to "Dial", "split" to "Split", "giant" to "Giant",
                "words" to "Words", "orbit" to "Orbit", "quiet" to "Quiet"
            )
            Kind.BATTERY -> listOf(
                "tank" to "Tank", "dots" to "Hundred dots", "petals" to "Petals", "ring" to "Ring", "words" to "Words"
            )
        }

        fun default(kind: Kind) = Look(kind, styles(kind).first().first)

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
                square = o.optBoolean("square", d.square),
                hours = o.optString("hours", d.hours)
            )
        }.getOrNull()
    }
}
