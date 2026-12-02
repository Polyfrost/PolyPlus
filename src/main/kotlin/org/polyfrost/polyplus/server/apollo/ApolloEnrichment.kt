package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.util.UUID

/**
 * Apollo's packet enrichment: extra messages the client sends when the player attacks another player, opens or closes
 * chat or their inventory, or uses an item or a bucket, carrying the player's position and movement at that moment.
 * The server switches each one on with its `<kind>.send-packet` option; [ApolloPacketEnrichment][org.polyfrost.polyplus.client.apollo.ApolloPacketEnrichment]
 * sends only those. This builds the messages, as protobuf or as JSON for `apollo:json`.
 */
object ApolloEnrichment {
    const val MODULE = "packet_enrichment"
    private const val TYPE_PREFIX = "type.googleapis.com/lunarclient.apollo.packetenrichment.v1."

    enum class Kind(val option: String) {
        ATTACK("player-attack"),
        CHAT_OPEN("player-chat-open"),
        CHAT_CLOSE("player-chat-close"),
        INVENTORY_OPEN("player-inventory-open"),
        INVENTORY_CLOSE("player-inventory-close"),
        USE_ITEM("player-use-item"),
        USE_ITEM_BUCKET("player-use-item-bucket");

        val key = "$option.send-packet"
    }

    /** The player as Apollo's `PlayerInfo` describes them. */
    data class PlayerState(
        val uuid: UUID,
        val world: String,
        val x: Double,
        val y: Double,
        val z: Double,
        val yaw: Float,
        val pitch: Float,
        val sneaking: Boolean,
        val sprinting: Boolean,
        val jumping: Boolean,
        val forward: Float,
        val strafe: Float,
    )

    /** What the crosshair hit when a bucket was used. */
    sealed interface Hit {
        /** [direction] is the face, in Minecraft's order: down, up, north, south, west, east. */
        data class Block(val world: String, val x: Double, val y: Double, val z: Double, val blockX: Int, val blockY: Int, val blockZ: Int, val direction: Int) : Hit
        data class Entity(val world: String, val x: Double, val y: Double, val z: Double, val entityId: Int, val uuid: UUID?) : Hit
        data object Miss : Hit
    }

    private val DIRECTIONS = listOf("DIRECTION_DOWN", "DIRECTION_UP", "DIRECTION_NORTH", "DIRECTION_SOUTH", "DIRECTION_WEST", "DIRECTION_EAST")

    /** Which kinds the server switched on, from its options for this module (later updates merge into earlier ones). */
    fun enabled(current: Set<Kind>, moduleEnabled: Boolean, properties: Map<String, JsonElement>): Set<Kind> {
        if (!moduleEnabled) return emptySet()
        val result = current.toMutableSet()
        for (kind in Kind.entries) {
            val value = (properties[kind.key] as? JsonPrimitive)?.content ?: continue
            if (value.toBooleanStrictOrNull() == true) result += kind else result -= kind
        }
        return result
    }

    fun attack(timeMs: Long, target: PlayerState, attacker: PlayerState, distance: Double, json: Boolean): ByteArray {
        if (json) return json("PlayerAttackMessage", "packet_info" to packetInfoJson(timeMs), "target_info" to playerJson(target), "attacker_info" to playerJson(attacker), "distance" to JsonPrimitive(distance))
        return any("PlayerAttackMessage", ProtoWriter().bytes(1, packetInfo(timeMs)).bytes(2, player(target)).bytes(3, player(attacker)).doubleField(4, distance).bytes())
    }

    /** Chat or inventory opening or closing: these carry the player first and the packet info second. */
    fun screen(kind: Kind, timeMs: Long, state: PlayerState, json: Boolean): ByteArray {
        val type = when (kind) {
            Kind.CHAT_OPEN -> "PlayerChatOpenMessage"
            Kind.CHAT_CLOSE -> "PlayerChatCloseMessage"
            Kind.INVENTORY_OPEN -> "PlayerInventoryOpenMessage"
            Kind.INVENTORY_CLOSE -> "PlayerInventoryCloseMessage"
            else -> throw IllegalArgumentException("$kind is not a screen message")
        }
        if (json) return json(type, "player_info" to playerJson(state), "packet_info" to packetInfoJson(timeMs))
        return any(type, ProtoWriter().bytes(1, player(state)).bytes(2, packetInfo(timeMs)).bytes())
    }

    fun useItem(timeMs: Long, state: PlayerState, mainHand: Boolean, json: Boolean): ByteArray {
        if (json) return json("PlayerUseItemMessage", "packet_info" to packetInfoJson(timeMs), "player_info" to playerJson(state), "main_hand" to JsonPrimitive(mainHand))
        return any("PlayerUseItemMessage", ProtoWriter().bytes(1, packetInfo(timeMs)).bytes(2, player(state)).bool(3, mainHand).bytes())
    }

    fun useBucket(timeMs: Long, state: PlayerState, hit: Hit, json: Boolean): ByteArray {
        if (json) return json("PlayerUseItemBucketMessage", "packet_info" to packetInfoJson(timeMs), "player_info" to playerJson(state), "ray_trace_result" to hitJson(hit))
        return any("PlayerUseItemBucketMessage", ProtoWriter().bytes(1, packetInfo(timeMs)).bytes(2, player(state)).bytes(3, hit(hit)).bytes())
    }

    private fun packetInfo(timeMs: Long): ByteArray {
        val timestamp = ProtoWriter().int64(1, Math.floorDiv(timeMs, 1000L)).int32(2, (Math.floorMod(timeMs, 1000L) * 1_000_000L).toInt()).bytes()
        return ProtoWriter().bytes(1, timestamp).bytes()
    }

    private fun uuid(uuid: UUID): ByteArray = ProtoWriter().fixed64(1, uuid.mostSignificantBits).fixed64(2, uuid.leastSignificantBits).bytes()

    private fun location(world: String, x: Double, y: Double, z: Double): ByteArray =
        ProtoWriter().string(1, world).doubleField(2, x).doubleField(3, y).doubleField(4, z).bytes()

    private fun player(state: PlayerState): ByteArray {
        val position = ProtoWriter().bytes(1, location(state.world, state.x, state.y, state.z)).floatField(2, state.yaw).floatField(3, state.pitch).bytes()
        return ProtoWriter().bytes(1, uuid(state.uuid)).bytes(2, position)
            .bool(3, state.sneaking).bool(4, state.sprinting).bool(5, state.jumping)
            .floatField(6, state.forward).floatField(7, state.strafe).bytes()
    }

    private fun hit(hit: Hit): ByteArray = when (hit) {
        is Hit.Block -> {
            val block = ProtoWriter().string(1, hit.world).sint32(2, hit.blockX).sint32(3, hit.blockY).sint32(4, hit.blockZ).bytes()
            ProtoWriter().bytes(1, ProtoWriter().bytes(1, location(hit.world, hit.x, hit.y, hit.z)).bytes(2, block).int32(3, hit.direction + 1).bytes()).bytes()
        }
        is Hit.Entity -> {
            val id = ProtoWriter().int32(1, hit.entityId).also { w -> hit.uuid?.let { w.bytes(2, uuid(it)) } }.bytes()
            ProtoWriter().bytes(2, ProtoWriter().bytes(1, location(hit.world, hit.x, hit.y, hit.z)).bytes(2, id).bytes()).bytes()
        }
        Hit.Miss -> ProtoWriter().bytes(3, ByteArray(0)).bytes()
    }

    private fun packetInfoJson(timeMs: Long) = JsonObject(mapOf("instantiation_time" to JsonPrimitive(Instant.ofEpochMilli(timeMs).toString())))

    private fun toUnsignedString(value: Long): String = value.toULong().toString()

    // fixed64 halves are unsigned in protobuf's JSON form
    private fun uuidJson(uuid: UUID) = JsonObject(
        mapOf("high64" to JsonPrimitive(toUnsignedString(uuid.mostSignificantBits)), "low64" to JsonPrimitive(toUnsignedString(uuid.leastSignificantBits))),
    )

    private fun locationJson(world: String, x: Double, y: Double, z: Double) =
        JsonObject(mapOf("world" to JsonPrimitive(world), "x" to JsonPrimitive(x), "y" to JsonPrimitive(y), "z" to JsonPrimitive(z)))

    private fun playerJson(state: PlayerState) = JsonObject(
        mapOf(
            "player_uuid" to uuidJson(state.uuid),
            "location" to JsonObject(mapOf("location" to locationJson(state.world, state.x, state.y, state.z), "yaw" to JsonPrimitive(state.yaw), "pitch" to JsonPrimitive(state.pitch))),
            "sneaking" to JsonPrimitive(state.sneaking), "sprinting" to JsonPrimitive(state.sprinting), "jumping" to JsonPrimitive(state.jumping),
            "forward_speed" to JsonPrimitive(state.forward), "strafe_speed" to JsonPrimitive(state.strafe),
        ),
    )

    private fun hitJson(hit: Hit): JsonObject = when (hit) {
        is Hit.Block -> JsonObject(
            mapOf(
                "block" to JsonObject(
                    mapOf(
                        "hit_location" to locationJson(hit.world, hit.x, hit.y, hit.z),
                        "block_location" to JsonObject(mapOf("world" to JsonPrimitive(hit.world), "x" to JsonPrimitive(hit.blockX), "y" to JsonPrimitive(hit.blockY), "z" to JsonPrimitive(hit.blockZ))),
                        "direction" to JsonPrimitive(DIRECTIONS.getOrElse(hit.direction) { "DIRECTION_UNSPECIFIED" }),
                    ),
                ),
            ),
        )
        is Hit.Entity -> JsonObject(
            mapOf(
                "entity" to JsonObject(
                    mapOf(
                        "hit_location" to locationJson(hit.world, hit.x, hit.y, hit.z),
                        "entity_id" to JsonObject(mapOf("entity_id" to JsonPrimitive(hit.entityId)) + (hit.uuid?.let { mapOf("entity_uuid" to uuidJson(it)) } ?: emptyMap())),
                    ),
                ),
            ),
        )
        Hit.Miss -> JsonObject(mapOf("miss" to JsonObject(emptyMap())))
    }

    private fun any(type: String, value: ByteArray) = ProtoWriter().string(1, TYPE_PREFIX + type).bytes(2, value).bytes()

    private fun json(type: String, vararg fields: Pair<String, JsonElement>): ByteArray =
        JsonObject(mapOf("@type" to JsonPrimitive(TYPE_PREFIX + type)) + fields).toString().toByteArray(Charsets.UTF_8)
}
