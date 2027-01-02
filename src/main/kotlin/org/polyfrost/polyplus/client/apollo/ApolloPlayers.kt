package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Nametag
import org.polyfrost.polyplus.server.apollo.StaffMod
import java.util.UUID

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
//?} else {
/*import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player as Player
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

    /** The server's nametag for this player. While Lunar features are off only hidden nametags stay, since those are a rule. */
    fun override(uuid: UUID?): Nametag.Override? {
        if (!active || uuid == null) return null
        return overrides[uuid]?.takeIf { PolyPlusConfig.apolloEnabled || it.visibility == Nametag.Visibility.HIDDEN }
    }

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
    //? if > 1.8.9 {

    /**
     * Whether [entity]'s in-world nametag shows, given vanilla's answer. Apollo overrides render through vanilla's
     * nametag path like on Lunar: HIDDEN hides it, SHOWN forces it past the scoreboard team rule only. Players' tags
     * are left to the HUD while the staff Nametags mod is on.
     */
    @JvmStatic
    fun showsName(entity: Entity, vanilla: Boolean, distanceSq: Double): Boolean {
        if (entity !is LivingEntity) return vanilla
        if (entity is Player && ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)) return false
        val override = override(entity.uuid) ?: return vanilla
        if (isHidden(entity.uuid)) return false
        if (vanilla || override.visibility != Nametag.Visibility.SHOWN) return vanilla
        val mc = Minecraft.getInstance()
        val self = mc.player ?: return false
        if (entity == mc.cameraEntity || entity.isInvisibleTo(self) || ApolloOverlayRenderer.hudHidden(mc)) return false
        if (entity.isDiscrete && distanceSq >= SNEAKING_DISTANCE_SQ) return false
        return distanceSq < ApolloServerRules.nametagDistanceSquared(VANILLA_DISTANCE_SQ)
    }

    /** The server's nametag lines for this player, top line first; empty when it sent none. */
    @JvmStatic
    fun lines(uuid: UUID?): List<Component> = override(uuid)?.linesJson?.map(ApolloOverlayRenderer::parse).orEmpty()

    private const val SNEAKING_DISTANCE_SQ = 32.0 * 32.0
    private const val VANILLA_DISTANCE_SQ = 64.0 * 64.0
    //?}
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
    fun isEnabled(mod: StaffMod.Mod) = PolyPlusConfig.apolloEnabled && mod in granted && mod in enabled

    /** Toggles a granted mod; returns its new state, or null when the server hasn't granted it. */
    fun toggle(mod: StaffMod.Mod): Boolean? {
        if (!PolyPlusConfig.apolloEnabled || mod !in granted) return null
        val xray = isEnabled(StaffMod.Mod.XRAY)
        if (!enabled.add(mod)) enabled.remove(mod)
        if (xray != isEnabled(StaffMod.Mod.XRAY)) onXrayChanged()
        return isEnabled(mod)
    }
}
