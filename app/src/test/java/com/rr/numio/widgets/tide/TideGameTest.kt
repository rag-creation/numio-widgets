package com.rr.numio.widgets.tide

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TideGameTest {

    /** A careful player: aims for the middle of the next window, braking in time. */
    private fun play(game: TideGame, seconds: Float): TideGame {
        var t = 0f
        val dt = 1f / 60f
        var speed = 0f
        var last = game.tide
        while (t < seconds && !game.crashed) {
            val next = game.obstacles.filter { it.x + it.width > TideGame.BOAT_X - 0.05f }.minByOrNull { it.x }
            val target = next?.let { (it.lo + it.hi) / 2f } ?: 0.5f
            // Where the tide would stop if we started braking now
            val stopsAt = game.tide + speed * abs(speed) / (2 * TideGame.ACCEL)
            val hold = stopsAt < target
            game.update(dt, hold)
            speed = (game.tide - last) / dt
            last = game.tide
            t += dt
        }
        return game
    }

    @Test
    fun aCarefulPlayerCanAlwaysGetThrough() {
        // Many different worlds, each played for 6 minutes (well past full difficulty)
        for (seed in 1L..40L) {
            val game = play(TideGame(seed), 360f)
            assertFalse("seed $seed crashed at ${game.meters} m", game.crashed)
            assertTrue(game.meters > 1500)
        }
    }

    @Test
    fun doingNothingCrashesSoon() {
        val game = TideGame(7)
        var t = 0f
        while (t < 120f && !game.crashed) {
            game.update(1f / 60f, holding = false)
            t += 1f / 60f
        }
        assertTrue(game.crashed)
    }

    @Test
    fun windowsStayOnScreenAndGetNarrower() {
        val game = TideGame(3)
        game.obstacles.forEach {
            assertTrue(it.lo >= 0f && it.hi <= 1f && it.hi - it.lo >= 0.17f)
        }
    }
}
