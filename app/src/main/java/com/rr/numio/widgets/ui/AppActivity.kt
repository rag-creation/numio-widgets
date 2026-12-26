package com.rr.numio.widgets.ui

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.core.content.edit

/** Light or dark for the app's own screens. The widgets have their own colours. */
object ThemeChoice {
    const val PHONE = "phone"
    const val LIGHT = "light"
    const val DARK = "dark"

    private fun prefs(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE)

    fun get(c: Context): String = prefs(c).getString("theme", PHONE) ?: PHONE
    fun set(c: Context, theme: String) = prefs(c).edit { putString("theme", theme) }
}

/** A screen in the chosen theme. The system bars and everything else follow by themselves. */
abstract class AppActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        val night = when (ThemeChoice.get(base)) {
            ThemeChoice.LIGHT -> Configuration.UI_MODE_NIGHT_NO
            ThemeChoice.DARK -> Configuration.UI_MODE_NIGHT_YES
            else -> return
        }
        applyOverrideConfiguration(Configuration().apply {
            fontScale = 0f                     // 0 leaves the phone's own text size alone
            uiMode = night
        })
    }
}
