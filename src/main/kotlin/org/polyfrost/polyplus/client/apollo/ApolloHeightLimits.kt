package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.HeightLimit
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Build height limits an Apollo server set per world (its height limit module). Once the player gets close,
 * [ApolloHeightLimitHud] shows how many blocks they can still stack and [ApolloHeightLimitRenderer] draws the limit as a
 * plane over the blocks around them.
 */
object ApolloHeightLimits {
    /** The HUD counter shows from this many blocks below the limit. */
    const val WARN_BLOCKS = 10
    private const val MAX_WORLDS = 64

    /** How many blocks out from the player the plane at the limit reaches. */
    const val PLANE_RADIUS = 6

    private val limits = ConcurrentHashMap<String, HeightLimit.Override>()

    fun initialize() {
        ApolloFeatures.on<HeightLimit.Override> {
            if (it.limit < 1) return@on
            if (limits.size >= MAX_WORLDS && !limits.containsKey(it.world)) return@on
            limits[it.world] = it
        }
        ApolloFeatures.on<HeightLimit.Remove> { limits.remove(it.world) }
        ApolloFeatures.on<HeightLimit.Reset> { limits.clear() }
        ApolloFeatures.onReset { limits.clear() }
    }

    /** The limit for the world the player is in, if the server set one. */
    fun current(): HeightLimit.Override? {
        if (limits.isEmpty()) return null
        val world = ApolloWorld.current
        // the server names its worlds; until it says which one the player is in, a single limit is the only candidate
        return limits[world] ?: if (world.isEmpty() && limits.size == 1) limits.values.first() else null
    }

    /** Blocks the player can still place above their feet before the limit (the limit is the first Y where placing is denied). */
    fun blocksLeft(limit: Int, feetY: Double): Int = (limit - floor(feetY).toInt()).coerceAtLeast(0)

    /** The counter's text after the limit's name: what's left, or that the limit is reached. */
    fun status(blocks: Int): String = when (blocks) {
        0 -> "limit reached"
        1 -> "1 block left"
        else -> "$blocks blocks left"
    }

    /** Green with room to spare, yellow when close, red at the last few blocks. */
    fun argb(blocks: Int): Int = when {
        blocks <= 3 -> 0xFFFF5555.toInt()
        blocks <= 6 -> 0xFFFFD23F.toInt()
        else -> 0xFF55FF55.toInt()
    }

    /** What the counter shows for the player's feet at [feetY], or null while they're not close to the limit. */
    fun shown(feetY: Double): Pair<HeightLimit.Override, Int>? {
        if (!PolyPlusConfig.apolloHeightLimit) return null
        val limit = current() ?: return null
        val blocks = blocksLeft(limit.limit, feetY)
        return if (blocks > WARN_BLOCKS) null else limit to blocks
    }

    /** The plane's opacity: faint at the edge of the warning range, strongest once the limit is reached. */
    fun planeAlpha(blocks: Int): Float = 0.2f + 0.5f * (1f - blocks.coerceIn(0, WARN_BLOCKS) / WARN_BLOCKS.toFloat())

    /** How much of the plane's opacity is left this far out from the player: it fades out towards [PLANE_RADIUS]. */
    fun planeFade(dx: Double, dz: Double): Float = (1.0 - sqrt(dx * dx + dz * dz) / PLANE_RADIUS).coerceIn(0.0, 1.0).toFloat()

    /** The plane sits on top of the last buildable block, where placing is denied. */
    fun planeY(limit: Int): Double = limit.toDouble()

    fun count() = limits.size
}
