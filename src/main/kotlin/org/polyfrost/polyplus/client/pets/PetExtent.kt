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

    companion object {
        internal fun of(positions: FloatArray, bones: IntArray, runs: IntArray, posed: FloatArray): PetExtent? {
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            for (run in 0 until runs.size / 4) {
                val start = runs[run * 4 + 1] * 4
                val end = start + runs[run * 4 + 2] * 4
                for (i in start until end) {
                    val b = bones[i] * 12
                    val px = positions[i * 3]
                    val py = positions[i * 3 + 1]
                    val pz = positions[i * 3 + 2]
                    val x = posed[b] * px + posed[b + 1] * py + posed[b + 2] * pz + posed[b + 3]
                    val y = posed[b + 4] * px + posed[b + 5] * py + posed[b + 6] * pz + posed[b + 7]
                    val z = posed[b + 8] * px + posed[b + 9] * py + posed[b + 10] * pz + posed[b + 11]
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                    if (z < minZ) minZ = z
                    if (z > maxZ) maxZ = z
                }
            }
            if (minX > maxX) return null
            return PetExtent(minX, maxX, minZ, maxZ, maxY)
        }
    }
}
