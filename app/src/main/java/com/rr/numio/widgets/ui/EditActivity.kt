package com.rr.numio.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.LookStore
import com.rr.numio.widgets.R
import com.rr.numio.widgets.WidgetUpdater
import com.rr.numio.widgets.draw.TypeFonts

/** Changes one placed widget. Nothing is saved until Save, and other widgets are never touched. */
class EditActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        enableEdgeToEdge()
        setContent {
            WidgetsTheme {
                Editor(start, placedShape(this, id, kind), onBack = { finish() }, onSave = { look ->
                    LookStore.save(this, id, look)
                    WidgetUpdater.updateAllAsync(this)
                    setResult(RESULT_OK, result)
                    finish()
                })
            }
        }
    }
}

private val COLOURS = listOf(
    0xFFFFC21A to "Amber", 0xFFFF7A5C to "Coral", 0xFFF2A7BE to "Pink", 0xFFB9A3F0 to "Lavender",
    0xFF4C7DFF to "Cobalt", 0xFFA8C8E8 to "Moonlight", 0xFF6FD3D6 to "Teal", 0xFF7FB069 to "Leaf green",
    0xFFF1EEE6 to "Cream", 0xFFFFFFFF to "White", 0xFF191815 to "Ink"
)
private val BACKS = listOf(
    0xFF1D1D25 to "Night", 0xFF0F0F0E to "Black", 0xFFF1EEE6 to "Cream", 0xFF1F3A8A to "Cobalt",
    0xFF24452F to "Forest", 0xFF7A2E2A to "Brick", 0xFF4A3B73 to "Plum", 0xFFFFC21A to "Amber"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(start: Look, shape: Shape, onBack: () -> Unit, onSave: (Look) -> Unit) {
    // Kept as text so it survives turning the phone
    var json by rememberSaveable { mutableStateOf(start.toJson()) }
    val look = Look.fromJson(json) ?: start
    fun set(l: Look) { json = l.toJson() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(look.kind.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
            Button(onClick = { onSave(look) }, modifier = Modifier.padding(end = 8.dp)) { Text("Save") }
        }

        // The preview stays in view while the options scroll
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            WidgetPreview(look, rememberMinute(), "Preview",
                if (shape.ratio > 1.3f) Modifier.fillMaxWidth() else Modifier.width(if (shape.ratio < 0.85f) 170.dp else 210.dp), shape)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            if (look.kind == Kind.ASK) AppChoice(look.apps) { set(look.copy(apps = it)) }
            if (Look.styles(look.kind).size > 1) Choice(if (look.kind == Kind.TYPE) "Font" else "Design", Look.styles(look.kind), look.style) { set(look.copy(style = it)) }
            if (look.kind == Kind.TYPE) {
                Choice("Layout", TypeFonts.layouts, look.layout) { set(look.copy(layout = it)) }
            }
            if (look.usesFirst) Colours(if (look.usesSecond) "First colour" else "Colour", COLOURS, look.first) { set(look.copy(first = it)) }
            if (look.usesSecond) Colours("Second colour", COLOURS, look.second) { set(look.copy(second = it)) }
            if (look.canSeeThrough) {
                Choice("Background", listOf("solid" to "Solid", "see" to "See-through", "none" to "None"),
                    if (!look.card) "none" else if (look.seeThrough) "see" else "solid") {
                    set(look.copy(card = it != "none", seeThrough = it == "see"))
                }
            } else if (look.canHideCard) Toggle("Background", look.card) { set(look.copy(card = it)) }
            if (look.usesBack) Colours("Background colour", BACKS, look.back) { set(look.copy(back = it)) }
            if (look.usesShape) {
                Choice("Shape", look.shapes, look.drawnShape) { set(look.copy(shape = it)) }
            }
            if (look.kind == Kind.TYPE) Toggle("Outline digits", look.outline) { set(look.copy(outline = it)) }
            if (look.kind == Kind.ASK) Toggle("One-colour icons", look.oneColour) { set(look.copy(oneColour = it)) }
            if (look.kind == Kind.MOON) Toggle("Show the phase name", look.moonName) { set(look.copy(moonName = it)) }
            if (look.canGlow) Toggle("Glow", look.glow) { set(look.copy(glow = it)) }
            if (look.canBeCool) Toggle("Cool light", look.cool) { set(look.copy(cool = it)) }
            if (look.usesHemisphere) {
                Choice("Seen from", listOf("north" to "Northern half", "south" to "Southern half"), if (look.south) "south" else "north") {
                    set(look.copy(south = it == "south"))
                }
            }
            if (look.usesHours) {
                Choice("Time", listOf(Look.HOURS_PHONE to "Same as phone", Look.HOURS_12 to "12-hour", Look.HOURS_24 to "24-hour"),
                    look.hours) { set(look.copy(hours = it)) }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 6.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choice(title: String, options: List<Pair<String, String>>, chosen: String, onPick: (String) -> Unit) {
    Column {
        Title(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (key, label) ->
                FilterChip(selected = key == chosen, onClick = { onPick(key) }, label = { Text(label) })
            }
        }
    }
}

@Composable
private fun Toggle(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange)
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Colours(title: String, options: List<Pair<Long, String>>, chosen: Int, onPick: (Int) -> Unit) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val custom = options.none { it.first.toInt() == chosen }
    Column {
        Title(title)
        FlowRow {
            options.forEach { (value, label) ->
                Swatch(value.toInt(), label, value.toInt() == chosen) { onPick(value.toInt()) }
            }
            if (custom) Swatch(chosen, "Your colour", true) { typing = true }
            TextButton(onClick = { typing = true }) { Text("Other", color = MaterialTheme.colorScheme.tertiary) }
        }
    }
    if (typing) HexDialog(chosen, onClose = { typing = false }) { typing = false; onPick(it) }
}

@Composable
private fun Swatch(color: Int, label: String, chosen: Boolean, onPick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).selectable(chosen, role = Role.RadioButton, onClick = onPick)
            .semantics { contentDescription = label }
    ) {
        val ring = if (chosen) MaterialTheme.colorScheme.onBackground else Color.Transparent
        Box(Modifier.size(44.dp).border(2.dp, ring, CircleShape))
        Box(Modifier.size(34.dp).clip(CircleShape).background(Color(color))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}

/** "#FFC21A" or "FFC21A" to a solid colour, or null. */
internal fun parseHex(text: String): Int? {
    val t = text.trim().removePrefix("#")
    if (t.length != 6 || t.any { it.digitToIntOrNull(16) == null }) return null
    return (0xFF000000 or t.toLong(16)).toInt()
}

@Composable
private fun HexDialog(start: Int, onClose: () -> Unit, onPick: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("%06X".format(start and 0xFFFFFF)) }
    val color = parseHex(text)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Colour code") },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(color?.let { Color(it) } ?: Color.Transparent)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                OutlinedTextField(text, { text = it.take(7) }, singleLine = true, isError = color == null,
                    label = { Text("Like FFC21A") })
            }
        },
        confirmButton = { TextButton(onClick = { color?.let(onPick) }, enabled = color != null) { Text("Use") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
