package com.rr.numio.widgets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.widget.Toast

/** An app on this phone that can be opened. */
data class App(val id: String, val name: String)

/** The apps on the phone, for the Ask bar and for a tap on a widget: finding them, opening them, and handing them text. */
object Apps {
    const val MOST = 4

    /** Everything with an icon in the app drawer, except this app. Can be slow, so not for the main thread. */
    fun all(c: Context): List<App> {
        val pm = c.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { App(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.id != c.packageName }
            .distinctBy { it.id }
            .sortedBy { it.name.lowercase() }
    }

    fun open(c: Context, id: String): Intent? =
        c.packageManager.getLaunchIntentForPackage(id)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The picked apps that are still installed. */
    fun installed(c: Context, ids: List<String>): List<String> = ids.filter { open(c, it) != null }.take(MOST)

    fun name(c: Context, id: String): String = runCatching {
        c.packageManager.run { getApplicationLabel(getApplicationInfo(id, 0)).toString() }
    }.getOrDefault(id)

    fun icon(c: Context, id: String): Drawable? = runCatching { c.packageManager.getApplicationIcon(id) }.getOrNull()

    private fun share(text: String) = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    fun takesText(c: Context, id: String): Boolean =
        c.packageManager.queryIntentActivities(share("").setPackage(id), 0).isNotEmpty()

    /**
     * Opens the app with [text] already in it, through Android's normal Share.
     * An app that doesn't take shared text is just opened, with the text copied and ready to paste.
     * The text is never stored here.
     */
    fun send(c: Context, id: String, text: String) {
        val open = open(c, id) ?: return
        when {
            text.isBlank() -> c.startActivity(open)
            takesText(c, id) -> c.startActivity(share(text).setPackage(id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else -> {
                c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(c.getString(R.string.widget_ask), text))
                Toast.makeText(c, c.getString(R.string.toast_copied, name(c, id)), Toast.LENGTH_LONG).show()
                c.startActivity(open)
            }
        }
    }

    /** Android's own list of every app that takes text. */
    fun sendAnywhere(c: Context, text: String) {
        c.startActivity(Intent.createChooser(share(text), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
