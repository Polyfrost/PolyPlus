package org.polyfrost.polyplus.client.apollo

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.events.WorldEvent
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloEntityRef
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ColoredFire
import org.polyfrost.polyplus.server.apollo.Entity
import org.polyfrost.polyplus.server.apollo.Glow
import org.polyfrost.polyplus.server.apollo.Limb
import org.polyfrost.polyplus.server.apollo.ModuleOptions
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * What the server asked to change about how entities look: glow, coloured fire, hidden armor and body parts,
 * rainbow sheep and upside-down entities. Render mixins read it; it clears when the session ends. Entity ids only
 * mean something in one level, so id matches clear when the level changes. Coloured fire also drops when its player
 * unloads, unless the server set `persist-colors-on-unload`.
 */
object ApolloEntityEffects {
    /** Glow with the entity's own team colour. */
    const val TEAM_COLOR = Int.MIN_VALUE
    private const val MAX_ENTRIES = 4096

    private val glow = ConcurrentHashMap<UUID, Int>()
    private val fire = ConcurrentHashMap<UUID, Int>()
    private val fireLoaded = ConcurrentHashMap.newKeySet<UUID>()

    @Volatile
    var persistFireOnUnload = false
    private val hiddenArmor = ConcurrentHashMap<UUID, Set<Limb.Armor>>()
    private val hiddenBody = ConcurrentHashMap<UUID, Set<Limb.Body>>()
    private val rainbow = EntitySet()
    private val flipped = EntitySet()

    @JvmStatic
    @Volatile
    var active = false
        private set

    private val decorates get() = active && PolyPlusConfig.apolloEnabled

    private var initialized = false

    fun initialize() {
        if (initialized) return
        initialized = true
        ApolloFeatures.on<Glow.Override> { put(glow, it.player, it.argb ?: TEAM_COLOR) }
        ApolloFeatures.on<Glow.Reset> { glow.remove(it.player); touch() }
        ApolloFeatures.on<Glow.ResetAll> { glow.clear(); touch() }
        ApolloFeatures.on<ColoredFire.Override> {
            put(fire, it.player, it.argb)
            // a player who unloads before the next tick check still counts as having been loaded
            if (fire.containsKey(it.player) && isPlayerLoaded(it.player)) fireLoaded += it.player
        }
        ApolloFeatures.on<ColoredFire.Reset> { removeFire(it.player) }
        ApolloFeatures.on<ColoredFire.ResetAll> { fire.clear(); fireLoaded.clear(); touch() }
        ApolloFeatures.on<ModuleOptions> { options ->
            if (options.module != "colored_fire") return@on
            (options.properties["persist-colors-on-unload"] as? JsonPrimitive)?.booleanOrNull?.let { persistFireOnUnload = it }
        }
        ApolloFeatures.on<Limb.ArmorPieces> { update(hiddenArmor, it.player, it.pieces, it.hide) }
        ApolloFeatures.on<Limb.BodyParts> { update(hiddenBody, it.player, it.parts, it.hide) }
        ApolloFeatures.on<Entity.RainbowSheep> { rainbow.update(it.entities, it.enabled); touch() }
        ApolloFeatures.on<Entity.Flip> { flipped.update(it.entities, it.enabled); touch() }
        ApolloFeatures.onReset(::clear)
        eventHandler { _: WorldEvent.Load -> levelChanged() }
        eventHandler { _: TickEvent.End -> if (fire.isNotEmpty()) pruneFire(::isPlayerLoaded) }
    }

    fun clear() {
        persistFireOnUnload = false
        glow.clear()
        fire.clear()
        fireLoaded.clear()
        hiddenArmor.clear()
        hiddenBody.clear()
        rainbow.clear()
        flipped.clear()
        touch()
    }

    /** Drops the id matches of rainbow sheep and flipped entities: a new level reuses ids for other entities. */
    fun levelChanged() {
        rainbow.clearIds()
        flipped.clearIds()
        touch()
    }

    /** Drops the fire colour of players that were loaded and now aren't, unless the server keeps colours on unload. */
    fun pruneFire(isLoaded: (UUID) -> Boolean) {
        for (player in fire.keys) {
            when {
                isLoaded(player) -> fireLoaded += player
                player in fireLoaded && !persistFireOnUnload -> removeFire(player)
            }
        }
    }

    private fun removeFire(player: UUID) {
        fire.remove(player)
        fireLoaded.remove(player)
        touch()
    }

    private fun isPlayerLoaded(uuid: UUID): Boolean {
        //? if > 1.8.9 {
        return Minecraft.getInstance().level?.getPlayerByUUID(uuid) != null
        //?} else {
        /*return Minecraft.getInstance().level?.getPlayer(uuid) != null
        *///?}
    }

    /** The glow colour (RGB, or [TEAM_COLOR]) the server set for this entity, or null for no Apollo glow. */
    @JvmStatic
    fun glowColor(uuid: UUID?): Int? = if (decorates && uuid != null) glow[uuid] else null

    /** True while the server has made at least one entity glow. */
    @JvmStatic
    fun hasGlow(): Boolean = decorates && glow.isNotEmpty()

    /** The fire colour (ARGB) the server set for this entity, or null for normal fire. */
    @JvmStatic
    fun fireColor(uuid: UUID?): Int? = if (decorates && uuid != null) fire[uuid] else null

    @JvmStatic
    fun isArmorHidden(uuid: UUID?, piece: Limb.Armor): Boolean = active && uuid != null && hiddenArmor[uuid]?.contains(piece) == true

    @JvmStatic
    fun isBodyPartHidden(uuid: UUID?, part: Limb.Body): Boolean = active && uuid != null && hiddenBody[uuid]?.contains(part) == true

    @JvmStatic
    fun hasHiddenBodyParts(uuid: UUID?): Boolean = active && uuid != null && hiddenBody.containsKey(uuid)

    @JvmStatic
    fun isRainbowSheep(entityId: Int, uuid: UUID?): Boolean = decorates && rainbow.contains(entityId, uuid)

    @JvmStatic
    fun isFlipped(entityId: Int, uuid: UUID?): Boolean = decorates && flipped.contains(entityId, uuid)

    private fun <V : Any> put(map: MutableMap<UUID, V>, key: UUID, value: V) {
        if (map.size >= MAX_ENTRIES && key !in map) {
            ApolloFeatures.capHit("entity effects", MAX_ENTRIES)
            return
        }
        map[key] = value
        touch()
    }

    private fun <T> update(map: MutableMap<UUID, Set<T>>, player: UUID, items: Set<T>, hide: Boolean) {
        val current = map[player].orEmpty()
        val next = if (hide) current + items else current - items
        if (next.isEmpty()) map.remove(player) else put(map, player, next)
        touch()
    }

    private fun touch() {
        active = glow.isNotEmpty() || fire.isNotEmpty() || hiddenArmor.isNotEmpty() || hiddenBody.isNotEmpty() ||
            !rainbow.isEmpty() || !flipped.isEmpty()
    }

    /**
     * Entities by network id or UUID; Apollo sends both. Both are kept: a 1.8.9 client joining through ViaRewind never
     * learns a mob's real UUID, so there only the id matches.
     */
    private class EntitySet {
        private val ids = ConcurrentHashMap.newKeySet<Int>()
        private val uuids = ConcurrentHashMap.newKeySet<UUID>()

        fun update(refs: List<ApolloEntityRef>, add: Boolean) {
            for (ref in refs) {
                if (add) {
                    if (ids.size + uuids.size >= MAX_ENTRIES) {
                        ApolloFeatures.capHit("entity effects", MAX_ENTRIES)
                        return
                    }
                    // a missing id arrives as 0, which would otherwise match whichever entity has id 0
                    if (ref.uuid == null || ref.entityId != 0) ids += ref.entityId
                    ref.uuid?.let(uuids::add)
                } else {
                    ref.uuid?.let(uuids::remove)
                    ids -= ref.entityId
                }
            }
        }

        fun contains(id: Int, uuid: UUID?) = id in ids || (uuid != null && uuid in uuids)
        fun isEmpty() = ids.isEmpty() && uuids.isEmpty()
        fun clearIds() = ids.clear()
        fun clear() {
            ids.clear()
            uuids.clear()
        }
    }
}
