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
 * Messages the client sends back to the server: the transfer module's ping and transfer responses, the mod
 * settings the client now uses and the answers to mod_setting requests.
 */
object ApolloReplies {
    private const val TYPE_PREFIX = "type.googleapis.com/lunarclient.apollo."
    private const val PING_RESPONSE = "transfer.v1.PingResponse"
    private const val TRANSFER_RESPONSE = "transfer.v1.TransferResponse"
    private const val SETTINGS = "configurable.v1.ConfigurableSettings"
    private const val MOD_SETTING = "mod_setting"
    private const val INSTALLED_MODS_RESPONSE = "modsetting.v1.InstalledModsResponse"
    private const val MOD_STATUS_RESPONSE = "modsetting.v1.ModStatusResponse"
    private const val MOD_SETTING_PAGE_SIZE = 100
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
        for ((key, value) in values) message.bytes(4, ProtoWriter().string(1, key).bytes(2, protoValue(value) ?: continue).bytes())
        return any(SETTINGS, message.bytes())
    }

    /**
     * The pages answering a mod_setting round-trip request, 100 options each like Lunar Client, and at least one.
     * Installed mods is always empty: PolyPlus has none of Lunar's mods. A [status] answer carries [values], the
     * settings PolyPlus reported this session, because Apollo drops every stored status for the player on page 0 and
     * keeps only what the pages list.
     */
    fun modSettingResponse(requestId: Transfer.RequestId, status: Boolean, values: Map<String, JsonPrimitive>, json: Boolean): List<ByteArray> {
        val type = if (status) MOD_STATUS_RESPONSE else INSTALLED_MODS_RESPONSE
        val pages = values.entries.chunked(MOD_SETTING_PAGE_SIZE).ifEmpty { listOf(emptyList()) }
        return pages.mapIndexed { page, entries ->
            if (json) {
                val fields = mutableListOf<Pair<String, JsonElement>>("request_id" to base64(requestId), "page" to JsonPrimitive(page), "total_pages" to JsonPrimitive(pages.size))
                if (status) fields += "mod_options" to JsonArray(entries.map { (key, value) -> JsonObject(mapOf("key" to JsonPrimitive(key), "value" to value)) })
                return@mapIndexed json(type, *fields.toTypedArray())
            }
            val message = ProtoWriter().bytes(1, requestId.bytes).int32(2, page).int32(3, pages.size)
            if (status) for ((key, value) in entries) message.bytes(4, ProtoWriter().string(1, key).bytes(2, protoValue(value) ?: continue).bytes())
            any(type, message.bytes())
        }
    }

    /** A `google.protobuf.Value`: string, bool or number. */
    private fun protoValue(value: JsonPrimitive): ByteArray? = when {
        value.isString -> ProtoWriter().string(3, value.content)
        value.booleanOrNull != null -> ProtoWriter().boolField(4, value.boolean)
        else -> value.doubleOrNull?.let { ProtoWriter().doubleField(2, it) }
    }?.bytes()

    private fun any(type: String, value: ByteArray) = ProtoWriter().string(1, TYPE_PREFIX + type).bytes(2, value).bytes()

    private fun base64(requestId: Transfer.RequestId) = JsonPrimitive(Base64.getEncoder().encodeToString(requestId.bytes))

    private fun json(type: String, vararg fields: Pair<String, JsonElement>): ByteArray =
        JsonObject(mapOf("@type" to JsonPrimitive(TYPE_PREFIX + type)) + fields).toString().toByteArray(Charsets.UTF_8)
}
