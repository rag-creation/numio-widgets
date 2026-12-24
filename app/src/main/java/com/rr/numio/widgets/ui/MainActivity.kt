package com.rr.numio.widgets.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.rr.numio.widgets.PinnedReceiver
import com.rr.numio.widgets.R
import com.rr.numio.widgets.WidgetUpdater

class MainActivity : ComponentActivity() {

    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WidgetsTheme { Home(resumes) } }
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
private fun Home(resumes: Int) {
    val context = LocalContext.current
    val minute = rememberMinute()
    // Checked again each minute too, for a widget added while the app stays open
    val mine = remember(resumes, minute) { placed(context) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        full {
            Column(Modifier.padding(top = 20.dp)) {
                Text("Widgets", fontSize = 32.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
                Text("Tap a design to put it on your home screen.",
                    fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (mine.isNotEmpty()) {
            full { Section("On your home screen", "Tap one to change it") }
            items(mine, key = { "placed_${it.id}" }, span = { GridItemSpan(if (it.look.kind.wide) 2 else 1) }) { p ->
                WidgetPreview(p.look, minute, "Edit ${name(p.look)}", Modifier.clickable {
                    context.startActivity(
                        Intent(context, EditActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, p.id)
                    )
                }, p.shape)
            }
        }

        Kind.entries.forEach { kind ->
            full { Section(kind.label, kind.size) }
            items(gallery(kind), key = { "${kind}_${it.style}" }, span = { GridItemSpan(if (kind.wide) 2 else 1) }) { look ->
                Column(Modifier.clickable { pin(context, look) }) {
                    WidgetPreview(look, minute, "Add ${name(look)}")
                    Text(name(look), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp))
                }
            }
        }

        full { About() }
    }
}

private fun name(look: Look) = Look.styles(look.kind).first { it.first == look.style }.second

private fun gallery(kind: Kind): List<Look> = Look.styles(kind).map { Look.default(kind, it.first) }

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.full(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Section(title: String, note: String) {
    Column(Modifier.padding(top = 16.dp)) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
        Text(note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun About() {
    Column(Modifier.padding(top = 32.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(
            painterResource(if (isSystemInDarkTheme()) R.drawable.numio_wordmark_on_dark else R.drawable.numio_wordmark_on_light),
            contentDescription = "Numio", modifier = Modifier.height(28.dp)
        )
        Text("Widgets by Numio ${BuildConfig.VERSION_NAME}. No internet, no ads, no tracking.\nFree and open source, GPL-3.0. Moon photo by RR.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ask the launcher to place this design. */
private fun pin(context: Context, look: Look) {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) {
        Toast.makeText(context, "Hold an empty spot on your home screen, then pick Widgets", Toast.LENGTH_LONG).show()
        return
    }
    LookStore.setPending(context, look)
    val (w, h) = when (look.kind) {
        Kind.POSTER -> 600 to 300
        Kind.ASK -> 600 to 130
        else -> 300 to 300
    }
    val extras = Bundle().apply {
        putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
            WidgetUpdater.views(context, look, w, h))
    }
    // Mutable: the launcher fills in the new widget's id
    val placed = PendingIntent.getBroadcast(
        context, 2,
        Intent(context, PinnedReceiver::class.java).putExtra(PinnedReceiver.LOOK, look.toJson()),
        PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    )
    manager.requestPinAppWidget(ComponentName(context, WidgetUpdater.provider(look.kind)), extras, placed)
}
