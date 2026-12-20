package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Border
import java.util.concurrent.ConcurrentHashMap

/**
 * Apollo borders: coloured walls around a rectangle that the player may be kept from entering or leaving. Lunar shows
 * them on 1.7 to 1.12, so only the 1.8.9 build draws them; the newer builds keep the state for tests.
 */
object ApolloBorders {
    private const val MAX_BORDERS = 64
    private const val EDGE = 1.0E-3

    /** A border as shown: its current target, and where a resize started from. */
    class Shown(val display: Border.Display, private val from: DoubleArray?, private val startMs: Long) {
        /** minX, minZ, maxX, maxZ at [now], moving from the previous size when the server let it shrink or grow. */
        fun bounds(now: Long): DoubleArray {
            val target = doubleArrayOf(display.minX, display.minZ, display.maxX, display.maxZ)
            val start = from ?: return target
            val durationMs = display.durationTicks * 50L
            if (durationMs <= 0) return target
            val t = ((now - startMs).toDouble() / durationMs).coerceIn(0.0, 1.0)
            return DoubleArray(4) { start[it] + (target[it] - start[it]) * t }
        }
    }

    private val borders = ConcurrentHashMap<String, Shown>()

    fun initialize() {
        ApolloFeatures.on<Border.Display> { display(it, System.currentTimeMillis()) }
        ApolloFeatures.on<Border.Remove> { borders.remove(it.id) }
        ApolloFeatures.on<Border.Reset> { borders.clear() }
        ApolloFeatures.onReset { borders.clear() }
    }

    fun display(display: Border.Display, now: Long) {
        val previous = borders[display.id]
        if (previous == null && borders.size >= MAX_BORDERS) return
        val from = if (previous != null && display.canShrinkOrExpand && display.durationTicks > 0) previous.bounds(now) else null
        borders[display.id] = Shown(display, from, now)
    }

    fun clear() = borders.clear()

    /** Borders in the player's current world. */
    fun shown(): List<Shown> = borders.values.filter { ApolloWorld.matches(it.display.world) }

    /**
     * The horizontal move (dx, dz) from (x, z) with every border's no-entry and no-exit rule applied: a move that would
     * cross such a border stops just short of it, or doesn't happen when that spot is across another border. Returns
     * null when nothing changes.
     */
    fun clampMove(x: Double, z: Double, dx: Double, dz: Double, now: Long): DoubleArray? {
        if (dx == 0.0 && dz == 0.0) return null
        var nx = x + dx
        var nz = z + dz
        var changed = false
        for (shown in shown()) {
            val d = shown.display
            if (!d.cancelEntry && !d.cancelExit) continue
            val (minX, minZ, maxX, maxZ) = shown.bounds(now)
            val wasInside = x > minX && x < maxX && z > minZ && z < maxZ
            val inside = nx > minX && nx < maxX && nz > minZ && nz < maxZ
            if (wasInside && !inside && d.cancelExit) {
                nx = within(nx, minX, maxX)
                nz = within(nz, minZ, maxZ)
                changed = true
            } else if (!wasInside && inside && d.cancelEntry) {
                // stay on the side the player came from
                when {
                    x <= minX -> nx = minX - EDGE
                    x >= maxX -> nx = maxX + EDGE
                    z <= minZ -> nz = minZ - EDGE
                    else -> nz = maxZ + EDGE
                }
                changed = true
            }
        }
        if (!changed) return null
        // stopping at one border can land the player across another one
        return if (forbidden(x, z, nx, nz, now)) doubleArrayOf(0.0, 0.0) else doubleArrayOf(nx - x, nz - z)
    }

    /** Whether going from (x, z) to (nx, nz) breaks any border's no-entry or no-exit rule. */
    fun forbidden(x: Double, z: Double, nx: Double, nz: Double, now: Long): Boolean = shown().any { it.forbids(x, z, nx, nz, now) }

    private fun Shown.forbids(x: Double, z: Double, nx: Double, nz: Double, now: Long): Boolean {
        val (minX, minZ, maxX, maxZ) = bounds(now)
        val wasInside = x > minX && x < maxX && z > minZ && z < maxZ
        val inside = nx > minX && nx < maxX && nz > minZ && nz < maxZ
        return if (wasInside) !inside && display.cancelExit else inside && display.cancelEntry
    }

    private fun within(value: Double, min: Double, max: Double): Double =
        if (max - min <= 2 * EDGE) (min + max) / 2 else value.coerceIn(min + EDGE, max - EDGE)
}
