package com.rr.numio.widgets.tide

import com.rr.numio.widgets.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/** TIDE's colours: warm cream by day, a dimmed version when the phone is in dark mode. */
internal class Palette(
    val sky: Color, val cloud: Color, val water: Color, val wave: Color, val foam: Color,
    val boat: Color, val boatDark: Color, val sail: Color, val rock: Color, val bridge: Color,
    val pearl: Color, val ink: Color, val soft: Color,
)

internal val Day = Palette(
    sky = Color(0xFFF3EAD9), cloud = Color(0xFFFBF6EC), water = Color(0xFF0F5C61), wave = Color(0xFF2E8B8B),
    foam = Color(0xFFDDEFEA), boat = Color(0xFFF2A33A), boatDark = Color(0xFFC97B1E), sail = Color(0xFFFFF8EC),
    rock = Color(0xFF6B5E52), bridge = Color(0xFF3F3A35), pearl = Color(0xFFFFF8E7),
    ink = Color(0xFF2B2A27), soft = Color(0xFF7D766B),
)

internal val Night = Palette(
    sky = Color(0xFF26231E), cloud = Color(0xFF322E28), water = Color(0xFF0B3B3F), wave = Color(0xFF1F6767),
    foam = Color(0xFF6FA9A2), boat = Color(0xFFD99134), boatDark = Color(0xFFA86C22), sail = Color(0xFFE9E1D2),
    rock = Color(0xFF4F463D), bridge = Color(0xFF6A6056), pearl = Color(0xFFEDE4D2),
    ink = Color(0xFFEDE6D8), soft = Color(0xFFA39A8C),
)

private enum class Phase { READY, PLAYING, PAUSED, OVER }

/** TIDE, filling its box. Hold anywhere to raise the tide, let go to lower it. It pauses each time [away] changes. */
@Composable
fun TideScreen(modifier: Modifier = Modifier, away: Int = 0) {
    val context = LocalContext.current
    val prefs = remember { TideScore.prefs(context) }
    val colors = if (isSystemInDarkTheme()) Night else Day
    var game by remember { mutableStateOf(TideGame()) }
    var phase by remember { mutableStateOf(Phase.READY) }
    var holding by remember { mutableStateOf(false) }
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    var firstRun by remember { mutableStateOf(!prefs.getBoolean("played", false)) }
    var newBest by remember { mutableStateOf(false) }
    var frame by remember { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf(0f) }

    fun start() {
        game = TideGame()
        newBest = false
        phase = Phase.PLAYING
        if (firstRun) prefs.edit().putBoolean("played", true).apply()
    }

    // Another app came in front: wait, and don't think the finger is still there
    LaunchedEffect(away) {
        holding = false
        if (away > 0 && phase == Phase.PLAYING) phase = Phase.PAUSED
    }

    // The game loop: real time in, fixed physics steps inside the game
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                clock += dt
                if (phase == Phase.PLAYING && game.update(dt, holding)) {
                    phase = Phase.OVER
                    if (game.score > best) {
                        best = game.score
                        newBest = true
                        prefs.edit().putInt("best", best).apply()
                    }
                    firstRun = false
                }
                frame++
            }
        }
    }

    // Read every frame here too, so the score text updates with the game
    @Suppress("UNUSED_VARIABLE") val tick = frame
    val about = stringResource(R.string.tide_about)
    Box(
        modifier
            .background(colors.sky)
            .semantics { contentDescription = about }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.any { it.pressed }
                        if (down && !holding && phase == Phase.READY) start()
                        holding = down
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            frame // redraw every frame
            drawWorld(game, colors, clock)
        }

        // Score at the top, best below it, pause on the right
        // (Not on the game-over screen: the panel shows the score there)
        if (phase == Phase.PLAYING || phase == Phase.PAUSED) {
            Column(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text3(stringResource(R.string.metres, game.score), colors.ink, 26, FontWeight.Bold)
                Text3(if (game.pearls > 0) pluralStringResource(R.plurals.tide_best_pearls, game.pearls, best, game.pearls) else stringResource(R.string.tide_best, best), colors.soft, 12, FontWeight.Normal)
            }
        }
        if (phase == Phase.PLAYING || phase == Phase.PAUSED) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(8.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = if (phase == Phase.PAUSED) stringResource(R.string.resume) else stringResource(R.string.pause)) {
                        phase = if (phase == Phase.PAUSED) Phase.PLAYING else Phase.PAUSED
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(16.dp)) {
                    if (phase == Phase.PAUSED) {
                        drawPath(Path().apply { moveTo(2f, 0f); lineTo(size.width, size.height / 2); lineTo(2f, size.height); close() }, colors.ink)
                    } else {
                        drawRoundRect(colors.ink, Offset(1f, 0f), Size(size.width * 0.3f, size.height), CornerRadius(2f))
                        drawRoundRect(colors.ink, Offset(size.width * 0.6f, 0f), Size(size.width * 0.3f, size.height), CornerRadius(2f))
                    }
                }
            }
        }

        when (phase) {
            Phase.READY -> Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text3("TIDE", colors.ink, 34, FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text3(stringResource(R.string.tide_hold_anywhere), colors.ink, 15, FontWeight.Medium)
                Text3(stringResource(R.string.tide_let_go), colors.soft, 14, FontWeight.Normal)
                if (best > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text3(stringResource(R.string.tide_best, best), colors.soft, 13, FontWeight.Normal)
                }
            }
            // In the sky, where the water can't come behind it
            Phase.PAUSED -> Text3(stringResource(R.string.tide_paused), colors.ink, 22, FontWeight.Bold, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 80.dp))
            Phase.OVER -> Box(
                // The whole scene dims behind the result, so it reads cleanly
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) { Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text3(if (newBest) stringResource(R.string.tide_new_best) else stringResource(R.string.tide_over), Color(0xFFE9DFCD), 15, FontWeight.Medium)
                Text3(stringResource(R.string.metres, game.score), Color(0xFFFFFBF3), 44, FontWeight.Bold)
                Text3(
                    if (game.pearls > 0) pluralStringResource(R.plurals.tide_best_pearls, game.pearls, best, game.pearls) else stringResource(R.string.tide_best, best),
                    Color(0xFFD6CCBA), 13, FontWeight.Normal,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.boat)
                        .clickable(role = Role.Button) { start() }
                        .padding(horizontal = 30.dp, vertical = 12.dp),
                ) {
                    Text3(stringResource(R.string.tide_again), Color(0xFF2B1E0E), 16, FontWeight.Bold)
                }
            } }
            Phase.PLAYING -> if (firstRun && game.meters < 40) {
                Text3(
                    if (holding) stringResource(R.string.tide_rising) else stringResource(R.string.tide_hold),
                    colors.ink, 15, FontWeight.Medium,
                    Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 80.dp),
                )
            }
        }
    }
}

@Composable
private fun Text3(text: String, color: Color, size: Int, weight: FontWeight, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(text, color = color, fontSize = size.sp, fontWeight = weight, modifier = modifier)
}

// ---- Drawing ----

private fun DrawScope.drawWorld(game: TideGame, c: Palette, clock: Float) {
    val w = size.width
    val h = size.height
    // The water's surface: from 78% down (low tide) to 42% (high tide)
    val yLow = h * 0.78f
    val yHigh = h * 0.42f
    fun surface(level: Float) = yLow - level * (yLow - yHigh)
    val boatLen = TideGame.BOAT_HALF * 2 * w
    val draft = boatLen * 0.22f
    val above = boatLen * 0.62f

    // Clouds drifting slowly
    for (i in 0 until 3) {
        val x = ((i * 0.41f + 0.15f - clock * 0.012f * (1 + i * 0.3f)) % 1.3f + 1.3f) % 1.3f - 0.15f
        val y = h * (0.10f + i * 0.08f)
        val r = w * (0.05f + i * 0.012f)
        drawCircle(c.cloud, r, Offset(x * w, y))
        drawCircle(c.cloud, r * 1.3f, Offset(x * w + r * 1.2f, y - r * 0.4f))
        drawCircle(c.cloud, r, Offset(x * w + r * 2.4f, y))
        drawRect(c.cloud, Offset(x * w, y), Size(r * 2.4f, r))
    }

    // Bridges hang from above
    for (o in game.obstacles) {
        if (o.kind == TideGame.Kind.ROCK) continue
        val bottom = surface(o.hi) - above
        val left = o.x * w
        val right = (o.x + o.width) * w
        val deck = w * 0.035f
        drawRect(c.bridge, Offset(left - w * 0.02f, bottom - deck), Size(right - left + w * 0.04f, deck))
        drawRect(c.bridge, Offset(left, 0f), Size(w * 0.016f, bottom - deck))
        drawRect(c.bridge, Offset(right - w * 0.016f, 0f), Size(w * 0.016f, bottom - deck))
    }

    // Water, with a moving wave on top
    val level = game.tide
    val base = surface(level)
    val amp = h * 0.006f
    val water = Path().apply {
        moveTo(0f, h)
        var x = 0f
        while (x <= w + 8f) {
            lineTo(x, base + amp * sin((x / w) * 4f * PI.toFloat() + clock * 2.2f))
            x += 8f
        }
        lineTo(w, h)
        close()
    }
    drawPath(water, c.water)
    // Lighter wave lines under the surface
    for (row in 1..2) {
        val y0 = base + h * 0.05f * row
        var x = (-(clock * 0.04f * w * row) % (w * 0.22f))
        while (x < w) {
            drawLine(c.wave, Offset(x, y0), Offset(x + w * 0.09f, y0), strokeWidth = 3f)
            x += w * 0.22f
        }
    }

    // Rocks rise from the sea floor (drawn over the water, so they show)
    for (o in game.obstacles) {
        if (o.kind == TideGame.Kind.BRIDGE) continue
        val top = surface(o.lo) + draft
        val left = o.x * w
        val right = (o.x + o.width) * w
        val rock = Path().apply {
            moveTo(left - w * 0.01f, h)
            lineTo(left, top + (right - left) * 0.25f)
            quadraticTo((left + right) / 2, top - (right - left) * 0.12f, right, top + (right - left) * 0.25f)
            lineTo(right + w * 0.01f, h)
            close()
        }
        drawPath(rock, c.rock)
    }

    // Pearls
    for (p in game.pearlsAhead) {
        if (p.taken) continue
        val center = Offset(p.x * w, surface(p.level) - above * 0.45f)
        drawCircle(c.pearl, w * 0.018f, center)
        drawCircle(c.wave, w * 0.018f, center, style = Stroke(2.5f))
    }

    // The boat, bobbing on the water and tilting as it rises or sinks
    val bx = TideGame.BOAT_X * w
    val waterline = surface(game.boat) + amp * sin(clock * 2.2f + 1f)
    rotate(degrees = -game.tilt * 9f, pivot = Offset(bx, waterline)) {
        val hull = Path().apply {
            moveTo(bx - boatLen / 2, waterline - draft * 0.6f)
            lineTo(bx + boatLen / 2, waterline - draft * 0.6f)
            lineTo(bx + boatLen * 0.36f, waterline + draft)
            lineTo(bx - boatLen * 0.36f, waterline + draft)
            close()
        }
        drawPath(hull, c.boat)
        drawLine(c.boatDark, Offset(bx - boatLen * 0.4f, waterline + draft * 0.15f), Offset(bx + boatLen * 0.4f, waterline + draft * 0.15f), strokeWidth = 3f)
        drawLine(c.boatDark, Offset(bx, waterline - draft * 0.6f), Offset(bx, waterline - above), strokeWidth = 3f)
        val sail = Path().apply {
            moveTo(bx + 2f, waterline - above)
            lineTo(bx + boatLen * 0.34f, waterline - draft * 0.9f)
            lineTo(bx + 2f, waterline - draft * 0.9f)
            close()
        }
        drawPath(sail, c.sail)
    }
    // A little foam where the boat meets the water
    drawLine(c.foam, Offset(bx - boatLen * 0.42f, waterline + 2f), Offset(bx - boatLen * 0.6f, waterline + 2f), strokeWidth = 3f)

    // Tide indicator on the right edge
    val trackX = w - w * 0.03f
    drawLine(c.soft.copy(alpha = 0.35f), Offset(trackX, yHigh), Offset(trackX, yLow), strokeWidth = 4f)
    drawCircle(c.boat, w * 0.012f, Offset(trackX, surface(level)))
}
