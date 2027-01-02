package com.rr.numio.widgets.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.CompositionLocalProvider
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.LookStore
import com.rr.numio.widgets.Photos
import com.rr.numio.widgets.R
import com.rr.numio.widgets.Sound
import com.rr.numio.widgets.WidgetUpdater
import com.rr.numio.widgets.draw.PhotoRenderer
import com.rr.numio.widgets.draw.QuoteRenderer
import com.rr.numio.widgets.draw.TypeFonts

/**
 * Changes one placed widget, or prepares a new one before it is added.
 * Nothing is saved until the button is pressed, and other widgets are never touched.
 */
class EditActivity : AppActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Photos.editing(true)
        val new = Look.fromJson(intent.getStringExtra(NEW))
        if (new != null) {
            setContent {
                WidgetsTheme {
                    Editor(new, Shape(if (new.kind == Kind.ASK) 4.6f else if (new.kind.wide) 2f else if (new.kind.isButton) 1f else if (new.kind == Kind.CALC) 0.86f else 0.8f), getString(R.string.add), onBack = { finish() }) {
                        pin(this, it)
                        finish()
                    }
                }
            }
            return
        }

        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        // Leaving without Save while adding: the launcher then doesn't add the widget
        setResult(RESULT_CANCELED, result)
        val kind = WidgetUpdater.kindOf(this, id)
        if (kind == null) {
            finish()
            return
        }
        val start = LookStore.get(this, id)?.takeIf { it.kind == kind }
            ?: LookStore.pending(this, kind) ?: Look.default(kind)
        setContent {
            WidgetsTheme {
                Editor(start, placedShape(this, id, kind), getString(R.string.save), onBack = { finish() }) { look ->
                    LookStore.save(this, id, look)
                    WidgetUpdater.updateAllAsync(this)
                    setResult(RESULT_OK, result)
                    finish()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Photos.editing(false)
    }

    companion object {
        /** A look to start a new widget from */
        const val NEW = "new_look"
    }
}

/** Stand-ins for a wallpaper, to see if a widget can be read on a dark, light or colourful one. */
private fun wallpapers(kind: Kind) = listOf(kind.colours.first to R.string.wallpaper_colour, Color(0xFF0F0F0E) to R.string.wallpaper_dark, Color(0xFFDCE3DC) to R.string.wallpaper_light)

@Composable
private fun Editor(from: Look, shape: Shape, action: String, onBack: () -> Unit, onDone: (Look) -> Unit) {
    val start = from.picked(shape.ratio)
    // Kept as text so it survives turning the phone
    var json by rememberSaveable { mutableStateOf(start.toJson()) }
    var page by rememberSaveable { mutableStateOf(Page.of(start).first()) }
    var behind by rememberSaveable { mutableIntStateOf(0) }
    val look = Look.fromJson(json) ?: start
    val behinds = wallpapers(look.kind)
    val minute = rememberMinute()
    var painting by rememberSaveable { mutableStateOf<String?>(null) }
    painting?.let { name ->
        BackHandler { painting = null }
        FrontPainter(name, look.fronts[name], onBack = { painting = null }) { front ->
            val now = Look.fromJson(json) ?: look
            json = now.copy(fronts = if (front == null) now.fronts - name else now.fronts + (name to front)).toJson()
            painting = null
        }
        return
    }
    // While typing, the preview makes room for the keyboard
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    fun set(l: Look) { json = l.toJson() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            BackButton(onBack)
            val title = Showcase.title(look)
            // Scripts like Malayalam have wider letters
            Text(title, fontFamily = Serif, fontSize = if (title.any { it.code > 0x24F }) 24.sp else 30.sp, lineHeight = 34.sp, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 10.dp, end = 8.dp).semantics { heading() })
            Button(onClick = { onDone(look) }, shape = ButtonShape, modifier = Modifier.padding(end = 8.dp)) {
                Text(action, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Lying on its side, a phone is too low for all of it: then the options go beside the preview
        val screen = LocalConfiguration.current
        val low = screen.screenHeightDp < 520
        val beside = low && screen.screenWidthDp > screen.screenHeightDp
        val high = when {
            beside -> (screen.screenHeightDp - 120).coerceIn(140, 296).dp
            typing || low -> 140.dp
            else -> 296.dp
        }
        val movable = look.kind == Kind.PHOTO && look.style == "clock" && look.layout == "depth"
        // The preview stays in view while the options scroll
        val preview: @Composable (Modifier) -> Unit = { modifier ->
            Box(
                modifier.fillMaxWidth().padding(horizontal = 16.dp).height(high)
                    .clip(HeroShape)
                    .background(stage(look, behinds[behind].first))
                    .then(if (!movable) Modifier else Modifier.pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val now = Look.fromJson(json) ?: return@detectTransformGestures
                            set(now.copy(place = (now.place + pan.y / (this.size.height * 0.5f)).coerceIn(0f, 1f), size = (now.size * zoom).coerceIn(0.3f, 1f)))
                        }
                    })
            ) {
                val size = if (shape.ratio > 1.3f) Modifier.fillMaxWidth().padding(horizontal = if (high < 200.dp) 70.dp else 46.dp) else Modifier.height(if (high < 200.dp) high - 24.dp else high - 44.dp)
                WidgetPreview(look, minute, stringResource(R.string.preview), size.align(Alignment.Center), shape, behind = null, size = 560)
                if (high > 180.dp) Column(Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                    behinds.forEachIndexed { i, (color, label) ->
                        val name = stringResource(label)
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 40.dp, height = 36.dp)
                            .selectable(i == behind, role = Role.RadioButton, onClick = { behind = i }).semantics { contentDescription = name }) {
                            Box(Modifier.size(if (i == behind) 22.dp else 16.dp).clip(CircleShape).background(color)
                                .border(2.dp, if (behind == 2) Color(0xFF191815) else Color(0xFFF1EEE6), CircleShape))
                        }
                    }
                }
            }
        }
        val options: @Composable ColumnScope.() -> Unit = {
            val pages = Page.of(look)
            val shown = if (page in pages) page else pages.first()
            Tabs(pages.map { stringResource(it.label(look.kind)) }, pages.indexOf(shown), Modifier.padding(top = 14.dp, bottom = 2.dp)) { page = pages[it] }

            // Every page starts at its top
            key(shown) { CompositionLocalProvider(LocalPanel provides look.kind.colours.second) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 28.dp)
                ) {
                    val side = Modifier.padding(horizontal = 16.dp)
                    when (shown) {
                        Page.CONTENT -> Column(side) {
                            when (look.kind) {
                                Kind.PHOTO -> PhotoChoice(look, onPaint = { painting = it }) { set(it) }
                                Kind.QUOTE -> Panel { WordsChoice(look) { set(it) } }
                                Kind.COUNTDOWN -> DayChoice(look, minute) { set(it) }
                                Kind.MUTE, Kind.CAMERA, Kind.TORCH, Kind.ALARM, Kind.CALC, Kind.TIDE -> Panel { TapChoice(look) { set(it) } }
                                else -> Panel { AppChoice(look.apps) { set(look.copy(apps = it)) } }
                            }
                        }
                        Page.SHAPE -> {
                            if (look.kind.isButton) Panel(side) { Sized(stringResource(R.string.size), look.zoom, Look.SMALLEST..1f) { set(look.copy(zoom = it)) } }
                            if (look.usesShape) Pictures(null, look.shapes, look.drawnShape, minute, { look.copy(shape = it) }, grid = true) { set(look.copy(shape = it)) }
                        }
                        Page.DESIGN -> Designs(look, minute, onPaint = { painting = it }) { set(it) }
                        Page.COLOUR -> Column(side, verticalArrangement = Arrangement.spacedBy(14.dp)) { ColourPage(look) { set(it) } }
                        Page.MORE -> Column(side, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (movable) ClockPlace(look) { set(it) }
                            if (Page.hasMore(look)) MorePage(look) { set(it) }
                            if (look.kind.canOpen) Panel { OpenChoice(look) { set(look.copy(opens = it)) } }
                        }
                    }
                }
            } }
        }
        if (beside) Row(Modifier.weight(1f)) {
            preview(Modifier.weight(1f))
            Column(Modifier.weight(1f), content = options)
        } else {
            preview(Modifier)
            options()
        }
    }
}

/** The pages under the preview. What the widget is about comes first. */
private enum class Page {
    CONTENT, DESIGN, SHAPE, COLOUR, MORE;

    fun label(kind: Kind) = when (this) {
        CONTENT -> when (kind) {
            Kind.PHOTO -> R.string.page_photo
            Kind.QUOTE -> R.string.page_words
            Kind.COUNTDOWN -> R.string.page_day
            Kind.MUTE, Kind.CAMERA, Kind.TORCH, Kind.ALARM, Kind.CALC, Kind.TIDE -> R.string.page_tap
            else -> R.string.apps
        }
        DESIGN -> if (kind == Kind.TYPE) R.string.font else R.string.page_design
        SHAPE -> if (kind.isButton) R.string.size else R.string.page_shape
        COLOUR -> R.string.colour
        MORE -> R.string.more
    }

    companion object {
        fun of(look: Look) = buildList {
            if (look.kind.acts || look.kind in listOf(Kind.PHOTO, Kind.QUOTE, Kind.COUNTDOWN, Kind.ASK)) add(CONTENT)
            if (Look.designs(look.kind).size > 1) add(DESIGN)
            if (look.usesShape || look.kind.isButton) add(SHAPE)
            if (look.usesFirst || look.usesSecond || look.usesBack || look.canHideCard) add(COLOUR)
            if (hasMore(look) || look.kind.canOpen) add(MORE)
        }

        /** Something for [MorePage] to show, besides what a tap does */
        fun hasMore(look: Look) = look.usesHours || (look.isLoop && Build.VERSION.SDK_INT >= 31) || look.kind in listOf(Kind.STAR, Kind.MOON, Kind.ASK) || look.hasLevels
    }
}

@Composable
private fun Designs(look: Look, minute: Long, onPaint: (String) -> Unit, set: (Look) -> Unit) {
    val photoClock = look.kind == Kind.PHOTO && look.style == "clock"
    val styles = Look.designs(look.kind)
    // With more to choose below, one row is enough
    if (styles.size > 1) Pictures(if (photoClock) stringResource(R.string.frame) else null, styles, look.style, minute,
        { look.copy(style = it, layout = if (look.isReflection) "stacked" else look.layout) }, grid = !photoClock) { set(look.copy(style = it)) }
    if (look.kind == Kind.TYPE) Pictures(stringResource(R.string.layout), TypeFonts.layouts, look.layout, minute, { look.copy(layout = it) }) { set(look.copy(layout = it)) }
    if (look.kind == Kind.QUOTE && look.style == "big") Pictures(stringResource(R.string.pattern), QuoteRenderer.PATTERNS, look.layout, minute, { look.copy(layout = it) }) { set(look.copy(layout = it)) }
    if (photoClock) {
        Pictures(stringResource(R.string.clock), PhotoRenderer.CLOCKS, look.layout, minute, { look.copy(layout = it) }) { set(look.copy(layout = it)) }
        if (look.layout == "depth" && Photos.unpainted(look).isNotEmpty())
            Panel(Modifier.padding(horizontal = 16.dp)) { PaintButton(look, onPaint) }
        if (look.layout != "dial") Pictures(stringResource(R.string.font), PhotoRenderer.FONTS, look.font, minute, { look.copy(font = it) }) { set(look.copy(font = it)) }
        if (look.layout == "stacked" || look.layout == "duo")
            Pictures(stringResource(R.string.look_of_photo), PhotoRenderer.PATTERNS, look.pattern, minute, { look.copy(pattern = it) }) { set(look.copy(pattern = it)) }
    }
}

/** [wallpaper], or a lighter or darker one if the card has about the same colour and couldn't be seen on it. */
private fun stage(look: Look, wallpaper: Color): Color {
    val card = ColorUtils.setAlphaComponent(look.back, 255)
    if (!look.card || ColorUtils.calculateContrast(card, wallpaper.toArgb()) >= 1.3) return wallpaper
    return lerp(wallpaper, if (ColorUtils.calculateLuminance(card) < 0.4) Color.White else Color.Black, 0.22f)
}

/** What the two colours of a clock are for, where that isn't clear by itself. */
private val CLOCK_COLOURS: Map<String, Pair<Int, Int?>> = mapOf(
    "over" to (R.string.colour_hours to R.string.colour_minutes), "sun" to (R.string.colour_sun to R.string.colour_time),
    "stairs" to (R.string.colour_stairs to R.string.colour_time), "echo" to (R.string.colour_past to R.string.colour_now),
    "line" to (R.string.colour_dot to R.string.colour_line), "pocket" to (R.string.colour_console to null), "bricks" to (R.string.colour_paddle to null))

@Composable
private fun ColourPage(look: Look, set: (Look) -> Unit) {
    if (look.usesFirst || look.usesSecond) Panel {
        val paper = look.kind == Kind.STAR || (look.kind == Kind.QUOTE && look.style in listOf("editorial", "card"))
        val names = if (look.kind == Kind.CLOCK) CLOCK_COLOURS[look.style] else null
        if (look.usesFirst) Colours(stringResource(names?.first ?: if (paper) R.string.colour_paper else if (look.usesSecond) R.string.colour_first else R.string.colour), COLOURS, look.first) { set(look.copy(first = it)) }
        if (look.usesSecond) Colours(stringResource(names?.second ?: if (look.kind == Kind.STAR) R.string.colour_light else R.string.colour_second), COLOURS, look.second) { set(look.copy(second = it)) }
    }
    if (look.canSeeThrough || look.canHideCard || look.usesBack) Panel {
        if (look.canSeeThrough) Choice(stringResource(R.string.background), listOf("solid" to R.string.background_solid, "see" to R.string.background_see, "none" to R.string.background_none),
            if (!look.card) "none" else if (look.seeThrough) "see" else "solid") {
                val changed = look.copy(card = it != "none", seeThrough = it == "see")
                // Straight on the wallpaper, a dark man, icon or battery would be lost on most of them
                val lost = (look.isLoop || look.kind.acts || look.kind == Kind.BATTERY) && look.card && !changed.card && ColorUtils.calculateLuminance(look.first) < 0.1
                set(if (lost) changed.copy(first = Look.CREAM) else changed)
            }
        else if (look.canHideCard) Toggle(stringResource(R.string.background), look.card) { set(look.copy(card = it)) }
        if (look.usesBack) Colours(stringResource(R.string.background_colour), BACKS, look.back) { set(look.copy(back = it)) }
    }
}

private val TAPS = mapOf(Kind.CALC to R.string.tap_calc, Kind.ALARM to R.string.tap_alarm, Kind.TIDE to R.string.tap_tide,
    Kind.TORCH to R.string.tap_torch, Kind.MUTE to R.string.tap_mute, Kind.CAMERA to R.string.tap_camera)

/** What a tap does, for the widgets that do something. */
@Composable
private fun TapChoice(look: Look, set: (Look) -> Unit) {
    Text(stringResource(TAPS.getValue(look.kind)), fontFamily = Serif, fontSize = 27.sp, lineHeight = 31.sp, color = MaterialTheme.colorScheme.onBackground)
    if (look.kind == Kind.CALC) {
        Hint(stringResource(R.string.tap_calc_keys))
        Hint(stringResource(R.string.tap_calc_change))
        return
    }
    if (look.kind == Kind.ALARM) Hint(stringResource(R.string.tap_alarm_about))
    else if (look.kind == Kind.TIDE) Hint(stringResource(R.string.tap_tide_about))
    else if (look.kind == Kind.TORCH) Hint(stringResource(R.string.tap_torch_about))
    else if (look.kind == Kind.MUTE) {
        Choice(stringResource(R.string.tap_mute_what), Sound.CHOICES, look.action) { set(look.copy(action = it)) }
        Hint(
            stringResource(
                when (look.action) {
                    Sound.MEDIA -> R.string.tap_mute_media
                    Sound.RINGTONE -> R.string.tap_mute_ringtone
                    else -> R.string.tap_mute_all
                }
            )
        )
    } else Choice(stringResource(R.string.tap_camera_what), listOf("photo" to R.string.camera_photos, "video" to R.string.camera_videos), look.action) { set(look.copy(action = it)) }
    Hint(stringResource(R.string.tap_change_later))
}

@Composable
private fun MorePage(look: Look, set: (Look) -> Unit) = Panel {
    if (look.isLoop) {
        Choice(stringResource(R.string.loop_hand), listOf("second" to R.string.loop_second, "minute" to R.string.loop_minute), if (look.seconds) "second" else "minute") { set(look.copy(seconds = it == "second")) }
        Hint(if (look.seconds) stringResource(R.string.loop_second_about) else stringResource(R.string.loop_minute_about))
    }
    if (look.kind == Kind.ASK) Toggle(stringResource(R.string.one_colour_icons), look.oneColour) { set(look.copy(oneColour = it)) }
    if (look.hasLevels) {
        Toggle(stringResource(R.string.levels), look.levels) { set(look.copy(levels = it)) }
        Hint(stringResource(R.string.levels_about))
    }
    if (look.kind == Kind.CLOCK && look.style == "segments") {
        Choice(stringResource(R.string.bars), listOf("thin" to R.string.bars_thin, "normal" to R.string.bars_normal, "bold" to R.string.bars_bold), look.bars) { set(look.copy(bars = it)) }
        Toggle(stringResource(R.string.slanted), look.slant) { set(look.copy(slant = it)) }
        Toggle(stringResource(R.string.show_date), look.dated) { set(look.copy(dated = it)) }
    }
    if (look.kind == Kind.TYPE) Toggle(stringResource(R.string.outline_digits), look.outline) { set(look.copy(outline = it)) }
    if (look.kind == Kind.STAR) {
        if (!look.isReflection) Toggle(stringResource(R.string.show_time), look.time) { set(look.copy(time = it)) }
        Toggle(stringResource(R.string.reflection), look.isReflection) { set(look.copy(layout = if (it) "water" else "stacked")) }
        if (look.isReflection) Hint(stringResource(R.string.reflection_about))
    }
    if (look.kind == Kind.MOON) Toggle(stringResource(R.string.show_phase), look.moonName) { set(look.copy(moonName = it)) }
    if (look.canGlow) Toggle(stringResource(R.string.glow), look.glow) { set(look.copy(glow = it)) }
    else if (look.kind == Kind.MOON) Hint(stringResource(R.string.glow_about))
    if (look.canBeCool) Toggle(stringResource(R.string.cool_light), look.cool) { set(look.copy(cool = it)) }
    if (look.usesHemisphere) Choice(stringResource(R.string.seen_from), listOf("north" to R.string.north, "south" to R.string.south),
        if (look.south) "south" else "north") { set(look.copy(south = it == "south")) }
    if (look.usesHours) Choice(stringResource(R.string.time), listOf(Look.HOURS_PHONE to R.string.same_as_phone, Look.HOURS_12 to R.string.hours_12, Look.HOURS_24 to R.string.hours_24),
        look.hours) { set(look.copy(hours = it)) }
}

/** A choice shown as small pictures of the widget itself, in the colours picked so far: in one row, or as a [grid] like on the first page. */
@Composable
private fun Pictures(
    title: String?, options: List<Pair<String, Int>>, chosen: String, minute: Long, look: (String) -> Look, grid: Boolean = false, onPick: (String) -> Unit
) {
    Column {
        if (title != null) Box(Modifier.padding(horizontal = 20.dp)) { Title(title) }
        if (grid) {
            val across = if (look(options[0].first).kind.wide) 2 else 3
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.chunked(across).forEach { row ->
                    Row {
                        row.forEach { (key, label) -> Picture(look(key), stringResource(label), key == chosen, minute, Modifier.weight(1f)) { onPick(key) } }
                        repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            return@Column
        }
        // Starts at the chosen one, so it is never hidden
        val start = rememberLazyListState((options.indexOfFirst { it.first == chosen } - 1).coerceAtLeast(0))
        LazyRow(state = start, contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(options, key = { it.first }) { (key, label) ->
                val l = look(key)
                Picture(l, stringResource(label), key == chosen, minute, Modifier.width(if (l.kind.wide) 194.dp else 122.dp)) { onPick(key) }
            }
        }
    }
}

/** One of them, with its name. The chosen one has a ring. */
@Composable
internal fun Picture(look: Look, label: String, on: Boolean, minute: Long, modifier: Modifier = Modifier, ratio: Float? = null, onPick: () -> Unit) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.clip(RoundedCornerShape(26.dp)).selectable(on, role = Role.RadioButton, onClick = onPick).padding(4.dp)
) {
    Box(Modifier.border(3.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(26.dp)).padding(6.dp)) {
        WidgetPreview(look, minute, null, Modifier.fillMaxWidth(), Shape(ratio ?: if (look.kind == Kind.ASK) 4f else if (look.kind.wide) 2f else if (look.kind == Kind.CALC) 0.86f else 1f),
            behind = if (look.standsAlone() && !look.seeThrough) null else stage(look, look.kind.colours.first), pad = 5.dp, size = 300)
    }
    Text(label, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
        color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp))
}
