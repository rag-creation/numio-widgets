package com.rr.numio.widgets

import android.content.Context
import android.media.AudioManager
import android.widget.Toast

/** What the Mute widget switches: the ringtone (to vibrate), the sound of music and videos, or both. None needs a permission. */
object Sound {
    const val ALL = "all"
    const val RINGTONE = "ringer"
    const val MEDIA = "music"
    val CHOICES = listOf(ALL to R.string.sound_everything, RINGTONE to R.string.sound_ringtone, MEDIA to R.string.sound_media)

    private const val MUSIC = AudioManager.STREAM_MUSIC

    private fun audio(c: Context) = c.getSystemService(AudioManager::class.java)
    private fun prefs(c: Context) = c.getSharedPreferences("sound", Context.MODE_PRIVATE)

    private fun mediaMuted(c: Context) = audio(c).let { it.isStreamMute(MUSIC) || it.getStreamVolume(MUSIC) == 0 }
    private fun ringerMuted(c: Context) = audio(c).ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun isMuted(c: Context, what: String): Boolean = when (what) {
        MEDIA -> mediaMuted(c)
        RINGTONE -> ringerMuted(c)
        else -> mediaMuted(c) && ringerMuted(c)
    }

    fun toggle(c: Context, what: String) {
        val mute = !isMuted(c, what)
        if (what != RINGTONE) media(c, mute)
        if (what == RINGTONE) ringer(c, mute)
        else if (what == ALL) {
            // A phone that was on vibrate before must not start to ring when the music comes back
            if (mute) {
                val rang = !ringerMuted(c)
                prefs(c).edit().putBoolean("rang", rang).apply()
                if (rang) ringer(c, true)
            } else if (prefs(c).getBoolean("rang", false)) ringer(c, false)
        }
    }

    private fun ringer(c: Context, mute: Boolean) {
        try {
            audio(c).ringerMode = if (mute) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
        } catch (e: SecurityException) {
            // Only apps with access to Do Not Disturb may leave full silence, and this one doesn't ask for that
            Toast.makeText(c, c.getString(R.string.toast_silent), Toast.LENGTH_LONG).show()
        }
    }

    private fun media(c: Context, mute: Boolean) {
        val audio = audio(c)
        if (mute) {
            prefs(c).edit().putInt("volume", audio.getStreamVolume(MUSIC)).apply()
            audio.adjustStreamVolume(MUSIC, AudioManager.ADJUST_MUTE, 0)
            // In case a phone doesn't know muting: all the way down does the same
            if (!mediaMuted(c)) audio.setStreamVolume(MUSIC, 0, 0)
        } else {
            audio.adjustStreamVolume(MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            // It was turned down to nothing: back to what it was, or else to something quiet
            if (audio.getStreamVolume(MUSIC) == 0) {
                val before = prefs(c).getInt("volume", 0)
                audio.setStreamVolume(MUSIC, if (before > 0) before else (audio.getStreamMaxVolume(MUSIC) / 4).coerceAtLeast(1), 0)
            }
        }
    }
}
