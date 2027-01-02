package com.rr.numio.widgets

import androidx.annotation.StringRes
import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast

/** The phone's flashlight. Switching it needs no permission, not even the one for the camera. */
object Torch {
    @Volatile var isOn = false
        private set

    // All of this only on the main thread
    private val main = Handler(Looper.getMainLooper())
    private var watching = false
    /** Android tells how the light is a moment after [watch] starts. */
    private var known = false

    private fun manager(c: Context) = c.getSystemService(CameraManager::class.java)

    /** The camera whose flash is used: the one on the back, or else any that has one. */
    private fun camera(c: Context): String? = try {
        val manager = manager(c)
        val flashes = manager.cameraIdList.filter { manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        flashes.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK } ?: flashes.firstOrNull()
    } catch (e: Exception) {
        Log.w("NumioWidgets", "No answer from the camera", e)
        null
    }

    /** Follows the light, so that the widgets are right when something else switches it, like the quick settings. */
    fun watch(c: Context) {
        val app = c.applicationContext
        main.post {
            if (watching) return@post
            watching = true
            val mine = camera(app) ?: return@post
            manager(app).registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(id: String, enabled: Boolean) {
                    if (id == mine) { known = true; set(app, enabled) }
                }
                // The camera app is using it
                override fun onTorchModeUnavailable(id: String) {
                    if (id == mine) { known = true; set(app, false) }
                }
            }, main)
        }
    }

    private fun set(c: Context, on: Boolean) {
        if (isOn == on) return
        isOn = on
        WidgetUpdater.showSwitches(c)
    }

    /** Switches the light, and calls [done] after that. */
    fun toggle(c: Context, done: () -> Unit = {}) {
        val app = c.applicationContext
        watch(app)
        val switch = Runnable {
            try {
                val camera = camera(app)
                if (camera == null) say(app, R.string.toast_no_light)
                else {
                    val on = !isOn
                    manager(app).setTorchMode(camera, on)
                    set(app, on)
                }
            } catch (e: CameraAccessException) {
                say(app, R.string.toast_camera_busy)
            } catch (e: Exception) {
                Log.w("NumioWidgets", "Could not switch the light", e)
                say(app, R.string.toast_light_stuck)
            } finally {
                done()
            }
        }
        // Right after the start it isn't known yet if the light is already on
        if (known) switch.run() else main.postDelayed(switch, 200)
    }

    private fun say(c: Context, @StringRes text: Int) = Toast.makeText(c, text, Toast.LENGTH_LONG).show()
}
