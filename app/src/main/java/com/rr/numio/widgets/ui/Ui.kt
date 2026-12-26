package com.rr.numio.widgets.ui

import com.rr.numio.widgets.Kind
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.R

/** For the big titles, the same serif as the Words clock. */
val Serif = FontFamily(Font(R.font.dmserif_display))

/** The app's own shape: two soft corners and two sharp ones, like the leaf in the icon. */
val LeafShape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 18.dp)

/** A row of filters or tabs. */
@Composable
fun Tabs(labels: List<String>, chosen: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == chosen
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.clip(LeafShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .selectable(on, role = Role.Tab, onClick = { onPick(i) })
                    .heightIn(min = 44.dp).padding(horizontal = 18.dp)
            ) {
                Text(label, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private val NIGHT = Color(0xFF14213A)
private val PLUM = Color(0xFF4A3B73)
private val FOREST = Color(0xFF24452F)
private val COBALT = Color(0xFF1F3A8A)
private val BRICK = Color(0xFF7A2E2A)

/** The two colours of a widget's settings, taken from the tiles on the first page: behind the preview, and for the panels. */
internal val Kind.colours: Pair<Color, Color> get() = when (this) {
    Kind.POSTER, Kind.DATE, Kind.CAMERA, Kind.COUNTDOWN, Kind.ASK -> PLUM to NIGHT
    Kind.TYPE, Kind.BATTERY, Kind.MUTE, Kind.CALC -> COBALT to PLUM
    Kind.CLOCK, Kind.PHOTO, Kind.TORCH -> FOREST to COBALT
    Kind.YEAR, Kind.QUOTE, Kind.ALARM -> BRICK to NIGHT
    Kind.MOON, Kind.STAR, Kind.TIDE -> NIGHT to PLUM
}

/** The colour of the panels on this screen. */
internal val LocalPanel = staticCompositionLocalOf { NIGHT }
