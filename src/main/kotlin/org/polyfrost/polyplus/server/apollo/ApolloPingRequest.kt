package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

/**
 * The client's half of Apollo's ping marker module: asking the server to place a ping of one of the kinds it named
 * ([PingMarker.SetTypes]) where the player is looking. The server decides who sees it and answers with
 * [PingMarker.Display]. Built as protobuf, or as JSON for `apollo:json`.
 */
object ApolloPingRequest {
    private const val TYPE = "type.googleapis.com/lunarclient.apollo.pingmarker.v1.RequestPlayerPingMessage"

    /**
     * The server kind to ask for when the player sends a PolyPlus ping of [kind] (`go`, `danger`, ...): the server's
     * kind with the same name if it has one, else its first kind; null when it named none.
     */
    fun typeFor(kind: String, types: List<String>): String? =
        types.firstOrNull { it.equals(kind, ignoreCase = true) } ?: types.firstOrNull()

    fun encode(id: UUID, type: String, source: ApolloLocation, target: ApolloLocation, json: Boolean): ByteArray {
        if (json) {
            val fields: Map<String, JsonElement> = mapOf(
                "@type" to JsonPrimitive(TYPE),
                "id" to JsonObject(mapOf("high64" to unsigned(id.mostSignificantBits), "low64" to unsigned(id.leastSignificantBits))),
                "type" to JsonPrimitive(type),
                "source_location" to locationJson(source),
                "target_location" to locationJson(target),
            )
            return JsonObject(fields).toString().toByteArray(Charsets.UTF_8)
        }
        val uuid = ProtoWriter().fixed64(1, id.mostSignificantBits).fixed64(2, id.leastSignificantBits).bytes()
        val message = ProtoWriter().bytes(1, uuid).string(2, type).bytes(3, location(source)).bytes(4, location(target)).bytes()
        return ProtoWriter().string(1, TYPE).bytes(2, message).bytes()
    }

    private fun location(at: ApolloLocation): ByteArray =
        ProtoWriter().string(1, at.world).doubleField(2, at.x).doubleField(3, at.y).doubleField(4, at.z).bytes()

    private fun locationJson(at: ApolloLocation) = JsonObject(
        mapOf("world" to JsonPrimitive(at.world), "x" to JsonPrimitive(at.x), "y" to JsonPrimitive(at.y), "z" to JsonPrimitive(at.z)),
    )

    // fixed64 halves are unsigned in protobuf's JSON form
    private fun unsigned(value: Long) = JsonPrimitive(value.toULong().toString())
}
