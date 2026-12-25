package com.rr.numio.widgets.tide

import kotlin.math.abs
import kotlin.random.Random

/**
 * TIDE: you control the ocean, not the boat. Holding raises the tide, letting go lowers
 * it; the boat floats on the water a moment behind. Rocks need a high tide, bridges a low
 * one, gates a narrow window between both. Pure Kotlin (no Android), so it's unit-tested.
 *
 * Units: the screen is 1 wide; the boat sits at [BOAT_X]. The tide level and every
 * obstacle's safe window are 0 (lowest) to 1 (highest).
 */
class TideGame(seed: Long = System.nanoTime()) {

    enum class Kind { ROCK, BRIDGE, GATE }

    /** An obstacle; the boat is safe while its level is between [lo] and [hi]. */
    data class Obstacle(var x: Float, val width: Float, val lo: Float, val hi: Float, val kind: Kind)

    data class Pearl(var x: Float, val level: Float, var taken: Boolean = false)

    companion object {
        const val BOAT_X = 0.32f
        /** Half the boat's length; the hit box is a bit smaller, so near misses count. */
        const val BOAT_HALF = 0.06f
        private const val HIT_HALF = BOAT_HALF - 0.015f
        /** How far past an edge the boat may go before it hits (forgiving). */
        private const val LEVEL_GRACE = 0.025f

        /** Tide: acceleration while held / let go, top speed, in levels per second. */
        const val ACCEL = 2.6f
        const val MAX_SPEED = 0.85f
        /** How quickly the boat catches up with the water (higher is quicker). */
        private const val FOLLOW = 9f

        /** Only this share of the tide's top speed is ever needed to reach the next window. */
        const val FAIRNESS = 0.55f

        /** Fixed physics step: the game plays the same on every phone. */
        const val STEP = 1f / 120f

        const val METERS_PER_UNIT = 10f
        const val PEARL_BONUS = 25
    }

    private val random = Random(seed)

    /** The water's level and speed. */
    var tide = 0.35f
        private set
    private var tideSpeed = 0f

    /** The boat's level (a little behind the water) and its tilt (-1 to 1). */
    var boat = 0.35f
        private set
    var tilt = 0f
        private set

    /** Distance travelled, in screen widths. */
    var travelled = 0f
        private set
    var pearls = 0
        private set
    var crashed = false
        private set

    val obstacles = ArrayList<Obstacle>()
    val pearlsAhead = ArrayList<Pearl>()

    /** Where the next obstacle starts, and the middle of the last safe window. */
    private var nextAt = 1.8f
    private var lastCenter = 0.35f

    private var leftover = 0f

    val meters: Int get() = (travelled * METERS_PER_UNIT).toInt()
    val score: Int get() = meters + pearls * PEARL_BONUS

    /** 0 at the start, 1 from about 1500 m on. */
    val difficulty: Float get() = (meters / 1500f).coerceIn(0f, 1f)

    /** World speed, in screen widths per second. */
    val speed: Float get() = 0.30f + 0.32f * difficulty

    init {
        fill()
    }

    /** Runs the game for [dt] seconds in fixed steps. Returns true once crashed. */
    fun update(dt: Float, holding: Boolean): Boolean {
        if (crashed) return true
        leftover += dt.coerceAtMost(0.1f)
        while (leftover >= STEP && !crashed) {
            step(holding)
            leftover -= STEP
        }
        return crashed
    }

    private fun step(holding: Boolean) {
        val dt = STEP
        // The tide speeds up towards rising or falling, never beyond its top speed
        tideSpeed = (tideSpeed + (if (holding) ACCEL else -ACCEL) * dt).coerceIn(-MAX_SPEED, MAX_SPEED)
        tide += tideSpeed * dt
        if (tide <= 0f || tide >= 1f) {
            tide = tide.coerceIn(0f, 1f)
            tideSpeed = 0f
        }
        // The boat follows the water a moment behind, tilting as it rises or sinks
        val before = boat
        boat += (tide - boat) * (FOLLOW * dt).coerceAtMost(1f)
        tilt = (((boat - before) / dt) / MAX_SPEED).coerceIn(-1f, 1f)

        val move = speed * dt
        travelled += move
        nextAt -= move
        obstacles.forEach { it.x -= move }
        pearlsAhead.forEach { it.x -= move }
        obstacles.removeAll { it.x + it.width < -0.2f }
        pearlsAhead.removeAll { it.x < -0.2f }
        fill()

        for (o in obstacles) {
            val overlaps = o.x < BOAT_X + HIT_HALF && o.x + o.width > BOAT_X - HIT_HALF
            if (overlaps && (boat < o.lo - LEVEL_GRACE || boat > o.hi + LEVEL_GRACE)) {
                crashed = true
                return
            }
        }
        for (p in pearlsAhead) {
            if (!p.taken && abs(p.x - BOAT_X) < BOAT_HALF && abs(p.level - boat) < 0.08f) {
                p.taken = true
                pearls++
            }
        }
    }

    /** Keeps obstacles coming until two screens ahead. */
    private fun fill() {
        while (nextAt < 2.2f) add()
    }

    private fun add() {
        val d = difficulty
        // Warm-up: much wider windows for the first ~150 m, to learn the feel
        val warmup = 0.22f * (1f - meters / 150f).coerceIn(0f, 1f)
        val window = (0.42f - 0.24f * d) + warmup + random.nextFloat() * 0.06f
        val width = 0.10f + random.nextFloat() * 0.08f
        val gap = (1.10f - 0.45f * d) + random.nextFloat() * 0.30f

        // Fair: the new window's middle is never further than the tide can comfortably
        // travel in the time between the two obstacles
        // (timed at the fastest the world ever moves, so it stays fair as speed rises)
        val seconds = gap / 0.62f
        val reach = MAX_SPEED * FAIRNESS * seconds
        val half = window / 2f
        val low = maxOf(half + 0.05f, lastCenter - reach)
        val high = minOf(1f - half - 0.05f, lastCenter + reach)
        val center = if (low < high) low + random.nextFloat() * (high - low) else lastCenter.coerceIn(half + 0.05f, 1f - half - 0.05f)

        val gateChance = 0.15f + 0.45f * d
        val kind = when {
            random.nextFloat() < gateChance -> Kind.GATE
            random.nextBoolean() -> Kind.ROCK
            else -> Kind.BRIDGE
        }
        val lo = if (kind == Kind.BRIDGE) 0f else center - half
        val hi = if (kind == Kind.ROCK) 1f else center + half
        obstacles.add(Obstacle(nextAt, width, lo, hi, kind))

        // Sometimes a pearl in the gap before the next one, at a slightly risky level
        if (random.nextFloat() < 0.45f) {
            val offset = (0.12f + random.nextFloat() * 0.16f) * (if (random.nextBoolean()) 1 else -1)
            val level = (center + offset).coerceIn(0.08f, 0.92f)
            pearlsAhead.add(Pearl(nextAt + width + gap * 0.45f, level))
        }

        lastCenter = center
        nextAt += width + gap
    }
}
