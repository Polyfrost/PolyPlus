package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloEntityRef
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ColoredFire
import org.polyfrost.polyplus.server.apollo.Entity
import org.polyfrost.polyplus.server.apollo.Glow
import org.polyfrost.polyplus.server.apollo.Limb
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * What the server asked to change about how entities look: glow, coloured fire, hidden armor and body parts,
 * rainbow sheep and upside-down entities. Render mixins read it; it clears when the session ends.
 */
object ApolloEntityEffects {
    /** Glow with the entity's own team colour. */
    const val TEAM_COLOR = Int.MIN_VALUE
    private const val MAX_ENTRIES = 4096

    private val glow = ConcurrentHashMap<UUID, Int>()
    private val fire = ConcurrentHashMap<UUID, Int>()
    private val hiddenArmor = ConcurrentHashMap<UUID, Set<Limb.Armor>>()
    private val hiddenBody = ConcurrentHashMap<UUID, Set<Limb.Body>>()
    private val rainbow = EntitySet()
    private val flipped = EntitySet()

    @JvmStatic
    @Volatile
    var active = false
        private set

    fun initialize() {
        ApolloFeatures.on<Glow.Override> { put(glow, it.player, it.argb ?: TEAM_COLOR) }
        ApolloFeatures.on<Glow.Reset> { glow.remove(it.player); touch() }
        ApolloFeatures.on<Glow.ResetAll> { glow.clear(); touch() }
        ApolloFeatures.on<ColoredFire.Override> { put(fire, it.player, it.argb) }
        ApolloFeatures.on<ColoredFire.Reset> { fire.remove(it.player); touch() }
        ApolloFeatures.on<ColoredFire.ResetAll> { fire.clear(); touch() }
        ApolloFeatures.on<Limb.ArmorPieces> { update(hiddenArmor, it.player, it.pieces, it.hide) }
        ApolloFeatures.on<Limb.BodyParts> { update(hiddenBody, it.player, it.parts, it.hide) }
        ApolloFeatures.on<Entity.RainbowSheep> { rainbow.update(it.entities, it.enabled); touch() }
        ApolloFeatures.on<Entity.Flip> { flipped.update(it.entities, it.enabled); touch() }
        ApolloFeatures.onReset(::clear)
    }

    fun clear() {
        glow.clear()
        fire.clear()
        hiddenArmor.clear()
        hiddenBody.clear()
        rainbow.clear()
        flipped.clear()
        touch()
    }

    /** The glow colour (RGB, or [TEAM_COLOR]) the server set for this entity, or null for no Apollo glow. */
    @JvmStatic
    fun glowColor(uuid: UUID?): Int? = if (active && uuid != null) glow[uuid] else null

    /** True while the server has made at least one entity glow. */
    @JvmStatic
    fun hasGlow(): Boolean = active && glow.isNotEmpty()

    /** The fire colour (ARGB) the server set for this entity, or null for normal fire. */
    @JvmStatic
    fun fireColor(uuid: UUID?): Int? = if (active && uuid != null) fire[uuid] else null

    @JvmStatic
    fun isArmorHidden(uuid: UUID?, piece: Limb.Armor): Boolean = active && uuid != null && hiddenArmor[uuid]?.contains(piece) == true

    @JvmStatic
    fun isBodyPartHidden(uuid: UUID?, part: Limb.Body): Boolean = active && uuid != null && hiddenBody[uuid]?.contains(part) == true

    @JvmStatic
    fun hasHiddenBodyParts(uuid: UUID?): Boolean = active && uuid != null && hiddenBody.containsKey(uuid)

    @JvmStatic
    fun isRainbowSheep(entityId: Int, uuid: UUID?): Boolean = active && rainbow.contains(entityId, uuid)

    @JvmStatic
    fun isFlipped(entityId: Int, uuid: UUID?): Boolean = active && flipped.contains(entityId, uuid)

    private fun <V : Any> put(map: MutableMap<UUID, V>, key: UUID, value: V) {
        if (map.size >= MAX_ENTRIES && key !in map) return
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
                    if (ids.size + uuids.size >= MAX_ENTRIES) return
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
        fun clear() {
            ids.clear()
            uuids.clear()
        }
    }
}
