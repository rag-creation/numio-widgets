package com.rr.numio.widgets.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Stands in for a wallpaper, so designs without a background can be judged too. */
val WALLPAPER = Color(0xFF4A5A5E)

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

/** Width ÷ height, and whether it is about one cell small. */
data class Shape(val ratio: Float, val small: Boolean = false)

private fun usualShape(kind: Kind) = Shape(if (kind == Kind.ASK) 4f else if (kind.wide) 2f else if (kind == Kind.CALC) 0.86f else 1f)

/** The shape of a placed widget, so its preview has the shape it has on the home screen. */
fun placedShape(context: Context, id: Int, kind: Kind): Shape {
    val (w, h) = WidgetUpdater.pixels(context, id, kind)
    return Shape((w.toFloat() / h).coerceIn(0.5f, 5f), WidgetUpdater.isSmall(context, id, kind))
}

/** Looks drawn straight on the wallpaper need something behind them in the app; cards don't. */
fun Look.standsAlone() = kind == Kind.QUOTE && card || card && canHideCard && kind != Kind.ASK

/**
 * The same drawing code as the real widget, so the preview can't differ from it.
 * [behind] stands in for a wallpaper. Without it, only the widget itself is shown.
 */
@Composable
fun WidgetPreview(
    look: Look, minute: Long, description: String?, modifier: Modifier = Modifier,
    shape: Shape = usualShape(look.kind), behind: Color? = if (look.standsAlone()) null else WALLPAPER,
    pad: Dp = 12.dp, size: Int = 420
) {
    val ratio = shape.ratio
    val context = LocalContext.current
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    // The bigger previews of a clock with a second hand move too, unless animations are off on the phone
    var second by remember { mutableLongStateOf(0L) }
    if (look.ticks && size >= 400) LaunchedEffect(Unit) {
        if (Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f) while (true) {
            delay(1_000 - System.currentTimeMillis() % 1_000 + 5)
            second = System.currentTimeMillis() / 1_000
        }
    }
    val newest by rememberUpdatedState(Triple(look, minute to second, shape))
    LaunchedEffect(Unit) {
        // While something is dragged, only the newest state is drawn, never a queue of old ones
        snapshotFlow { newest }.collect { (l, _, s) ->
            picture = withContext(Dispatchers.Default) {
                val w = if (s.ratio > 1.4f) size * 2 else size
                WidgetUpdater.render(context, l, w, (w / s.ratio).toInt(), s.small).asImageBitmap()
            }
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.aspectRatio(ratio).then(
            if (behind != null) Modifier.clip(RoundedCornerShape(26.dp)).background(behind).padding(pad) else Modifier
        )
    ) {
        // Comes in softly the first time it is drawn
        val shown by animateFloatAsState(if (picture == null) 0f else 1f, tween(320), label = "shown")
        picture?.let {
            Image(it, contentDescription = description, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown; scaleX = 0.94f + 0.06f * shown; scaleY = scaleX })
        }
    }
}
