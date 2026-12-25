package com.rr.numio.widgets

import android.content.Context
import android.media.AudioManager
import android.widget.Toast

/** What the Mute widget switches: the ringtone (to vibrate) or the sound of music and videos. Neither needs a permission. */
object Sound {
    const val RINGTONE = "ringtone"
    const val MEDIA = "media"
    val CHOICES = listOf(RINGTONE to "Ringtone", MEDIA to "Music and videos")

    private fun audio(c: Context) = c.getSystemService(AudioManager::class.java)

    fun isMuted(c: Context, what: String): Boolean =
        if (what == MEDIA) audio(c).isStreamMute(AudioManager.STREAM_MUSIC)
        else audio(c).ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun toggle(c: Context, what: String) {
        val audio = audio(c)
        if (what == MEDIA) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0)
            return
        }
        try {
            audio.ringerMode = if (isMuted(c, what)) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE
        } catch (e: SecurityException) {
            // Only apps with access to Do Not Disturb may leave full silence, and this one doesn't ask for that
            Toast.makeText(c, "Your phone is on full silent. Use its volume buttons first.", Toast.LENGTH_LONG).show()
        }
    }
}
