package org.polyfrost.polyplus.client.apollo

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent

//? if > 1.8.9 {
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
//?} else {
/*import net.minecraft.entity.EnderCrystalEntity as EndCrystal
*///?}

/**
 * Apollo `crystal-optimizer` server rule: an end crystal the player hits disappears at once on the client instead of
 * waiting for the server. It comes back when the server doesn't remove it, for example in a protected area.
 */
object ApolloCrystals {
    private const val WAIT_MS = 1000L

    private class Hit(val crystal: EndCrystal, val until: Long)

    private val hits = HashMap<Int, Hit>()

    fun initialize() {
        eventHandler { _: TickEvent.End -> if (hits.isNotEmpty()) restore(System.currentTimeMillis()) }
    }

    @JvmStatic
    fun hit(crystal: EndCrystal) {
        hits[crystal.id()] = Hit(crystal, System.currentTimeMillis() + WAIT_MS)
        //? if > 1.8.9 {
        crystal.discard()
        //?} else {
        /*Minecraft.getInstance().world?.removeEntity(crystal.id())
        *///?}
    }

    /** The server removed the entity with this id. */
    @JvmStatic
    fun removed(id: Int) {
        hits.remove(id)
    }

    private fun restore(now: Long) {
        val expired = hits.filterValues { it.until <= now }
        for ((id, hit) in expired) {
            hits.remove(id)
            restore(id, hit.crystal)
        }
    }

    //? if > 1.8.9 {
    private fun EndCrystal.id() = id

    private fun restore(id: Int, old: EndCrystal) {
        val level = Minecraft.getInstance().level ?: return
        if (old.level() !== level || level.getEntity(id) != null) return
        val crystal = EndCrystal(level, old.x, old.y, old.z)
        crystal.id = id
        crystal.uuid = old.uuid
        old.entityData.nonDefaultValues?.let(crystal.entityData::assignValues)
        level.addEntity(crystal)
    }
    //?} else {
    /*private fun EndCrystal.id() = networkId

    private fun restore(id: Int, old: EndCrystal) {
        val world = Minecraft.getInstance().world ?: return
        if (old.world !== world || world.getEntity(id) != null) return
        val crystal = EndCrystal(world, old.x, old.y, old.z)
        crystal.getSyncedData().update(old.getSyncedData().getAll())
        world.forceEntity(id, crystal)
    }
    *///?}
}
