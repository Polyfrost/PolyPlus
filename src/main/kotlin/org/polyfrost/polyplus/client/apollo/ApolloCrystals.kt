package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.core.component.DataComponents
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.component.ItemAttributeModifiers
//?}

/**
 * Apollo `crystal-optimizer` server rule, modern versions only like Lunar Client: an end crystal the player hits
 * disappears at once on the client instead of waiting for the server, if the hit can damage it; a hit that can't
 * (Weakness) is not sent at all.
 */
object ApolloCrystals {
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
    //?}
}
