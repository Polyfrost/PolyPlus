package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import org.polyfrost.polyplus.server.OneClientProtocol.MAX_TEXT_BYTES
import java.util.Base64

/**
 * A protobuf message layout, enough to read the same message from the wire format or from proto3 JSON. Field names
 * are the proto names; JSON may use them or their lowerCamelCase form.
 */
internal class Schema(val name: String, vararg fields: Field) {
    val byNumber: Map<Int, Field> = fields.associateBy { it.number }
    val byJsonName: Map<String, Field> = fields.flatMap { listOf(it.name to it, camel(it.name) to it) }.toMap()

    private companion object {
        fun camel(name: String) = name.split('_').mapIndexed { i, part -> if (i == 0) part else part.replaceFirstChar(Char::uppercaseChar) }.joinToString("")
    }
}

internal enum class Kind { STRING, BYTES, BOOL, INT32, SINT32, FLOAT, DOUBLE, FIXED64, ENUM, MESSAGE, DURATION }

internal class Field(
    val number: Int,
    val name: String,
    val kind: Kind,
    val repeated: Boolean = false,
    private val schemaRef: (() -> Schema)? = null,
    val enumNames: List<String> = emptyList(),
    val maxBytes: Int = MAX_TEXT_BYTES,
) {
    val schema: Schema get() = checkNotNull(schemaRef) { "$name has no message schema" }()
}

internal fun string(number: Int, name: String, maxBytes: Int = MAX_TEXT_BYTES, repeated: Boolean = false) =
    Field(number, name, Kind.STRING, repeated, maxBytes = maxBytes)
internal fun bytes(number: Int, name: String) = Field(number, name, Kind.BYTES, maxBytes = ApolloMessages.MAX_ID_BYTES)
internal fun bool(number: Int, name: String) = Field(number, name, Kind.BOOL)
internal fun int32(number: Int, name: String) = Field(number, name, Kind.INT32)
internal fun sint32(number: Int, name: String) = Field(number, name, Kind.SINT32)
internal fun float(number: Int, name: String) = Field(number, name, Kind.FLOAT)
internal fun double(number: Int, name: String) = Field(number, name, Kind.DOUBLE)
internal fun fixed64(number: Int, name: String) = Field(number, name, Kind.FIXED64)
internal fun duration(number: Int, name: String) = Field(number, name, Kind.DURATION)
internal fun message(number: Int, name: String, schema: Schema, repeated: Boolean = false) = Field(number, name, Kind.MESSAGE, repeated, { schema })

/** For a message that contains itself, such as `common.v1.Component`. */
internal fun messageRef(number: Int, name: String, repeated: Boolean = false, schema: () -> Schema) = Field(number, name, Kind.MESSAGE, repeated, schema)

/** [names] lists the enum's value names in number order, starting at 0 (`..._UNSPECIFIED`). */
internal fun enumField(number: Int, name: String, names: List<String>, repeated: Boolean = false) =
    Field(number, name, Kind.ENUM, repeated, enumNames = names)

/** One decoded message: field number to its values (several for a repeated field; the last one wins otherwise). */
internal class Msg(private val values: Map<Int, List<Any>>) {
    fun has(number: Int) = values[number]?.isNotEmpty() == true
    private fun last(number: Int): Any? = values[number]?.lastOrNull()

    fun string(number: Int): String = last(number) as? String ?: ""
    fun bytes(number: Int): ByteArray = last(number) as? ByteArray ?: ByteArray(0)
    fun bool(number: Int): Boolean = last(number) as? Boolean ?: false
    fun int(number: Int): Int = last(number) as? Int ?: 0
    fun float(number: Int): Float = last(number) as? Float ?: 0f
    fun double(number: Int): Double = last(number) as? Double ?: 0.0
    fun long(number: Int): Long = last(number) as? Long ?: 0L
    fun durationMs(number: Int): Long = last(number) as? Long ?: 0L

    // named after the type it reads, like the readers above
    @Suppress("MemberNameEqualsClassName")
    fun msg(number: Int): Msg? = last(number) as? Msg

    // the schema fixes the type of every field number, and callers ask for that one
    @Suppress("UNCHECKED_CAST")
    fun <T> list(number: Int): List<T> = values[number].orEmpty() as List<T>
    fun strings(number: Int): List<String> = list(number)
    fun ints(number: Int): List<Int> = list(number)
    fun msgs(number: Int): List<Msg> = list(number)
}

internal object ApolloMessages {
    const val MAX_ID_BYTES = 256
    const val MAX_REPEATED = 1024
    private const val MAX_DEPTH = 16
    private val DURATION = Regex("(-?\\d{1,12})(?:\\.(\\d{1,9}))?s")

    fun read(reader: ProtoReader, schema: Schema, depth: Int = 0): Msg {
        require(depth <= MAX_DEPTH) { "Message nested too deeply" }
        val values = HashMap<Int, MutableList<Any>>()
        reader.forEachField { number, tag ->
            val field = schema.byNumber[number]
            if (field == null) {
                reader.skip(tag)
                return@forEachField
            }
            val list = values.getOrPut(number) { ArrayList() }
            if (tag and 7 == 2 && field.kind.packable()) {
                // packed repeated scalars
                val packed = reader.message()
                while (packed.hasMore()) add(list, field, readScalar(packed, field))
            } else {
                add(list, field, readValue(reader, field, depth))
            }
        }
        return Msg(values)
    }

    fun read(json: JsonObject, schema: Schema, depth: Int = 0): Msg {
        require(depth <= MAX_DEPTH) { "Message nested too deeply" }
        val values = HashMap<Int, MutableList<Any>>()
        for ((key, element) in json) {
            val field = schema.byJsonName[key] ?: continue
            if (element is JsonNull) continue
            val list = values.getOrPut(field.number) { ArrayList() }
            if (field.repeated) {
                val array = element as? JsonArray ?: throw IllegalArgumentException("${field.name} is not a list")
                for (item in array) add(list, field, jsonValue(item, field, depth))
            } else {
                add(list, field, jsonValue(element, field, depth))
            }
        }
        return Msg(values)
    }

    private fun add(list: MutableList<Any>, field: Field, value: Any) {
        if (!field.repeated) list.clear()
        require(list.size < MAX_REPEATED) { "Too many ${field.name}" }
        list += value
    }

    private fun Kind.packable() = this != Kind.STRING && this != Kind.BYTES && this != Kind.MESSAGE && this != Kind.DURATION

    private fun readValue(reader: ProtoReader, field: Field, depth: Int): Any = when (field.kind) {
        Kind.STRING -> reader.string(field.maxBytes)
        Kind.BYTES -> reader.byteArray(field.maxBytes)
        Kind.MESSAGE -> read(reader.message(), field.schema, depth + 1)
        Kind.DURATION -> readDuration(reader.message())
        else -> readScalar(reader, field)
    }

    private fun readScalar(reader: ProtoReader, field: Field): Any = when (field.kind) {
        Kind.BOOL -> reader.bool()
        Kind.INT32, Kind.ENUM -> reader.int32()
        Kind.SINT32 -> reader.sint32()
        Kind.FLOAT -> finite(reader.float(), field)
        Kind.DOUBLE -> finite(Double.fromBits(reader.fixed64()), field)
        Kind.FIXED64 -> reader.fixed64()
        else -> throw IllegalArgumentException("${field.name} can't be packed")
    }

    private fun readDuration(reader: ProtoReader): Long {
        var seconds = 0L
        var nanos = 0L
        reader.forEachField { number, tag ->
            when (number) {
                1 -> seconds = reader.varint()
                2 -> nanos = reader.int32().toLong()
                else -> reader.skip(tag)
            }
        }
        return toMillis(seconds, nanos)
    }

    private fun jsonValue(element: JsonElement, field: Field, depth: Int): Any {
        if (field.kind == Kind.MESSAGE) {
            val obj = element as? JsonObject ?: throw IllegalArgumentException("${field.name} is not an object")
            return read(obj, field.schema, depth + 1)
        }
        val primitive = element as? JsonPrimitive ?: throw IllegalArgumentException("${field.name} is not a value")
        val content = primitive.content
        return when (field.kind) {
            Kind.STRING -> content.also { require(it.length <= field.maxBytes) { "${field.name} is too long" } }

            Kind.BYTES -> Base64.getDecoder().decode(content.replace('-', '+').replace('_', '/'))
                .also { require(it.size <= field.maxBytes) { "${field.name} is too long" } }

            Kind.BOOL -> primitive.booleanOrNull ?: throw IllegalArgumentException("${field.name} is not a boolean")

            Kind.INT32, Kind.SINT32 -> jsonLong(primitive, field).also {
                require(it in Int.MIN_VALUE..Int.MAX_VALUE) { "${field.name} is out of range" }
            }.toInt()

            Kind.FIXED64 -> content.toULongOrNull()?.toLong() ?: jsonLong(primitive, field)

            Kind.FLOAT -> finite(jsonDouble(primitive, field).toFloat(), field)

            Kind.DOUBLE -> finite(jsonDouble(primitive, field), field)

            Kind.ENUM -> field.enumNames.indexOf(content).takeIf { it >= 0 } ?: jsonLong(primitive, field).toInt()

            Kind.DURATION -> parseDuration(content)

            Kind.MESSAGE -> error("unreachable")
        }
    }

    // NaN or infinite coordinates, sizes and scales would leak into positions and rendering; the message is dropped instead.
    private fun finite(value: Float, field: Field): Float = value.also { require(it.isFinite()) { "${field.name} is not finite" } }

    private fun finite(value: Double, field: Field): Double = value.also { require(it.isFinite()) { "${field.name} is not finite" } }

    private fun jsonLong(primitive: JsonPrimitive, field: Field): Long =
        primitive.content.toLongOrNull() ?: primitive.doubleOrNull?.takeIf { it == Math.rint(it) && Math.abs(it) < 9.0e18 }?.toLong()
            ?: throw IllegalArgumentException("${field.name} is not an integer")

    private fun jsonDouble(primitive: JsonPrimitive, field: Field): Double = when (primitive.content) {
        "NaN" -> Double.NaN
        "Infinity" -> Double.POSITIVE_INFINITY
        "-Infinity" -> Double.NEGATIVE_INFINITY
        else -> primitive.doubleOrNull ?: throw IllegalArgumentException("${field.name} is not a number")
    }

    fun parseDuration(text: String): Long {
        val match = DURATION.matchEntire(text) ?: throw IllegalArgumentException("Bad duration $text")
        val nanos = match.groupValues[2].padEnd(9, '0').toLong()
        return toMillis(match.groupValues[1].toLong(), nanos)
    }

    fun toMillis(seconds: Long, nanos: Long): Long =
        Math.clamp(seconds, 0L, Int.MAX_VALUE.toLong()) * 1000 + Math.clamp(nanos, 0L, 999_999_999L) / 1_000_000
}
