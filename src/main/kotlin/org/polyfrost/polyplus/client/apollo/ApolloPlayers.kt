package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Nametag
import org.polyfrost.polyplus.server.apollo.StaffMod
import java.util.UUID

//? if > 1.8.9 {
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
//?} else {
/*import net.minecraft.entity.living.LivingEntity
import net.minecraft.entity.living.player.PlayerEntity as Player
*///?}
import java.util.concurrent.ConcurrentHashMap

/** Apollo nametag overrides: replaced nametag lines and forced visibility per player. */
object ApolloNametags {
    private const val MAX_PLAYERS = 1024

    private val overrides = ConcurrentHashMap<UUID, Nametag.Override>()

    @JvmStatic
    @Volatile
    var active = false
        private set

    fun initialize() {
        ApolloFeatures.on<Nametag.Override> {
            if (overrides.size >= MAX_PLAYERS && !overrides.containsKey(it.player)) return@on
            overrides[it.player] = it
            active = true
        }
        ApolloFeatures.on<Nametag.Reset> {
            overrides.remove(it.player)
            active = overrides.isNotEmpty()
        }
        ApolloFeatures.on<Nametag.ResetAll> { clear() }
        ApolloFeatures.onReset(::clear)
    }

    private fun clear() {
        overrides.clear()
        active = false
    }

    fun override(uuid: UUID?): Nametag.Override? = if (active && uuid != null) overrides[uuid] else null

    /** True when the server hid this player's nametag, unless the staff Nametags mod shows it anyway. */
    @JvmStatic
    fun isHidden(uuid: UUID): Boolean =
        override(uuid)?.visibility == Nametag.Visibility.HIDDEN && !ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)

    fun overrides(): Collection<Nametag.Override> = overrides.values

    /**
     * True when PolyPlus draws (or hides) this entity's nametag instead of vanilla: the server overrode it, or the staff
     * Nametags mod is on and it is a player.
     */
    @JvmStatic
    fun drawsNametag(entity: Any): Boolean {
        //? if > 1.8.9 {
        val living = entity as? LivingEntity ?: return false
        if (override(living.uuid) != null) return true
        return living is Player && ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)
        //?} else {
        /*val living = entity as? LivingEntity ?: return false
        if (override(living.uuid) != null) return true
        return living is Player && ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)
        *///?}
    }
}

/**
 * Apollo staff mods: the server grants staff the X-ray, BHop and Nametags mods. A granted mod starts on when the
 * server says so ("enabled by default") and the player can toggle it with `/polyplus staffmod <mod>`.
 */
object ApolloStaffMods {
    private val granted = ConcurrentHashMap.newKeySet<StaffMod.Mod>()
    private val enabled = ConcurrentHashMap.newKeySet<StaffMod.Mod>()

    /** Run when X-ray turns on or off, so its ore scan starts over. */
    @JvmStatic
    var onXrayChanged: () -> Unit = {}

    fun initialize() {
        ApolloFeatures.on<StaffMod.Enable> { message ->
            val xray = isEnabled(StaffMod.Mod.XRAY)
            granted += message.mods
            if (message.enabledByDefault) enabled += message.mods
            if (xray != isEnabled(StaffMod.Mod.XRAY)) onXrayChanged()
        }
        ApolloFeatures.on<StaffMod.Disable> { message ->
            val xray = isEnabled(StaffMod.Mod.XRAY)
            granted -= message.mods
            enabled -= message.mods
            if (xray != isEnabled(StaffMod.Mod.XRAY)) onXrayChanged()
        }
        ApolloFeatures.onReset {
            val xray = isEnabled(StaffMod.Mod.XRAY)
            granted.clear()
            enabled.clear()
            if (xray) onXrayChanged()
        }
    }

    @JvmStatic
    fun isGranted(mod: StaffMod.Mod) = mod in granted

    @JvmStatic
    fun isEnabled(mod: StaffMod.Mod) = mod in granted && mod in enabled

    /** Toggles a granted mod; returns its new state, or null when the server hasn't granted it. */
    fun toggle(mod: StaffMod.Mod): Boolean? {
        if (mod !in granted) return null
        val xray = isEnabled(StaffMod.Mod.XRAY)
        if (!enabled.add(mod)) enabled.remove(mod)
        if (xray != isEnabled(StaffMod.Mod.XRAY)) onXrayChanged()
        return isEnabled(mod)
    }
}
