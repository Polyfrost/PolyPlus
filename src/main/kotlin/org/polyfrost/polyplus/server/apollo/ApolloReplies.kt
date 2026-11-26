package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Base64

/** Messages the client sends back to the server: the transfer module's ping and transfer responses. */
object ApolloReplies {
    private const val TYPE_PREFIX = "type.googleapis.com/lunarclient.apollo."
    private const val PING_RESPONSE = "transfer.v1.PingResponse"
    private const val TRANSFER_RESPONSE = "transfer.v1.TransferResponse"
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

    private fun any(type: String, value: ByteArray) = ProtoWriter().string(1, TYPE_PREFIX + type).bytes(2, value).bytes()

    private fun base64(requestId: Transfer.RequestId) = JsonPrimitive(Base64.getEncoder().encodeToString(requestId.bytes))

    private fun json(type: String, vararg fields: Pair<String, JsonElement>): ByteArray =
        JsonObject(mapOf("@type" to JsonPrimitive(TYPE_PREFIX + type)) + fields).toString().toByteArray(Charsets.UTF_8)
}
