package org.polyfrost.polyplus.client.pets

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class PetExtent internal constructor(
    private val minX: Float,
    private val maxX: Float,
    private val minZ: Float,
    private val maxZ: Float,
    val top: Float,
) {
    fun reach(yawRadians: Float, towardX: Float, towardZ: Float): Float {
        val c = cos(yawRadians)
        val s = sin(yawRadians)
        val alongX = c * towardX + s * towardZ
        val alongZ = c * towardZ - s * towardX
        return max(minX * alongX, maxX * alongX) + max(minZ * alongZ, maxZ * alongZ)
    }
}
