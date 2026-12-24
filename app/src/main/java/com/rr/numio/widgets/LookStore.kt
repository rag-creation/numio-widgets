package com.rr.numio.widgets

import android.content.Context

/** Saves each placed widget's Look under its Android widget id. */
object LookStore {
    private const val PREFS = "widget_looks"
    private const val PENDING = "pending"
    private const val PENDING_AT = "pending_at"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(id: Int) = "look_$id"

    fun get(c: Context, id: Int): Look? = Look.fromJson(prefs(c).getString(key(id), null))

    fun save(c: Context, id: Int, look: Look) {
        prefs(c).edit().putString(key(id), look.toJson()).apply()
    }

    /** Every saved look as text, the one waiting to be placed included. */
    fun everything(c: Context): List<String> = prefs(c).all.values.filterIsInstance<String>()

    fun remove(c: Context, ids: IntArray) {
        prefs(c).edit().apply { ids.forEach { remove(key(it)) } }.apply()
    }

    /** After a phone restore Android gives the widgets new ids: move each look to its new id. */
    fun move(c: Context, old: IntArray, new: IntArray) {
        val saved = old.map { prefs(c).getString(key(it), null) }
        prefs(c).edit().apply {
            old.forEach { remove(key(it)) }
            new.forEachIndexed { i, id -> saved.getOrNull(i)?.let { putString(key(id), it) } }
        }.apply()
    }

    /** The design just tapped in the app, so the editor opens on it if the launcher shows the editor. */
    fun setPending(c: Context, look: Look) {
        prefs(c).edit().putString(PENDING, look.toJson()).putLong(PENDING_AT, System.currentTimeMillis()).apply()
    }

    fun pending(c: Context, kind: Kind): Look? {
        val age = System.currentTimeMillis() - prefs(c).getLong(PENDING_AT, 0)
        if (age !in 0..120_000) return null
        return Look.fromJson(prefs(c).getString(PENDING, null))?.takeIf { it.kind == kind }
    }
}
