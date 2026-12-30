package org.polyfrost.polyplus.client.pets

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

internal object PetFlight {
    const val HEIGHT = 1.4
    private val LIFTS = doubleArrayOf(HEIGHT, HEIGHT + 1.0, HEIGHT + 2.0, 1.0, 0.6, 0.2, 0.1)

    fun interface Space {
        fun free(x: Double, y: Double, z: Double): Boolean
    }

    fun place(x: Double, ownerY: Double, z: Double, space: Space, out: DoubleArray): Boolean {
        for (lift in LIFTS) {
            val y = ownerY + lift
            if (!space.free(x, y, z)) continue
            out[0] = x
            out[1] = y
            out[2] = z
            return true
        }
        return false
    }

    fun centre(block: Double): Double = floor(block) + 0.5

    fun hover(up: Double, room: Double, height: Double): Double = max(0.0, min(up, room - height))
}
