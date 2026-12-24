package com.rr.numio.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.BuildConfig
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.LookStore
import com.rr.numio.widgets.Photos
import com.rr.numio.widgets.R
import com.rr.numio.widgets.WidgetUpdater

class MainActivity : ComponentActivity() {

    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = applicationContext
        WidgetUpdater.later { Photos.tidy(app) }
        setContent {
            WidgetsTheme {
                var about by rememberSaveable { mutableStateOf(false) }
                if (about) {
                    BackHandler { about = false }
                    About(onBack = { about = false })
                } else Home(resumes, onAbout = { about = true })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes++                              // read the placed widgets again
        WidgetUpdater.updateAllAsync(this)     // also restarts the minute tick after a force stop
    }
}

private data class Placed(val id: Int, val look: Look, val shape: Shape)

private fun placed(c: Context): List<Placed> = Kind.entries.flatMap { kind ->
    WidgetUpdater.ids(c, kind).map { Placed(it, LookStore.get(c, it) ?: Look.default(kind), placedShape(c, it, kind)) }
}

@Composable
private fun Home(resumes: Int, onAbout: () -> Unit) {
    val context = LocalContext.current
    val minute = rememberMinute()
    // Checked again each minute too, for a widget added while the app stays open
    val mine = remember(resumes, minute) { placed(context) }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val group = Group.entries[chosen]
    val wall = rememberLazyStaggeredGridState()
    LaunchedEffect(chosen) { wall.scrollToItem(0) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp)) {
            Text("Widgets", fontFamily = Serif, fontSize = 38.sp, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = onAbout) {
                Icon(painterResource(R.drawable.ic_info), "About", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Tabs(Group.entries.map { it.label }, chosen, Modifier.padding(top = 8.dp, bottom = 12.dp)) { chosen = it }

        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            state = wall,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp,
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalItemSpacing = 16.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            if (mine.isNotEmpty() && group == Group.ALL) item(key = "mine", span = StaggeredGridItemSpan.FullLine) { Mine(mine, minute) }
            items(Showcase.of(group), key = { it.key },
                span = { if (it.look.kind.wide) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane }) { show ->
                val name = Showcase.name(show.look)
                Column(Modifier.clip(RoundedCornerShape(26.dp)).clickable(onClickLabel = "Choose") {
                    context.startActivity(Intent(context, EditActivity::class.java).putExtra(EditActivity.NEW, show.look.toJson()))
                }) {
                    WidgetPreview(show.look, minute, name, Modifier.fillMaxWidth(), Shape(show.ratio), show.behind)
                    Text(name, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp))
                }
            }
        }
    }
}

/** The widgets that are on the home screen now, in the shape they have there. */
@Composable
private fun Mine(mine: List<Placed>, minute: Long) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 8.dp, topEnd = 34.dp, bottomEnd = 8.dp, bottomStart = 34.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical = 16.dp)
    ) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("On your home screen", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() })
            Text("Tap to change", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp).height(124.dp)
        ) {
            items(mine, key = { it.id }) { p ->
                // Low and wide ones, like the Ask bar, are kept narrow enough to see the next one
                val size = if (p.shape.ratio > 2f) Modifier.height((250 / p.shape.ratio).dp) else Modifier.height(124.dp)
                WidgetPreview(p.look, minute, "Change ${Showcase.name(p.look)}",
                    size.clip(RoundedCornerShape(26.dp)).clickable {
                        context.startActivity(
                            Intent(context, EditActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, p.id)
                        )
                    }, p.shape, pad = 6.dp)
            }
        }
    }
}

@Composable
private fun About(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().verticalScroll(rememberScrollState())) {
        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
            Icon(painterResource(R.drawable.ic_back), "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Image(
                painterResource(if (isSystemInDarkTheme()) R.drawable.numio_wordmark_on_dark else R.drawable.numio_wordmark_on_light),
                contentDescription = "Numio", modifier = Modifier.height(44.dp)
            )
            Text("Widgets by Numio", fontFamily = Serif, fontSize = 32.sp, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() })
            Fact("Private", "No internet, no ads, no tracking. What you type in the Ask bar is never saved. The app sees only the photos you choose.")
            Fact("Light", "Widgets redraw once a minute and never wake the phone. If your phone puts this app to sleep, " +
                "the clocks stop, so keep it out of your phone's list of sleeping apps.")
            Fact("Open", "Free and open source, GPL-3.0. Moon filmed by RR.")
            Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 32.dp))
        }
    }
}

@Composable
private fun Fact(title: String, text: String) {
    Column {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
        Text(text, fontSize = 15.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 2.dp))
    }
}
