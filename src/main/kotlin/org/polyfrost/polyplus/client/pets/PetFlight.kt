package org.polyfrost.polyplus.client.pets

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal object PetFlight {
    const val HEIGHT = 1.4
    private val LOW_LIFTS = doubleArrayOf(HEIGHT, 1.0, 0.6, 0.2, 0.1, 0.0)
    private val HIGH_LIFTS = doubleArrayOf(HEIGHT + 1.0, HEIGHT + 2.0)
    val RINGS = doubleArrayOf(1.6, 2.6)
    const val TRIES = 8

    fun interface Space {
        fun free(x: Double, y: Double, z: Double): Boolean
    }

    fun recall(ownerX: Double, ownerY: Double, ownerZ: Double, yaw: Double, space: Space, out: DoubleArray): Boolean =
        around(ownerX, ownerZ, yaw) { x, z -> place(x, ownerY, z, LOW_LIFTS, space, out) } ||
            around(ownerX, ownerZ, yaw) { x, z -> place(x, ownerY, z, HIGH_LIFTS, space, out) }

    inline fun around(ownerX: Double, ownerZ: Double, yaw: Double, attempt: (Double, Double) -> Boolean): Boolean {
        for (i in 0 until TRIES) {
            val turns = (i + 1) / 2
            val side = if (i % 2 == 1) 1.0 else -1.0
            val angle = yaw + side * turns * Math.PI * 2.0 / TRIES
            for (ring in RINGS) {
                val x = ownerX + sin(angle) * ring
                val z = ownerZ - cos(angle) * ring
                if (attempt(x, z) || attempt(floor(x) + 0.5, floor(z) + 0.5)) return true
            }
        }
        return false
    }

    private fun place(x: Double, ownerY: Double, z: Double, lifts: DoubleArray, space: Space, out: DoubleArray): Boolean {
        for (lift in lifts) {
            val y = ownerY + lift
            if (!space.free(x, y, z)) continue
            out[0] = x
            out[1] = y
            out[2] = z
            return true
        }
        return false
    }

    fun hover(up: Double, room: Double, height: Double): Double = max(0.0, min(up, room - height))
}
