package com.rr.numio.widgets.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.rr.numio.widgets.App
import com.rr.numio.widgets.Apps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shows the picked apps and opens a list to change them. They appear on the bar in the order picked. */
@Composable
fun AppChoice(picked: List<String>, onPick: (List<String>) -> Unit) {
    val context = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    Column {
        Text("Apps", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            if (picked.isEmpty()) "Pick up to ${Apps.MOST}" else picked.joinToString(", ") { Apps.name(context, it) },
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp)
        )
        OutlinedButton(onClick = { choosing = true }) {
            Text(if (picked.isEmpty()) "Pick apps" else "Change apps", color = MaterialTheme.colorScheme.onBackground)
        }
    }
    if (choosing) AppDialog(picked, onClose = { choosing = false }) { choosing = false; onPick(it) }
}

/** What a tap on a widget that only shows something does: open its settings, or an app. */
@Composable
fun OpenChoice(opens: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    val gone = opens.isNotEmpty() && Apps.open(context, opens) == null
    Choice("When you tap it", listOf("change" to "Change the widget", "open" to "Open an app"), if (opens.isEmpty()) "change" else "open") {
        if (it == "change") onPick("") else choosing = true
    }
    if (opens.isEmpty()) Hint("For example, your clock app.")
    else {
        Column {
            Text(if (gone) "This app is no longer on your phone" else "Opens ${Apps.name(context, opens)}",
                fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 4.dp))
            OutlinedButton(onClick = { choosing = true }) { Text("Pick another app", color = MaterialTheme.colorScheme.onBackground) }
        }
        Hint("To change this widget later, open this app and tap it under \u201cOn your home screen\u201d.")
    }
    if (choosing) AppDialog(listOf(opens), onClose = { choosing = false }, single = true) { choosing = false; it.firstOrNull()?.let(onPick) }
}

/** The apps on this phone. With [single], a tap on one picks it and closes the list. */
@Composable
private fun AppDialog(start: List<String>, onClose: () -> Unit, single: Boolean = false, onDone: (List<String>) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<App>?>(null) }
    var picked by rememberSaveable { mutableStateOf(ArrayList(Apps.installed(context, start))) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { Apps.all(context) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (single) "Pick an app" else "${picked.size} of ${Apps.MOST} apps") },
        text = {
            val list = apps
            if (list == null) Text("Finding your apps…")
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(list, key = { it.id }) { app ->
                    val on = app.id in picked
                    val free = single || on || picked.size < Apps.MOST
                    Row(
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).then(
                            if (single) Modifier.selectable(on, role = Role.RadioButton, onClick = { onDone(listOf(app.id)) })
                            else Modifier.toggleable(on, enabled = free, role = Role.Checkbox) { picked = ArrayList(if (it) picked + app.id else picked - app.id) }
                        )
                    ) {
                        var icon by remember { mutableStateOf<ImageBitmap?>(null) }
                        LaunchedEffect(app.id) {
                            icon = withContext(Dispatchers.IO) { runCatching { Apps.icon(context, app.id)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull() }
                        }
                        icon?.let { Image(it, null, Modifier.size(34.dp).clip(CircleShape)) } ?: Column(Modifier.size(34.dp)) {}
                        Text(app.name, modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (free) 1f else 0.4f))
                        if (single) RadioButton(selected = on, onClick = null)
                        else Checkbox(checked = on, onCheckedChange = null, enabled = free)
                    }
                }
            }
        },
        confirmButton = { if (!single) TextButton(onClick = { onDone(picked) }) { Text("Done", color = MaterialTheme.colorScheme.tertiary) } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel", color = MaterialTheme.colorScheme.tertiary) } }
    )
}
