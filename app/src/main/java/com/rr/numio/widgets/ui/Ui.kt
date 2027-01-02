package com.rr.numio.widgets.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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

/** Everything in the app is round, like the widgets: buttons, big cards, panels and photos. */
val ButtonShape = RoundedCornerShape(28.dp)
val HeroShape = RoundedCornerShape(40.dp)
val PanelShape = RoundedCornerShape(34.dp)
val PhotoShape = RoundedCornerShape(26.dp)

/** The way back, the same on every screen. */
@Composable
internal fun BackButton(onClick: () -> Unit) = Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp))
    }
}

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
                modifier = Modifier.clip(ButtonShape)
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

internal val NIGHT = Color(0xFF14213A)
internal val PLUM = Color(0xFF4A3B73)
internal val FOREST = Color(0xFF24452F)
internal val COBALT = Color(0xFF1F3A8A)
internal val BRICK = Color(0xFF7A2E2A)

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
