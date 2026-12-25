package com.rr.numio.widgets.tide

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rr.numio.widgets.WidgetUpdater
import com.rr.numio.widgets.ui.WidgetsTheme

/** The best run. It stays on the phone. */
object TideScore {
    internal fun prefs(c: Context) = c.getSharedPreferences("tide", Context.MODE_PRIVATE)
    fun best(c: Context): Int = prefs(c).getInt("best", 0)
}

/** The game TIDE on the whole screen, opened by tapping its widget. */
class TideActivity : ComponentActivity() {
    private var away by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WidgetsTheme { TideScreen(Modifier.fillMaxSize(), away) } }
    }

    override fun onPause() {
        super.onPause()
        away++
        WidgetUpdater.updateAllAsync(this)   // a new best goes on the widget
    }
}
