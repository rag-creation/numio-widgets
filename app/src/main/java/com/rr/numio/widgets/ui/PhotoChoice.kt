package com.rr.numio.widgets.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(look.photos, key = { it }) { name ->
                    Box {
                        var small by remember(name) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(name) { small = withContext(Dispatchers.IO) { Photos.load(context, name, 200) } }
                        val size = Modifier.size(96.dp).clip(PhotoShape).background(MaterialTheme.colorScheme.outline)
                            .then(if (inside && !Photos.isCutOut(name)) Modifier.clickable(onClickLabel = "Paint what is in front") { onPaint(name) } else Modifier)
                        small?.let { Image(it.asImageBitmap(), "Your photo", size, contentScale = ContentScale.Crop) } ?: Box(size)
                        Box(
                            contentAlignment = Alignment.TopEnd,
                            modifier = Modifier.align(Alignment.TopEnd).size(44.dp).clickable(onClickLabel = "Remove", role = Role.Button) {
                                onChange(look.copy(photos = look.photos - name, fronts = look.fronts - name))
                            }.semantics { contentDescription = "Remove this photo" }
                        ) {
                            Text("×", fontSize = 18.sp, lineHeight = 24.sp, textAlign = TextAlign.Center, color = Color(0xFFF1EEE6),
                                modifier = Modifier.padding(5.dp).size(24.dp).clip(CircleShape).background(Color(0xCC0F0F0E)))
                        }
                    }
                }
                if (look.photos.size < Photos.MOST) item(key = "add") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        modifier = Modifier.size(width = if (look.photos.isEmpty()) 170.dp else 96.dp, height = 96.dp).clip(PhotoShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, PhotoShape).clickable(role = Role.Button) {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        Text("+", fontSize = 28.sp, lineHeight = 30.sp, color = MaterialTheme.colorScheme.tertiary)
                        Text(if (look.photos.isEmpty()) "Choose photos" else "Add", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
            Hint(note ?: "The app sees only the photos you choose, and they stay on your phone.")
            if (look.photos.size > 1) Choice("Next photo", listOf("day" to "Every day", "hour" to "Every hour"), if (look.hourly) "hour" else "day") {
                onChange(look.copy(hourly = it == "hour"))
            }
        }
        if (inside && look.photos.isNotEmpty()) Panel {
            if (look.photos.all { Photos.isCutOut(it) }) Hint("This picture has no background, so the clock goes behind it by itself. There is nothing to paint.")
            else PaintButton(look, onPaint)
            if (look.photos.any { it in look.fronts && !Photos.isCutOut(it) }) Toggle("Keep the background", look.scene) { onChange(look.copy(scene = it)) }
        }
        if (look.style == "clock" && look.layout == "behind" && look.photos.none { Photos.isCutOut(it) }) Panel {
            Hint("To stand in front of the clock, use a photo without its background. In many gallery apps you can hold your finger " +
                "on the person and save only them as a new picture. Then choose that picture here.")
        }
        if (look.style == "stamp" || look.style == "torn") Panel {
            OutlinedTextField(
                look.title, { onChange(look.copy(title = it.take(Countdown.LONGEST_TITLE))) }, singleLine = true,
                label = { Text(if (look.style == "stamp") "Words on the stamp" else "Words under the photo") }, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Opens the painting screen for the photo that still needs it, or the one that is shown now. */
@Composable
internal fun PaintButton(look: Look, onPaint: (String) -> Unit) {
    val next = Photos.unpainted(look).firstOrNull()
    Button(onClick = { onPaint(next ?: (Photos.now(look) + look.photos).first { !Photos.isCutOut(it) }) }, shape = ButtonShape, modifier = Modifier.fillMaxWidth()) {
        Text(if (next != null) "Paint what's in front" else "Change what's in front", fontSize = 16.sp)
    }
    Hint(if (look.photos.size > 1) "Each photo needs its own. Tap one of your photos to paint it." else if (next != null) "Rub over yourself, and the clock goes behind you." else "Tap to fix the edge.")
}

/** Where the clock stands inside the photo. */
@Composable
internal fun ClockPlace(look: Look, onChange: (Look) -> Unit) = Panel {
    Hint("You can also drag the clock in the picture above, or pinch it.")
    Sized("Clock size", look.size, 0.3f..1f) { onChange(look.copy(size = it)) }
    Sized("Up and down", look.place, 0f..1f) { onChange(look.copy(place = it)) }
    Toggle("Hours over minutes", look.twoRows) { onChange(look.copy(twoRows = it)) }
    if (look.font in PhotoRenderer.GROWING && !look.twoRows) Toggle("Digits grow down beside you", look.long) { onChange(look.copy(long = it)) }
    Toggle("Show the date", look.dated) { onChange(look.copy(dated = it)) }
}
