package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Border
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Apollo borders: coloured walls around a rectangle that the player may be kept from entering or leaving. Lunar shows
 * them on 1.7 to 1.12, so only the 1.8.9 build draws them; the newer builds keep the state for tests.
 */
object ApolloBorders {
    private const val MAX_BORDERS = 64

    /** A border as shown: its current target, and where a resize started from. */
    class Shown(val display: Border.Display, private val from: DoubleArray?, private val startMs: Long) {
        /** minX, minZ, maxX, maxZ at [now], moving from the previous size when the server let it shrink or grow. */
        fun bounds(now: Long): DoubleArray {
            val target = target(display)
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
     * The walls (x1, z1, x2, z2, from the bottom to the top of the world) that block a move with velocity (vx, vz)
     * from (x, z), limited to those touching [box] (minX, minZ, maxX, maxZ). Like Lunar Client: a border walls off
     * any move that crosses it, and also holds the player in (no-exit) or out (no-entry).
     */
    fun walls(x: Double, z: Double, vx: Double, vz: Double, box: DoubleArray, now: Long): List<DoubleArray> {
        if (vx == 0.0 && vz == 0.0) return emptyList()
        val result = ArrayList<DoubleArray>()
        for (shown in shown()) {
            val (minX, minZ, maxX, maxZ) = shown.bounds(now)
            val wasInside = contains(minX, minZ, maxX, maxZ, x, z)
            val inside = contains(minX, minZ, maxX, maxZ, x + vx, z + vz)
            if (!shown.display.cancelEntry && !wasInside && !inside) continue
            if (!shown.display.cancelExit && wasInside && inside) continue
            for (wall in arrayOf(
                doubleArrayOf(minX, minZ, maxX, minZ),
                doubleArrayOf(minX, minZ, minX, maxZ),
                doubleArrayOf(maxX, minZ, maxX, maxZ),
                doubleArrayOf(minX, maxZ, maxX, maxZ),
            )) {
                if (wall[2] > box[0] && wall[0] < box[2] && wall[3] > box[1] && wall[1] < box[3]) result += wall
            }
        }
        return result
    }

    // block-based, like the vanilla world border Lunar Client builds borders on
    private fun contains(minX: Double, minZ: Double, maxX: Double, maxZ: Double, x: Double, z: Double): Boolean {
        val bx = floor(x)
        val bz = floor(z)
        return bx + 1 > minX && bx < maxX && bz + 1 > minZ && bz < maxZ
    }

    /** The bounds Lunar Client uses: corners put in order, and the max block itself inside the border. */
    private fun target(display: Border.Display) = doubleArrayOf(
        min(display.minX, display.maxX + 1),
        min(display.minZ, display.maxZ + 1),
        max(display.minX, display.maxX + 1),
        max(display.minZ, display.maxZ + 1),
    )
}
