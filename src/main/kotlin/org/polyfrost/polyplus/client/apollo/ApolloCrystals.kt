package org.polyfrost.polyplus.client.apollo

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent

//? if > 1.8.9 {
import net.minecraft.core.component.DataComponents
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.component.ItemAttributeModifiers
//?} else {
/*import net.minecraft.entity.EnderCrystalEntity as EndCrystal
*///?}

/**
 * Apollo `crystal-optimizer` server rule: an end crystal the player hits disappears at once on the client instead of
 * waiting for the server, if the hit can damage it; a hit that can't (Weakness) is not sent at all. It comes back when
 * the server doesn't remove it, for example in a protected area.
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

    /**
     * Whether the hit can hurt the crystal, given the amplifiers of the player's Weakness and Strength (null when not
     * active), their attack damage attribute and the attack damage modifiers on their main hand item. Matches Lunar Client.
     */
    @JvmStatic
    fun damages(weakness: Int?, strength: Int?, attackDamage: Double, itemDamage: Double): Boolean {
        if (weakness == null) return true
        val weak = 4.0 * (weakness + 1)
        if (attackDamage > weak + 5.0) return true
        val strong = if (strength == null) 0.0 else 3.0 * (strength + 1)
        return attackDamage + itemDamage + strong - weak > 0.0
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
    @JvmStatic
    fun damages(player: Player): Boolean {
        val itemDamage = player.mainHandItem.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()
            .filter { it.attribute() == Attributes.ATTACK_DAMAGE }
            .sumOf { it.modifier().amount() }
        return damages(
            player.getEffect(MobEffects.WEAKNESS)?.amplifier,
            //? if >= 1.21.5 {
            player.getEffect(MobEffects.STRENGTH)?.amplifier,
            //?} else {
            /*player.getEffect(MobEffects.DAMAGE_BOOST)?.amplifier,
            *///?}
            player.getAttributeValue(Attributes.ATTACK_DAMAGE),
            itemDamage,
        )
    }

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
