package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import org.polyfrost.polyplus.server.ServerCommand
import java.util.Base64

/**
 * Messages the client sends back to the server: the transfer module's ping and transfer responses, and the mod
 * settings the client now uses.
 */
object ApolloReplies {
    private const val TYPE_PREFIX = "type.googleapis.com/lunarclient.apollo."
    private const val PING_RESPONSE = "transfer.v1.PingResponse"
    private const val TRANSFER_RESPONSE = "transfer.v1.TransferResponse"
    private const val SETTINGS = "configurable.v1.ConfigurableSettings"
    private const val MOD_SETTING = "mod_setting"
    private val PING_STATUS = listOf("STATUS_UNSPECIFIED", "STATUS_SUCCESS", "STATUS_TIMED_OUT")
    private val TRANSFER_STATUS = listOf("STATUS_UNSPECIFIED", "STATUS_ACCEPTED", "STATUS_REJECTED")

    /** One pinged server; [pingMs] is null when it didn't answer in time. */
    data class PingResult(val server: String, val pingMs: Int?)

    fun pingResponse(requestId: Transfer.RequestId, results: List<PingResult>, json: Boolean): ByteArray {
        if (json) {
            val data = results.map {
                JsonObject(
                    mapOf(
                        "server_ip" to JsonPrimitive(it.server),
                        "status" to JsonPrimitive(PING_STATUS[if (it.pingMs != null) 1 else 2]),
                        "ping" to JsonPrimitive(it.pingMs ?: 0),
                    ),
                )
            }
            return json(PING_RESPONSE, "request_id" to base64(requestId), "ping_data" to JsonArray(data))
        }
        val message = ProtoWriter().bytes(1, requestId.bytes)
        for (result in results) {
            message.bytes(2, ProtoWriter().string(1, result.server).int32(2, if (result.pingMs != null) 1 else 2).int32(3, result.pingMs ?: 0).bytes())
        }
        return any(PING_RESPONSE, message.bytes())
    }

    fun transferResponse(requestId: Transfer.RequestId, accepted: Boolean, json: Boolean): ByteArray {
        val status = if (accepted) 1 else 2
        if (json) return json(TRANSFER_RESPONSE, "request_id" to base64(requestId), "status" to JsonPrimitive(TRANSFER_STATUS[status]))
        return any(TRANSFER_RESPONSE, ProtoWriter().bytes(1, requestId.bytes).int32(2, status).bytes())
    }

    /**
     * The mod settings [commands] changed that the client really applies, with the value now in use ([current] reads
     * it, null when nothing here applies that key). Combat options belong to Apollo's combat module and are left out.
     */
    fun modSettingValues(commands: List<ServerCommand>, current: (String) -> JsonElement?): Map<String, JsonPrimitive> {
        val values = LinkedHashMap<String, JsonPrimitive>()
        for (command in commands) {
            if (command !is ServerCommand.SetOptions) continue
            for (key in command.values.keys) {
                if (key.startsWith("combat.") || key in values) continue
                val value = hexColor(current(key))
                if (value is JsonPrimitive && value !is JsonNull) values[key] = value
            }
        }
        return values
    }

    /** OneConfig stores a colour as [r, g, b, a], or under "rgba" when it has effects; Apollo reads it as hex ARGB. */
    private fun hexColor(value: JsonElement?): JsonElement? {
        val rgba = value as? JsonArray ?: (value as? JsonObject)?.get("rgba") as? JsonArray ?: return value
        val (r, g, b, a) = rgba.map { (it as JsonPrimitive).int }
        return JsonPrimitive(Integer.toHexString((a shl 24) or (r shl 16) or (g shl 8) or b))
    }

    /**
     * The values the client now uses for mod settings the server changed, as Apollo's `ConfigurableSettings` for the
     * `mod_setting` module; Apollo keeps them as the player's status and fires its option update event. Only
     * booleans, numbers and strings are sent.
     */
    fun modSettings(values: Map<String, JsonPrimitive>, json: Boolean): ByteArray {
        if (json) {
            return json(SETTINGS, "apollo_module" to JsonPrimitive(MOD_SETTING), "enable" to JsonPrimitive(true), "properties" to JsonObject(values))
        }
        val message = ProtoWriter().string(2, MOD_SETTING).boolField(3, true)
        for ((key, value) in values) {
            val protoValue = ProtoWriter()
            when {
                value.isString -> protoValue.string(3, value.content)
                value.booleanOrNull != null -> protoValue.boolField(4, value.boolean)
                else -> protoValue.doubleField(2, value.doubleOrNull ?: continue)
            }
            message.bytes(4, ProtoWriter().string(1, key).bytes(2, protoValue.bytes()).bytes())
        }
        return any(SETTINGS, message.bytes())
    }

    private fun any(type: String, value: ByteArray) = ProtoWriter().string(1, TYPE_PREFIX + type).bytes(2, value).bytes()

    private fun base64(requestId: Transfer.RequestId) = JsonPrimitive(Base64.getEncoder().encodeToString(requestId.bytes))

    private fun json(type: String, vararg fields: Pair<String, JsonElement>): ByteArray =
        JsonObject(mapOf("@type" to JsonPrimitive(TYPE_PREFIX + type)) + fields).toString().toByteArray(Charsets.UTF_8)
}
