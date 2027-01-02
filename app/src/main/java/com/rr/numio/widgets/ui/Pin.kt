package com.rr.numio.widgets.ui

import com.rr.numio.widgets.R
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.LookStore
import com.rr.numio.widgets.PinnedReceiver
import com.rr.numio.widgets.WidgetUpdater

/** Ask the launcher to place this design. */
fun pin(context: Context, look: Look) {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) {
        Toast.makeText(context, context.getString(R.string.toast_no_pin), Toast.LENGTH_LONG).show()
        return
    }
    LookStore.setPending(context, look)
    val (w, h) = when (look.kind) {
        Kind.POSTER, Kind.QUOTE, Kind.TIDE -> 600 to 300
        Kind.CALC -> 520 to 600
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
