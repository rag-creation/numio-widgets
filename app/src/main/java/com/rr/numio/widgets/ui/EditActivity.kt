package com.rr.numio.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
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
class EditActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Photos.editing(true)
        val new = Look.fromJson(intent.getStringExtra(NEW))
        if (new != null) {
            setContent {
                WidgetsTheme {
                    Editor(new, Shape(if (new.kind == Kind.ASK) 4.6f else if (new.kind.wide) 2f else if (new.kind.isButton) 1f else if (new.kind == Kind.CALC) 0.86f else 0.8f), "Add", onBack = { finish() }) {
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
                Editor(start, placedShape(this, id, kind), "Save", onBack = { finish() }) { look ->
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
private val BEHIND = listOf(Color(0xFF14213A) to "Dark wallpaper", Color(0xFFDCE3DC) to "Light wallpaper", Color(0xFF8A5A44) to "Warm wallpaper")

@Composable
private fun Editor(start: Look, shape: Shape, action: String, onBack: () -> Unit, onDone: (Look) -> Unit) {
    // Kept as text so it survives turning the phone
    var json by rememberSaveable { mutableStateOf(start.toJson()) }
    var page by rememberSaveable { mutableStateOf(Page.of(start).first()) }
    var behind by rememberSaveable { mutableIntStateOf(0) }
    val look = Look.fromJson(json) ?: start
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
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(Showcase.title(look), fontFamily = Serif, fontSize = 26.sp, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
            Button(onClick = { onDone(look) }, shape = LeafShape, modifier = Modifier.padding(end = 8.dp)) {
                Text(action, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // The preview stays in view while the options scroll
        val movable = look.kind == Kind.PHOTO && look.style == "clock" && look.layout == "depth"
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(if (typing) 140.dp else 270.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 46.dp, bottomEnd = 10.dp, bottomStart = 46.dp))
                .background(stage(look, BEHIND[behind].first))
                .then(if (!movable) Modifier else Modifier.pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val now = Look.fromJson(json) ?: return@detectTransformGestures
                        set(now.copy(place = (now.place + pan.y / (this.size.height * 0.5f)).coerceIn(0f, 1f), size = (now.size * zoom).coerceIn(0.3f, 1f)))
                    }
                })
        ) {
            val size = if (shape.ratio > 1.3f) Modifier.fillMaxWidth().padding(horizontal = if (typing) 70.dp else 46.dp) else Modifier.height(if (typing) 116.dp else 236.dp)
            WidgetPreview(look, minute, "Preview", size.align(Alignment.Center), shape, behind = null, size = 560)
            if (!typing) Column(Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                BEHIND.forEachIndexed { i, (color, name) ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 40.dp, height = 36.dp)
                        .selectable(i == behind, role = Role.RadioButton, onClick = { behind = i }).semantics { contentDescription = name }) {
                        Box(Modifier.size(if (i == behind) 22.dp else 16.dp).clip(CircleShape).background(color)
                            .border(2.dp, if (behind == 1) Color(0xFF191815) else Color(0xFFF1EEE6), CircleShape))
                    }
                }
            }
        }

        val pages = Page.of(look)
        val shown = if (page in pages) page else pages.first()
        Tabs(pages.map { it.label(look.kind) }, pages.indexOf(shown), Modifier.padding(top = 14.dp, bottom = 2.dp)) { page = pages[it] }

        // Every page starts at its top
        key(shown) {
            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 28.dp)
            ) {
                val side = Modifier.padding(horizontal = 16.dp)
                when (shown) {
                    Page.CONTENT -> Column(side) {
                        when (look.kind) {
                            Kind.PHOTO -> PhotoChoice(look, onPaint = { painting = it }) { set(it) }
                            Kind.QUOTE -> Panel { WordsChoice(look) { set(it) } }
                            Kind.COUNTDOWN -> Panel { DayChoice(look) { set(it) } }
                            Kind.MUTE, Kind.CAMERA, Kind.TORCH, Kind.ALARM, Kind.CALC, Kind.TIDE -> Panel { TapChoice(look) { set(it) } }
                            else -> Panel { AppChoice(look.apps) { set(look.copy(apps = it)) } }
                        }
                    }
                    Page.DESIGN -> Designs(look, minute, onPaint = { painting = it }) { set(it) }
                    Page.COLOUR -> Column(side, verticalArrangement = Arrangement.spacedBy(14.dp)) { ColourPage(look) { set(it) } }
                    Page.MORE -> Column(side, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (movable) ClockPlace(look) { set(it) }
                        MorePage(look) { set(it) }
                    }
                }
            }
        }
    }
}

/** The pages under the preview. What the widget is about comes first. */
private enum class Page {
    CONTENT, DESIGN, COLOUR, MORE;

    fun label(kind: Kind) = when (this) {
        CONTENT -> when (kind) { Kind.PHOTO -> "Photo"; Kind.QUOTE -> "Words"; Kind.COUNTDOWN -> "Day"; Kind.MUTE, Kind.CAMERA, Kind.TORCH, Kind.ALARM, Kind.CALC, Kind.TIDE -> "Tap"; else -> "Apps" }
        DESIGN -> "Design"
        COLOUR -> "Colour"
        MORE -> "More"
    }

    companion object {
        fun of(look: Look) = buildList {
            if (look.kind.acts || look.kind in listOf(Kind.PHOTO, Kind.QUOTE, Kind.COUNTDOWN, Kind.ASK)) add(CONTENT)
            // The calculator, for one, has nothing to choose there
            if (Look.styles(look.kind).size > 1 || look.usesShape || look.kind.isButton) add(DESIGN)
            if (look.usesFirst || look.usesSecond || look.usesBack || look.canHideCard) add(COLOUR)
            if (look.usesHours || (look.isLoop && Build.VERSION.SDK_INT >= 31) || look.kind in listOf(Kind.STAR, Kind.MOON, Kind.ASK)) add(MORE)
        }
    }
}

@Composable
private fun Designs(look: Look, minute: Long, onPaint: (String) -> Unit, set: (Look) -> Unit) {
    val photoClock = look.kind == Kind.PHOTO && look.style == "clock"
    val styles = Look.styles(look.kind)
    if (styles.size > 1) Pictures(if (look.kind == Kind.TYPE) "Font" else if (look.kind == Kind.PHOTO) "Frame" else "Design", styles, look.style, minute,
        { look.copy(style = it, layout = if (look.isReflection) "stacked" else look.layout) }) { set(look.copy(style = it)) }
    if (look.kind == Kind.TYPE) Pictures("Layout", TypeFonts.layouts, look.layout, minute, { look.copy(layout = it) }) { set(look.copy(layout = it)) }
    if (look.kind == Kind.QUOTE && look.style == "big") Pictures("Pattern", QuoteRenderer.PATTERNS, look.layout, minute, { look.copy(layout = it) }) { set(look.copy(layout = it)) }
    if (photoClock) {
        Pictures("Clock", PhotoRenderer.CLOCKS, look.layout, minute, { look.copy(layout = it) }) { set(look.copy(layout = it)) }
        if (look.layout == "depth" && Photos.unpainted(look).isNotEmpty())
            Panel(Modifier.padding(horizontal = 16.dp)) { PaintButton(look, onPaint) }
        if (look.layout != "dial") Pictures("Font", PhotoRenderer.FONTS, look.font, minute, { look.copy(font = it) }) { set(look.copy(font = it)) }
        if (look.layout == "stacked" || look.layout == "duo")
            Pictures("Look of the photo", PhotoRenderer.PATTERNS, look.pattern, minute, { look.copy(pattern = it) }) { set(look.copy(pattern = it)) }
    }
    if (look.kind.isButton) Panel(Modifier.padding(horizontal = 16.dp)) { Sized("Size", look.zoom, Look.SMALLEST..1f) { set(look.copy(zoom = it)) } }
    if (look.usesShape) Pictures("Shape", look.shapes, look.drawnShape, minute, { look.copy(shape = it) }) { set(look.copy(shape = it)) }
}

/** [wallpaper], or a lighter or darker one if the card has about the same colour and couldn't be seen on it. */
private fun stage(look: Look, wallpaper: Color): Color {
    val card = ColorUtils.setAlphaComponent(look.back, 255)
    if (!look.card || ColorUtils.calculateContrast(card, wallpaper.toArgb()) >= 1.3) return wallpaper
    return lerp(wallpaper, if (ColorUtils.calculateLuminance(card) < 0.4) Color.White else Color.Black, 0.22f)
}

/** What the two colours of a clock are for, where that isn't clear by itself. */
private val CLOCK_COLOURS = mapOf("over" to ("Hours" to "Minutes"), "sun" to ("Sun and moon" to "Time"), "stairs" to ("Stairs" to "Time"),
    "echo" to ("Past minutes" to "Time now"), "line" to ("Dot" to "Line"))

@Composable
private fun ColourPage(look: Look, set: (Look) -> Unit) {
    if (look.usesFirst || look.usesSecond) Panel {
        val paper = look.kind == Kind.STAR || (look.kind == Kind.QUOTE && look.style in listOf("editorial", "card"))
        val names = if (look.kind == Kind.CLOCK) CLOCK_COLOURS[look.style] else null
        if (look.usesFirst) Colours(names?.first ?: if (paper) "Paper" else if (look.usesSecond) "First colour" else "Colour", COLOURS, look.first) { set(look.copy(first = it)) }
        if (look.usesSecond) Colours(names?.second ?: if (look.kind == Kind.STAR) "Light" else "Second colour", COLOURS, look.second) { set(look.copy(second = it)) }
    }
    if (look.canSeeThrough || look.canHideCard || look.usesBack) Panel {
        if (look.canSeeThrough) Choice("Background", listOf("solid" to "Solid", "see" to "See-through", "none" to "None"),
            if (!look.card) "none" else if (look.seeThrough) "see" else "solid") {
                val changed = look.copy(card = it != "none", seeThrough = it == "see")
                // Straight on the wallpaper, a dark man or icon would be lost on most of them
                val lost = (look.isLoop || look.kind.acts) && look.card && !changed.card && ColorUtils.calculateLuminance(look.first) < 0.1
                set(if (lost) changed.copy(first = Look.CREAM) else changed)
            }
        else if (look.canHideCard) Toggle("Background", look.card) { set(look.copy(card = it)) }
        if (look.usesBack) Colours("Background colour", BACKS, look.back) { set(look.copy(back = it)) }
    }
}

/** What a tap does, for the widgets that do something. */
@Composable
private fun TapChoice(look: Look, set: (Look) -> Unit) {
    if (look.kind == Kind.CALC) {
        Hint("Tap the keys to do a sum, right on your home screen. ( ) opens a bracket and closes it again. Each calculator remembers its own sum.")
        Hint("To change this widget later, tap the number above the keys.")
        return
    }
    if (look.kind == Kind.ALARM) Hint("A tap opens your clock app. The alarm you set there shows up here by itself.")
    else if (look.kind == Kind.TIDE) Hint("A tap opens the game. You move the sea, not the boat: hold to raise the water, let go to lower it. Your best run stays on the widget.")
    else if (look.kind == Kind.TORCH) Hint("A tap turns the light on, and another tap turns it off. The widget is bright while the light is on.")
    else if (look.kind == Kind.MUTE) {
        Choice("Turns off and on", Sound.CHOICES, look.action) { set(look.copy(action = it)) }
        Hint(
            when (look.action) {
                Sound.MEDIA -> "Music, videos and games go quiet. The phone still rings."
                Sound.RINGTONE -> "The phone vibrates instead of ringing. Music and videos still play."
                else -> "Music, videos and games go quiet, and the phone vibrates instead of ringing."
            } + " Alarms always ring."
        )
    } else Choice("Opens the camera for", listOf("photo" to "Photos", "video" to "Videos"), look.action) { set(look.copy(action = it)) }
    Hint("To change this widget later, open this app and tap it under \u201cOn your home screen\u201d.")
}

@Composable
private fun MorePage(look: Look, set: (Look) -> Unit) = Panel {
    if (look.isLoop) {
        Choice("He holds on to", listOf("second" to "Second hand", "minute" to "Minute hand"), if (look.seconds) "second" else "minute") { set(look.copy(seconds = it == "second")) }
        Hint(if (look.seconds) "He goes around once a minute, with a new pose every second." else "He hangs, walks and climbs, with a new pose every minute.")
    }
    if (look.kind == Kind.ASK) Toggle("One-colour icons", look.oneColour) { set(look.copy(oneColour = it)) }
    if (look.kind == Kind.TYPE) Toggle("Outline digits", look.outline) { set(look.copy(outline = it)) }
    if (look.kind == Kind.STAR) {
        if (!look.isReflection) Toggle("Show the time", look.time) { set(look.copy(time = it)) }
        Toggle("Reflection for water", look.isReflection) { set(look.copy(layout = if (it) "water" else "stacked")) }
        if (look.isReflection) Hint("The star upside down in water. Put it under a normal star.")
    }
    if (look.kind == Kind.MOON) Toggle("Show the phase name", look.moonName) { set(look.copy(moonName = it)) }
    if (look.canGlow) Toggle("Glow", look.glow) { set(look.copy(glow = it)) }
    else if (look.kind == Kind.MOON) Hint("For a glowing moon, set the background to None.")
    if (look.canBeCool) Toggle("Cool light", look.cool) { set(look.copy(cool = it)) }
    if (look.usesHemisphere) Choice("Seen from", listOf("north" to "Northern half", "south" to "Southern half"),
        if (look.south) "south" else "north") { set(look.copy(south = it == "south")) }
    if (look.usesHours) Choice("Time", listOf(Look.HOURS_PHONE to "Same as phone", Look.HOURS_12 to "12-hour", Look.HOURS_24 to "24-hour"),
        look.hours) { set(look.copy(hours = it)) }
}

/** A choice shown as small pictures of the widget itself, in the colours picked so far. */
@Composable
private fun Pictures(
    title: String, options: List<Pair<String, String>>, chosen: String, minute: Long, look: (String) -> Look, onPick: (String) -> Unit
) {
    Column {
        Box(Modifier.padding(horizontal = 16.dp)) { Title(title) }
        // Starts at the chosen one, so it is never hidden
        val start = rememberLazyListState((options.indexOfFirst { it.first == chosen } - 1).coerceAtLeast(0))
        LazyRow(state = start, contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(options, key = { it.first }) { (key, label) ->
                val on = key == chosen
                val l = look(key)
                val width = if (l.kind.wide) 176.dp else 100.dp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(22.dp)).selectable(on, role = Role.RadioButton, onClick = { onPick(key) }).padding(4.dp)
                ) {
                    Box(Modifier.border(2.5.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(20.dp)).padding(5.dp)) {
                        WidgetPreview(l, minute, null, Modifier.width(width), Shape(if (l.kind == Kind.ASK) 4f else if (l.kind.wide) 2f else if (l.kind == Kind.CALC) 0.86f else 1f),
                            behind = if (l.standsAlone() && !l.seeThrough) null else BEHIND[0].first, pad = 4.dp, size = 240)
                    }
                    Text(label, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}
