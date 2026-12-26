package com.rr.numio.widgets.tide

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.topRight
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Plays the game on its real screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xhdpi")
class TideScreenTest {
    @get:Rule val rule = createEmptyComposeRule()

    @Test fun playPauseAndCrash() {
        // The game never stands still, so the test moves the time itself
        rule.mainClock.autoAdvance = false
        val scenario = ActivityScenario.launch(TideActivity::class.java)
        fun wait(ms: Long) = rule.mainClock.advanceTimeBy(ms)
        fun shot(name: String) = scenario.onActivity {
            val v = it.window.decorView
            val pic = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(pic))
            File(File("build/previews").apply { mkdirs() }, "tide_screen_$name.png").outputStream().use { f -> pic.compress(Bitmap.CompressFormat.PNG, 100, f) }
        }
        val sea = rule.onNodeWithContentDescription("TIDE game", substring = true)
        wait(500)
        rule.onNodeWithText("Hold anywhere to raise the tide").assertExists()
        shot("start")

        sea.performTouchInput { down(center) }
        wait(700)
        rule.onNodeWithText("Hold anywhere to raise the tide").assertDoesNotExist()
        rule.onNodeWithText("Rising\u2026").assertExists()
        shot("playing")

        // Something comes in front, and the player comes back to a waiting game
        scenario.moveToState(Lifecycle.State.STARTED); scenario.moveToState(Lifecycle.State.RESUMED)
        wait(200)
        rule.onNodeWithText("Paused").assertExists()
        shot("paused")
        wait(5000)
        rule.onNodeWithText("Paused").assertExists()
        sea.performTouchInput { up() }

        // The button at the top right goes on
        sea.performTouchInput { click(topRight + androidx.compose.ui.geometry.Offset(-60f, 60f)) }
        wait(200)
        rule.onNodeWithText("Paused").assertDoesNotExist()

        // Without a hand on the sea the boat soon hits something, and the run is kept
        var waited = 0
        while (waited < 120 && TideScore.best(RuntimeEnvironment.getApplication()) == 0) { wait(1000); waited++ }
        wait(200)
        shot("over")
        rule.onNodeWithText("Play again").assertExists()
        val best = TideScore.best(RuntimeEnvironment.getApplication())
        assertTrue("$best", best > 0)
        rule.onNodeWithText("Play again").performTouchInput { click() }
        wait(300)
        rule.onNodeWithText("Play again").assertDoesNotExist()
        assertEquals(best, TideScore.best(RuntimeEnvironment.getApplication()))
        scenario.close()
    }
}
