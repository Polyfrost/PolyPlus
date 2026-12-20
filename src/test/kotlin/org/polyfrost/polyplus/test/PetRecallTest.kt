package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignalRecord
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignals
import org.polyfrost.polyplus.client.pets.PetBody
import org.polyfrost.polyplus.client.pets.PetBrain
import org.polyfrost.polyplus.client.pets.PetGoal
import org.polyfrost.polyplus.client.pets.PetOwner
import org.polyfrost.polyplus.client.pets.PetSimulation
import kotlin.math.sqrt

class PetRecallTest {
    private val leash = 3.0

    private fun lost(body: PetBody, owner: PetOwner, now: Double, embedded: Boolean = false, flying: Boolean = false): Boolean {
        val dx = body.x - owner.x
        val dy = body.y - owner.y
        val dz = body.z - owner.z
        body.distance = sqrt(dx * dx + dy * dy + dz * dz).toFloat()
        return PetSimulation.lost(body, owner, leash, flying, embedded, -64.0, now)
    }

    @Test
    fun `a pet left far behind is recalled after a moment, not at once`() {
        val body = PetBody(1L)
        val owner = PetOwner()
        owner.x = 30.0
        assertFalse(lost(body, owner, 0.0))
        assertFalse(lost(body, owner, 0.5))
        assertTrue(lost(body, owner, 1.1))
    }

    @Test
    fun `a pet that fell off a bridge is recalled unless the owner is flying`() {
        val body = PetBody(2L)
        val owner = PetOwner()
        owner.y = 70.0
        body.y = 60.0
        body.x = 2.0
        owner.signals = record(PlayerSignals.IS_FLYING)
        assertFalse(lost(body, owner, 0.0))
        assertFalse(lost(body, owner, 2.0))
        owner.signals = PlayerSignals.NEUTRAL
        assertFalse(lost(body, owner, 2.5))
        assertTrue(lost(body, owner, 3.5))
        val void = PetBody(3L)
        void.y = -70.0
        assertTrue(lost(void, owner, 0.0))
    }

    @Test
    fun `a pet trapped in blocks is recalled after a second`() {
        val body = PetBody(4L)
        val owner = PetOwner()
        owner.x = 2.0
        assertFalse(lost(body, owner, 0.0, embedded = true))
        assertFalse(lost(body, owner, 0.5, embedded = false))
        assertFalse(lost(body, owner, 1.2, embedded = true))
        assertTrue(lost(body, owner, 2.2, embedded = true))
    }

    @Test
    fun `a chasing pet that can't get closer is recalled, one that keeps closing in is not`() {
        val stuck = PetBody(5L)
        val moving = PetBody(6L)
        stuck.mind.goal = PetGoal.Follow
        moving.mind.goal = PetGoal.Follow
        val owner = PetOwner()
        owner.x = 9.0
        var recalled = false
        for (tick in 0..60) {
            val now = tick * 0.05
            assertFalse(lost(moving, owner, now))
            moving.x += 0.1
            recalled = recalled || lost(stuck, owner, now)
        }
        assertTrue(recalled)
    }

    @Test
    fun `a pet only gives way after staying in front of a busy owner`() {
        val body = PetBody(7L)
        val owner = PetOwner()
        owner.signals = record()
        owner.observe(0.0)
        owner.signals.swings++
        owner.observe(0.05)
        assertTrue(owner.busy(1.0))
        body.z = 3.0
        assertFalse(PetBrain.inWay(body, owner, 0.25, 0.6, 0.0))
        assertFalse(PetBrain.inWay(body, owner, 0.25, 0.6, 0.1))
        owner.headYaw = 180f
        assertFalse(PetBrain.inWay(body, owner, 0.25, 0.6, 0.2))
        owner.headYaw = 0f
        assertFalse(PetBrain.inWay(body, owner, 0.25, 0.6, 0.3))
        assertTrue(PetBrain.inWay(body, owner, 0.25, 0.6, 0.6))
        owner.headYaw = 45f
        assertTrue(PetBrain.inWay(body, owner, 0.25, 0.6, 0.65))
        owner.headYaw = 90f
        assertFalse(PetBrain.inWay(body, owner, 0.25, 0.6, 0.7))
    }

    private fun record(vararg signals: Int): PlayerSignalRecord {
        val record = PlayerSignalRecord()
        for (signal in signals) record.values[signal] = 1f
        return record
    }
}
