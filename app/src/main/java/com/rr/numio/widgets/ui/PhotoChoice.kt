package com.rr.numio.widgets.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.Countdown
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Photos
import com.rr.numio.widgets.draw.PhotoRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The photos of a frame, chosen with Android's own picker, which needs no permission. */
@Composable
internal fun PhotoChoice(look: Look, onPaint: (String) -> Unit, onChange: (Look) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val newest by rememberUpdatedState(look)
    val change by rememberUpdatedState(onChange)
    var note by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Photos.MOST)) { picked ->
        if (picked.isEmpty()) return@rememberLauncherForActivityResult
        val room = Photos.MOST - newest.photos.size
        note = "Copying…"
        scope.launch {
            val app = context.applicationContext
            val added = withContext(Dispatchers.IO) { picked.take(room).mapNotNull { uri -> Photos.add(app) { app.contentResolver.openInputStream(uri) } } }
            if (added.isNotEmpty()) change(newest.copy(photos = newest.photos + added))
            val lost = picked.take(room).size - added.size
            note = when {
                lost > 0 -> if (lost == 1) "One photo couldn't be read." else "$lost photos couldn't be read."
                picked.size > room -> "A frame can hold ${Photos.MOST} photos."
                else -> null
            }
        }
    }
    val inside = look.style == "clock" && look.layout == "depth"
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Your photos")
        if (look.photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(look.photos, key = { it }) { name ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    var small by remember(name) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(name) { small = withContext(Dispatchers.IO) { Photos.load(context, name, 160) } }
                    val size = Modifier.size(72.dp).clip(LeafShape).then(if (inside) Modifier.clickable(onClickLabel = "Paint what is in front") { onPaint(name) } else Modifier)
                    small?.let { Image(it.asImageBitmap(), "Your photo", size, contentScale = ContentScale.Crop) } ?: Column(size) {}
                    Text("Remove", fontSize = 12.sp, color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.clickable { onChange(look.copy(photos = look.photos - name, fronts = look.fronts - name)) })
                }
            }
        }
        if (look.photos.size < Photos.MOST) OutlinedButton(shape = LeafShape, onClick = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text(if (look.photos.isEmpty()) "Choose photos" else "Add more", color = MaterialTheme.colorScheme.onBackground) }
        Text(note ?: "The app sees only the photos you choose, and they stay on your phone.", fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (inside && look.photos.isNotEmpty()) {
            val next = look.photos.firstOrNull { it !in look.fronts }
            Button(onClick = { onPaint(next ?: Photos.now(look).first()) }, shape = LeafShape) {
                Text(if (next != null) "Paint what's in front" else "Change what's in front")
            }
            if (look.photos.size > 1) Text("Each photo needs its own. Tap one of your photos to paint it.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (look.photos.any { it in look.fronts }) Toggle("Keep the background of the photo", look.scene) { onChange(look.copy(scene = it)) }
            Toggle("Show the date", look.dated) { onChange(look.copy(dated = it)) }
            Sized("Clock size", look.size, 0.3f..1f) { onChange(look.copy(size = it)) }
            Sized("Up and down", look.place, 0f..1f) { onChange(look.copy(place = it)) }
            Toggle("Hours over minutes", look.twoRows) { onChange(look.copy(twoRows = it)) }
            if (look.font in PhotoRenderer.GROWING && !look.twoRows) Toggle("Digits grow down beside you", look.long) { onChange(look.copy(long = it)) }
        }
        if (look.style == "clock" && look.layout == "behind" && look.photos.none { Photos.isCutOut(it) }) Text(
            "To stand in front of the clock, use a photo without its background. In many gallery apps you can hold your finger " +
                "on the person and save only them as a new picture. Then choose that picture here.",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
        if (look.photos.size > 1) Choice("Next photo", listOf("day" to "Every day", "hour" to "Every hour"), if (look.hourly) "hour" else "day") {
            onChange(look.copy(hourly = it == "hour"))
        }
        if (look.style == "stamp" || look.style == "torn") OutlinedTextField(
            look.title, { onChange(look.copy(title = it.take(Countdown.LONGEST_TITLE))) }, singleLine = true,
            label = { Text(if (look.style == "stamp") "Words on the stamp" else "Words under the photo") }, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Sized(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) = Column {
    Title(title)
    Slider(value, onChange, valueRange = range, modifier = Modifier.semantics { contentDescription = title })
}
