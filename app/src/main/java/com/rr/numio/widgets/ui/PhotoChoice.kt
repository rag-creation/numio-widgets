package com.rr.numio.widgets.ui

import com.rr.numio.widgets.R
import androidx.compose.ui.res.stringResource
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
        note = context.getString(R.string.copying)
        scope.launch {
            val app = context.applicationContext
            val added = withContext(Dispatchers.IO) { picked.take(room).mapNotNull { uri -> Photos.add(app) { app.contentResolver.openInputStream(uri) } } }
            if (added.isNotEmpty()) change(newest.copy(photos = newest.photos + added))
            val lost = picked.take(room).size - added.size
            note = when {
                lost > 0 -> context.resources.getQuantityString(R.plurals.photos_lost, lost, lost)
                picked.size > room -> context.resources.getQuantityString(R.plurals.photos_most, Photos.MOST, Photos.MOST)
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
                            .then(if (inside && !Photos.isCutOut(name)) Modifier.clickable(onClickLabel = stringResource(R.string.paint_front)) { onPaint(name) } else Modifier)
                        small?.let { Image(it.asImageBitmap(), stringResource(R.string.your_photo), size, contentScale = ContentScale.Crop) } ?: Box(size)
                        val removes = stringResource(R.string.remove_photo)
                        Box(
                            contentAlignment = Alignment.TopEnd,
                            modifier = Modifier.align(Alignment.TopEnd).size(44.dp).clickable(onClickLabel = stringResource(R.string.remove), role = Role.Button) {
                                onChange(look.copy(photos = look.photos - name, fronts = look.fronts - name))
                            }.semantics { contentDescription = removes }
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
                        Text(if (look.photos.isEmpty()) stringResource(R.string.choose_photos) else stringResource(R.string.add), fontSize = 14.sp, lineHeight = 18.sp,
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 10.dp))
                    }
                }
            }
            Hint(note ?: stringResource(R.string.photos_private))
            if (look.photos.size > 1) Choice(stringResource(R.string.next_photo), listOf("day" to R.string.every_day, "hour" to R.string.every_hour), if (look.hourly) "hour" else "day") {
                onChange(look.copy(hourly = it == "hour"))
            }
        }
        if (inside && look.photos.isNotEmpty()) Panel {
            if (look.photos.all { Photos.isCutOut(it) }) Hint(stringResource(R.string.cut_out_already))
            else PaintButton(look, onPaint)
            if (look.photos.any { it in look.fronts && !Photos.isCutOut(it) }) Toggle(stringResource(R.string.keep_background), look.scene) { onChange(look.copy(scene = it)) }
        }
        if (look.style == "clock" && look.layout == "behind" && look.photos.none { Photos.isCutOut(it) }) Panel {
            Hint(stringResource(R.string.cut_out_how))
        }
        if (look.style == "stamp" || look.style == "torn") Panel {
            OutlinedTextField(
                look.title, { onChange(look.copy(title = it.take(Countdown.LONGEST_TITLE))) }, singleLine = true,
                label = { Text(if (look.style == "stamp") stringResource(R.string.words_on_stamp) else stringResource(R.string.words_under_photo)) }, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Opens the painting screen for the photo that still needs it, or the one that is shown now. */
@Composable
internal fun PaintButton(look: Look, onPaint: (String) -> Unit) {
    val next = Photos.unpainted(look).firstOrNull()
    Button(onClick = { onPaint(next ?: (Photos.now(look) + look.photos).first { !Photos.isCutOut(it) }) }, shape = ButtonShape, modifier = Modifier.fillMaxWidth()) {
        Text(if (next != null) stringResource(R.string.paint_front_now) else stringResource(R.string.change_front), fontSize = 16.sp)
    }
    Hint(if (look.photos.size > 1) stringResource(R.string.paint_each) else if (next != null) stringResource(R.string.paint_rub) else stringResource(R.string.paint_fix))
}

/** Where the clock stands inside the photo. */
@Composable
internal fun ClockPlace(look: Look, onChange: (Look) -> Unit) = Panel {
    Hint(stringResource(R.string.place_drag))
    Sized(stringResource(R.string.clock_size), look.size, 0.3f..1f) { onChange(look.copy(size = it)) }
    Sized(stringResource(R.string.up_and_down), look.place, 0f..1f) { onChange(look.copy(place = it)) }
    Toggle(stringResource(R.string.hours_over_minutes), look.twoRows) { onChange(look.copy(twoRows = it)) }
    if (look.font in PhotoRenderer.GROWING && !look.twoRows) Toggle(stringResource(R.string.digits_grow), look.long) { onChange(look.copy(long = it)) }
    Toggle(stringResource(R.string.show_date), look.dated) { onChange(look.copy(dated = it)) }
}
