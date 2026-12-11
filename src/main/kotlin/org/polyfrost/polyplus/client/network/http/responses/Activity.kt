package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

data class Activity(
    val label: String,
    val kind: String? = null,
    val name: String? = null,
    val detail: String? = null,
    val startedAt: String? = null,
    val joinable: Boolean = false,
)

object ActivitySerializer : KSerializer<Activity?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Activity", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Activity? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeString().loose()?.let(::Activity)
        return when (element) {
            is JsonPrimitive -> element.contentOrNull.loose()?.let(::Activity)
            is JsonObject -> element.text("label")?.let { label ->
                Activity(
                    label = label,
                    kind = element.text("kind"),
                    name = element.text("name"),
                    detail = element.text("detail"),
                    startedAt = element.text("started_at"),
                    joinable = (element["joinable"] as? JsonPrimitive)?.booleanOrNull == true,
                )
            }
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: Activity?) {
        if (encoder !is JsonEncoder) {
            if (value == null) encoder.encodeNull() else encoder.encodeString(value.label)
            return
        }
        val element: JsonElement = value?.let {
            buildJsonObject {
                put("label", it.label)
                put("kind", it.kind)
                put("name", it.name)
                put("detail", it.detail)
                put("started_at", it.startedAt)
                put("joinable", it.joinable)
            }
        } ?: JsonNull
        encoder.encodeJsonElement(element)
    }

    private fun JsonObject.text(field: String): String? = (this[field] as? JsonPrimitive)?.contentOrNull.loose()

    private fun String?.loose(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}

object CustomStatusTextSerializer : LooseTextSerializer("CustomStatusText", "text")

abstract class LooseTextSerializer(name: String, private val field: String) : KSerializer<String?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeString()
        val label = when (element) {
            is JsonPrimitive -> element.contentOrNull
            is JsonObject -> (element[field] as? JsonPrimitive)?.contentOrNull
            else -> null
        }
        return label?.trim()?.takeIf { it.isNotEmpty() }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}
