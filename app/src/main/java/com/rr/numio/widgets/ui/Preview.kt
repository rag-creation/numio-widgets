package com.rr.numio.widgets.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Stands in for a wallpaper, so designs without a background can be judged too. */
private val WALLPAPER = Color(0xFF4A5A5E)

/** Counts minutes, so previews show the right time while the app is open. */
@Composable
fun rememberMinute(): Long {
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
            minute = System.currentTimeMillis() / 60_000
        }
    }
    return minute
}

/** The same drawing code as the real widget, so the preview can't differ from it. */
@Composable
fun WidgetPreview(look: Look, minute: Long, description: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    val wide = look.kind == Kind.POSTER
    LaunchedEffect(look, minute) {
        picture = withContext(Dispatchers.Default) {
            WidgetUpdater.render(context, look, if (wide) 800 else 420, if (wide) 400 else 420).asImageBitmap()
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(if (wide) 2f else 1f)
            .clip(RoundedCornerShape(20.dp))
            .background(WALLPAPER)
            .padding(12.dp)
    ) {
        picture?.let { Image(it, contentDescription = description, modifier = Modifier.fillMaxSize()) }
    }
}
