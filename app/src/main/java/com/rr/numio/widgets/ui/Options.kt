package com.rr.numio.widgets.ui

import com.rr.numio.widgets.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// The controls of the editor.

internal val COLOURS = listOf(
    0xFFFFC21A to R.string.colour_name_amber, 0xFFFFD66B to R.string.colour_name_lamplight, 0xFFE0342B to R.string.colour_name_red, 0xFFFF7A5C to R.string.colour_name_coral, 0xFFF2A7BE to R.string.colour_name_pink, 0xFFB9A3F0 to R.string.colour_name_lavender,
    0xFF4C7DFF to R.string.colour_name_cobalt, 0xFFA8C8E8 to R.string.colour_name_moonlight, 0xFF6FD3D6 to R.string.colour_name_teal, 0xFF7FB069 to R.string.colour_name_leaf_green,
    0xFFF1EEE6 to R.string.colour_name_cream, 0xFFFFFFFF to R.string.colour_name_white, 0xFF191815 to R.string.colour_name_ink
)
internal val BACKS = listOf(
    0xFF1D1D25 to R.string.colour_name_night, 0xFF14213A to R.string.colour_name_navy, 0xFF0F0F0E to R.string.colour_name_black, 0xFFF1EEE6 to R.string.colour_name_cream, 0xFF1F3A8A to R.string.colour_name_cobalt,
    0xFF24452F to R.string.colour_name_forest, 0xFF7A2E2A to R.string.colour_name_brick, 0xFF4A3B73 to R.string.colour_name_plum, 0xFFFFC21A to R.string.colour_name_amber
)

/** Keeps things together that belong together, in one of the colours of the first page. Everything on it is cream or amber. */
@Composable
internal fun Panel(modifier: Modifier = Modifier, color: Color = LocalPanel.current, content: @Composable ColumnScope.() -> Unit) {
    val cream = Color(0xFFF1EEE6)
    val amber = Color(0xFFFFC21A)
    val scheme = darkColorScheme(
        primary = amber, onPrimary = Color(0xFF1A1400), secondaryContainer = amber, onSecondaryContainer = Color(0xFF1A1400), tertiary = amber,
        background = color, onBackground = cream, surface = color, onSurface = cream,
        surfaceVariant = cream.copy(alpha = 0.13f).compositeOver(color), onSurfaceVariant = cream.copy(alpha = 0.8f).compositeOver(color),
        outline = cream.copy(alpha = 0.32f).compositeOver(color), surfaceContainerHigh = Color(0xFF1D1C1A)
    )
    MaterialTheme(colorScheme = scheme) {
        Column(
            modifier.fillMaxWidth().clip(PanelShape)
                .background(color).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content
        )
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) =
    Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

/** A slider with its value beside the name. */
@Composable
internal fun Sized(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) = Column {
    val part = (value - range.start) / (range.endInclusive - range.start)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Text("${(part * 100).roundToInt()}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Slider(value, onChange, valueRange = range, modifier = Modifier.semantics { contentDescription = title },
        colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.outline))
}

@Composable
internal fun Title(text: String) = Text(text, fontFamily = Serif, fontSize = 21.sp, lineHeight = 25.sp,
    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 10.dp).semantics { heading() })

/** One wide button on a [Panel], filled so that it is easy to see on every colour. */
@Composable
internal fun PanelButton(text: String, onClick: () -> Unit) = Button(
    onClick, shape = ButtonShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onBackground)
) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }

/** Big buttons, all as wide as they can be. With an odd number, the first one gets a row of its own. */
@Composable
internal fun Choice(title: String, choices: List<Pair<String, Int>>, chosen: String, onPick: (String) -> Unit) {
    val options = choices.map { (key, label) -> key to stringResource(label) }
    val rows = when {
        // Only very short words: three beside each other are narrow, above all with bigger text
        options.size == 3 && options.all { it.second.length <= 6 } -> listOf(options)
        options.size % 2 == 1 -> listOf(options.take(1)) + options.drop(1).chunked(2)
        else -> options.chunked(2)
    }
    Column {
        Title(title)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, label) ->
                        val on = key == chosen
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).clip(ButtonShape)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .selectable(on, role = Role.RadioButton, onClick = { onPick(key) }).padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Toggle(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange)
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null, colors = SwitchDefaults.colors(
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedTrackColor = MaterialTheme.colorScheme.background,
            uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
        ))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Colours(title: String, options: List<Pair<Long, Int>>, chosen: Int, onPick: (Int) -> Unit) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val custom = options.none { it.first.toInt() == chosen }
    Column {
        Title(title)
        FlowRow {
            options.forEach { (value, label) ->
                Swatch(value.toInt(), stringResource(label), value.toInt() == chosen) { onPick(value.toInt()) }
            }
            if (custom) Swatch(chosen, stringResource(R.string.your_colour), true) { typing = true }
            TextButton(onClick = { typing = true }) { Text(stringResource(R.string.other), color = MaterialTheme.colorScheme.tertiary) }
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
        if (chosen) Box(Modifier.size(46.dp).border(2.5.dp, MaterialTheme.colorScheme.onBackground, CircleShape))
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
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
        title = { Text(stringResource(R.string.colour_code)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(color?.let { Color(it) } ?: Color.Transparent)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                OutlinedTextField(text, { text = it.take(7) }, singleLine = true, isError = color == null,
                    label = { Text(stringResource(R.string.colour_code_like)) })
            }
        },
        confirmButton = { TextButton(onClick = { color?.let(onPick) }, enabled = color != null) { Text(stringResource(R.string.use)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } }
    )
}
