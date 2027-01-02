package com.rr.numio.widgets.ui

import androidx.compose.ui.res.stringResource
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.FrontFinder
import com.rr.numio.widgets.Photos
import com.rr.numio.widgets.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val PAINT = 0x99FFC21A.toInt()
private const val RUB_OUT = 0x99FF5A4D.toInt()

/** What was rubbed so far, on a smaller copy of the photo. */
private class Rubbed(val photo: Bitmap, start: Bitmap?) {
    val scale = min(1f, 760f / max(photo.width, photo.height))
    val w = (photo.width * scale).toInt().coerceAtLeast(1)
    val h = (photo.height * scale).toInt().coerceAtLeast(1)
    private val finder = FrontFinder(w, h, rgb())

    private fun rgb() = IntArray(w * h).also { Bitmap.createScaledBitmap(photo, w, h, true).getPixels(it, 0, w, 0, 0, w, h) }

    private var rub = BooleanArray(w * h)
    private var front = BooleanArray(w * h)
    private var back = BooleanArray(w * h)
    private val before = ArrayDeque<Array<BooleanArray>>()

    /** The stroke under the finger */
    val live: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val liveCanvas = android.graphics.Canvas(live)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    init {
        if (start != null) {
            val px = IntArray(w * h)
            Bitmap.createScaledBitmap(start, w, h, true).getPixels(px, 0, w, 0, 0, w, h)
            for (i in px.indices) rub[i] = px[i] ushr 24 > 128
        }
    }

    val canUndo get() = before.isNotEmpty()
    val isEmpty get() = rub.none { it }

    fun begin() {
        before.addLast(arrayOf(rub.clone(), front.clone(), back.clone()))
        if (before.size > 15) before.removeFirst()
    }

    fun undo() {
        val (r, f, b) = before.removeLastOrNull() ?: return
        rub = r; front = f; back = b; live.eraseColor(0)
    }

    fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, adding: Boolean) {
        val steps = ceil(hypot(x1 - x0, y1 - y0) / max(1f, radius * 0.25f)).toInt().coerceAtLeast(1)
        for (s in 0..steps) dot(x0 + (x1 - x0) * s / steps, y0 + (y1 - y0) * s / steps, radius, adding)
        pen.color = if (adding) PAINT else RUB_OUT
        pen.strokeWidth = radius * 2
        // Drawn again over itself without getting darker
        pen.blendModeSrc()
        liveCanvas.drawLine(x0, y0, x1 + 0.01f, y1, pen)
    }

    private fun Paint.blendModeSrc() { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC) }

    private fun dot(cx: Float, cy: Float, radius: Float, adding: Boolean) {
        // The middle of a stroke is certain; its edge is only a hint
        val sure = radius * if (adding) 0.3f else 0.75f
        for (y in max(0, (cy - radius).toInt())..min(h - 1, (cy + radius).toInt()))
            for (x in max(0, (cx - radius).toInt())..min(w - 1, (cx + radius).toInt())) {
                val d = hypot(x - cx, y - cy)
                if (d > radius) continue
                val i = y * w + x
                if (adding) { rub[i] = true; back[i] = false; if (d <= sure) front[i] = true }
                else { rub[i] = false; front[i] = false; if (d <= sure) back[i] = true }
            }
    }

    /** Run this on a background thread, on copies, so the finger can go on. */
    fun finder(): () -> FloatArray {
        val r = rub.clone(); val f = front.clone(); val b = back.clone()
        return { finder.find(r, f, b) }
    }

    /** Darkens everything that isn't in front. */
    fun shade(a: FloatArray): Bitmap = Bitmap.createBitmap(IntArray(w * h) { ((1f - a[it]) * 178).toInt() shl 24 }, w, h, Bitmap.Config.ARGB_8888)

    fun mask(a: FloatArray): Bitmap = Bitmap.createBitmap(finder.picture(a), w, h, Bitmap.Config.ARGB_8888)
}

/** Rub over what should stand in front of the clock. One finger paints, two fingers move and zoom. */
@Composable
internal fun FrontPainter(name: String, start: String?, onBack: () -> Unit, onDone: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rubbed by remember { mutableStateOf<Rubbed?>(null) }
    var alpha by remember { mutableStateOf<FloatArray?>(null) }
    var shade by remember { mutableStateOf<Bitmap?>(null) }
    var adding by remember { mutableStateOf(true) }
    var brush by remember { mutableFloatStateOf(0.45f) }
    var frame by remember { mutableIntStateOf(0) }           // redraws the picture
    var turn by remember { mutableIntStateOf(0) }            // only the newest answer counts
    var busy by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var move by remember { mutableStateOf(Offset.Zero) }

    fun work() {
        val r = rubbed ?: return
        val mine = ++turn
        if (r.isEmpty) { alpha = null; shade = null; r.live.eraseColor(0); frame++; return }
        val find = r.finder()
        busy++
        scope.launch {
            val (a, s) = withContext(Dispatchers.Default) { find().let { it to r.shade(it) } }
            busy--
            if (mine == turn) { alpha = a; shade = s; r.live.eraseColor(0); frame++ }
        }
    }
    LaunchedEffect(name) {
        rubbed = withContext(Dispatchers.IO) { Photos.load(context, name, 1000)?.let { Rubbed(it, start?.let { m -> Photos.load(context, m, 760) }) } }
        if (rubbed == null) onBack() else work()
    }

    val aboutPhoto = stringResource(R.string.front_canvas)
    val brushSize = stringResource(R.string.brush_size)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            BackButton(onBack)
            Text(stringResource(R.string.front_title), fontFamily = Serif, fontSize = 26.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).padding(start = 10.dp))
            Button(enabled = rubbed != null && busy == 0, shape = ButtonShape, modifier = Modifier.padding(end = 8.dp), onClick = {
                val r = rubbed; val a = alpha
                if (r == null || a == null) onDone(null)
                else scope.launch { onDone(withContext(Dispatchers.IO) { Photos.addFront(context, r.mask(a)) }) }
            }) { Text(stringResource(R.string.done), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
        Text(
            if (alpha == null) stringResource(R.string.front_start)
            else stringResource(R.string.front_more),
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 10.dp)
        )
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val r = rubbed
            if (r != null) Canvas(Modifier.fillMaxSize().semantics { contentDescription = aboutPhoto }.pointerInput(r) {
                fun base() = min(this.size.width / r.w.toFloat(), this.size.height / r.h.toFloat())
                fun left() = (this.size.width - r.w * base() * zoom) / 2f + move.x
                fun top() = (this.size.height - r.h * base() * zoom) / 2f + move.y
                fun x(p: Offset) = (p.x - left()) / (base() * zoom)
                fun y(p: Offset) = (p.y - top()) / (base() * zoom)
                awaitEachGesture {
                    val first = awaitFirstDown()
                    // The brush keeps its size under the finger, so zooming in gives a finer one
                    val radius = (8f + 34f * brush) * density / (base() * zoom)
                    var last = first.position
                    var zooming = false; var started = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.filter { it.pressed }
                        if (down.isEmpty()) break
                        if (down.size > 1) {
                            if (started) { r.undo(); started = false; frame++ }
                            zooming = true
                            val z = event.calculateZoom(); val c = event.calculateCentroid() - Offset(this.size.width / 2f, this.size.height / 2f)
                            val new = (zoom * z).coerceIn(1f, 6f)
                            move = (move - c) * (new / zoom) + c + event.calculatePan()
                            zoom = new
                            val roomX = r.w * base() * zoom / 2f; val roomY = r.h * base() * zoom / 2f
                            move = if (zoom == 1f) Offset.Zero else Offset(move.x.coerceIn(-roomX, roomX), move.y.coerceIn(-roomY, roomY))
                        } else if (!zooming) {
                            val p = down[0].position
                            if (!started) { r.begin(); started = true }
                            r.stroke(x(last), y(last), x(p), y(p), radius, adding)
                            last = p; frame++
                        }
                        event.changes.forEach { it.consume() }
                    }
                    if (!zooming) {
                        // A tap alone also counts
                        if (!started) { r.begin(); r.stroke(x(last), y(last), x(last), y(last), radius, adding); frame++ }
                        work()
                    }
                }
            }) {
                frame.let { }
                val k = min(this.size.width / r.w, this.size.height / r.h) * zoom
                val x = (this.size.width - r.w * k) / 2f + move.x; val y = (this.size.height - r.h * k) / 2f + move.y
                val at = RectF(x, y, x + r.w * k, y + r.h * k)
                val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
                drawIntoCanvas {
                    it.nativeCanvas.drawBitmap(r.photo, null, at, smooth)
                    shade?.let { s -> it.nativeCanvas.drawBitmap(s, null, at, smooth) }
                    it.nativeCanvas.drawBitmap(r.live, null, at, smooth)
                }
            }
            if (busy > 0) Text(stringResource(R.string.finding_edge), fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp).background(MaterialTheme.colorScheme.primary, ButtonShape).padding(horizontal = 14.dp, vertical = 6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 8.dp)) {
            Tabs(listOf(stringResource(R.string.rub_in), stringResource(R.string.rub_out)), if (adding) 0 else 1, Modifier.weight(1f)) { adding = it == 0 }
            TextButton(onClick = { rubbed?.undo(); work() }, enabled = (frame.let { rubbed?.canUndo } ?: false) && busy == 0) {
                Text(stringResource(R.string.undo), fontSize = 15.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.brush), fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground)
            Slider(brush, { brush = it }, Modifier.weight(1f).semantics { contentDescription = brushSize },
                colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.outline))
        }
    }
}
