package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import org.polyfrost.polyplus.server.OneClientProtocol.MAX_TEXT_BYTES
import java.io.ByteArrayOutputStream

private const val WIRE_VARINT = 0
private const val WIRE_FIXED64 = 1
private const val WIRE_LENGTH = 2
private const val WIRE_FIXED32 = 5

/** Bounded protobuf reader; every problem with the input is an [IllegalArgumentException]. */
internal class ProtoReader(private val data: ByteArray, private var position: Int = 0, private val end: Int = data.size) {
    fun hasMore(): Boolean = position < end

    fun tag(): Int {
        val tag = varint()
        require(tag in 8..Int.MAX_VALUE) { "Bad tag $tag" }
        return tag.toInt()
    }

    fun varint(): Long {
        var value = 0L
        for (shift in 0 until 64 step 7) {
            val b = byte()
            value = value or ((b and 0x7F).toLong() shl shift)
            if (b and 0x80 == 0) return value
        }
        throw IllegalArgumentException("Varint is too long")
    }

    fun int32(): Int = varint().toInt()

    /** Zigzag-encoded `sint32`. */
    fun sint32(): Int {
        val raw = varint().toInt()
        return (raw ushr 1) xor -(raw and 1)
    }

    fun bool(): Boolean = varint() != 0L

    fun fixed64(): Long {
        var value = 0L
        for (shift in 0 until 64 step 8) value = value or (byte().toLong() shl shift)
        return value
    }

    fun fixed32(): Int {
        var value = 0
        for (shift in 0 until 32 step 8) value = value or (byte() shl shift)
        return value
    }

    fun float(): Float = Float.fromBits(fixed32())

    fun string(maxBytes: Int): String {
        val length = length()
        require(length <= maxBytes) { "String of $length bytes" }
        return String(data, position, length, Charsets.UTF_8).also { position += length }
    }

    fun byteArray(maxBytes: Int): ByteArray {
        val length = length()
        require(length <= maxBytes) { "Bytes field of $length bytes" }
        return data.copyOfRange(position, position + length).also { position += length }
    }

    fun message(): ProtoReader {
        val length = length()
        return ProtoReader(data, position, position + length).also { position += length }
    }

    fun skip(tag: Int) {
        val bytes = when (tag and 7) {
            WIRE_VARINT -> {
                varint()
                return
            }

            WIRE_FIXED64 -> 8

            WIRE_LENGTH -> length()

            WIRE_FIXED32 -> 4

            else -> throw IllegalArgumentException("Unsupported wire type ${tag and 7}")
        }
        require(bytes <= end - position) { "Truncated field" }
        position += bytes
    }

    /** Calls [field] with each field number; the callback must read or [skip] the value. */
    inline fun forEachField(field: (number: Int, tag: Int) -> Unit) {
        while (hasMore()) {
            val tag = tag()
            field(tag ushr 3, tag)
        }
    }

    private fun length(): Int {
        val length = varint()
        require(length in 0..(end - position).toLong()) { "Bad length $length" }
        return length.toInt()
    }

    private fun byte(): Int {
        require(position < end) { "Unexpected end of message" }
        return data[position++].toInt() and 0xFF
    }
}

internal class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun string(field: Int, value: String): ProtoWriter = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun bytes(field: Int, value: ByteArray): ProtoWriter {
        varint((field shl 3 or WIRE_LENGTH).toLong())
        varint(value.size.toLong())
        out.write(value, 0, value.size)
        return this
    }

    /** An int32 or enum field; proto3 leaves zero out. */
    fun int32(field: Int, value: Int): ProtoWriter {
        if (value == 0) return this
        varint((field shl 3 or WIRE_VARINT).toLong())
        varint(value.toLong())
        return this
    }

    /** A bool written even when false, as a `oneof` member must be. */
    fun boolField(field: Int, value: Boolean): ProtoWriter {
        varint((field shl 3 or WIRE_VARINT).toLong())
        varint(if (value) 1L else 0L)
        return this
    }

    /** A double written even when zero, as a `oneof` member must be. */
    fun doubleField(field: Int, value: Double): ProtoWriter {
        varint((field shl 3 or WIRE_FIXED64).toLong())
        val bits = value.toRawBits()
        for (i in 0 until 8) out.write(((bits ushr (8 * i)) and 0xFF).toInt())
        return this
    }

    /** A float written even when zero. */
    fun floatField(field: Int, value: Float): ProtoWriter {
        varint((field shl 3 or WIRE_FIXED32).toLong())
        val bits = value.toRawBits()
        for (i in 0 until 4) out.write((bits ushr (8 * i)) and 0xFF)
        return this
    }

    /** A fixed64 field (Apollo's UUID halves); proto3 leaves zero out. */
    fun fixed64(field: Int, value: Long): ProtoWriter {
        if (value == 0L) return this
        varint((field shl 3 or WIRE_FIXED64).toLong())
        for (i in 0 until 8) out.write(((value ushr (8 * i)) and 0xFF).toInt())
        return this
    }

    /** A sint32 (zigzag) field; proto3 leaves zero out. */
    fun sint32(field: Int, value: Int): ProtoWriter {
        if (value == 0) return this
        varint((field shl 3 or WIRE_VARINT).toLong())
        varint(((value shl 1) xor (value shr 31)).toLong() and 0xFFFFFFFFL)
        return this
    }

    /** An int64 field; proto3 leaves zero out. */
    fun int64(field: Int, value: Long): ProtoWriter {
        if (value == 0L) return this
        varint((field shl 3 or WIRE_VARINT).toLong())
        varint(value)
        return this
    }

    /** A bool field; proto3 leaves false out. */
    fun bool(field: Int, value: Boolean): ProtoWriter = if (value) boolField(field, true) else this

    private fun varint(value: Long) {
        var remaining = value
        while (remaining and 0x7FL.inv() != 0L) {
            out.write(((remaining and 0x7F) or 0x80).toInt())
            remaining = remaining ushr 7
        }
        out.write(remaining.toInt())
    }

    fun bytes(): ByteArray = out.toByteArray()
}

// proto3 JSON: fields may use the proto name or the lowerCamelCase name, and numbers may be quoted

internal fun JsonObject.field(vararg names: String): JsonElement? = names.firstNotNullOfOrNull { this[it] }

internal fun JsonObject.obj(vararg names: String): JsonObject? = field(*names) as? JsonObject

internal fun JsonObject.string(vararg names: String): String? = string(MAX_TEXT_BYTES, *names)

internal fun JsonObject.string(maxLength: Int, vararg names: String): String? {
    val element = field(*names) as? JsonPrimitive ?: return null
    if (!element.isString) return null
    require(element.content.length <= maxLength) { "${names[0]} is too long" }
    return element.content
}

internal fun JsonObject.bool(vararg names: String): Boolean {
    val element = field(*names) as? JsonPrimitive ?: return false
    return element.booleanOrNull ?: throw IllegalArgumentException("${names[0]} is not a boolean")
}

internal fun JsonObject.int(vararg names: String): Int {
    val element = field(*names) as? JsonPrimitive ?: return 0
    val value = element.content.toLongOrNull() ?: element.doubleOrNull?.takeIf { it == Math.rint(it) }?.toLong()
        ?: throw IllegalArgumentException("${names[0]} is not an integer")
    require(value in Int.MIN_VALUE..Int.MAX_VALUE) { "${names[0]} is out of range" }
    return value.toInt()
}

internal fun JsonObject.float(vararg names: String): Float {
    val element = field(*names) as? JsonPrimitive ?: return 0f
    return when (element.content) {
        "NaN" -> Float.NaN
        "Infinity" -> Float.POSITIVE_INFINITY
        "-Infinity" -> Float.NEGATIVE_INFINITY
        else -> element.doubleOrNull?.toFloat() ?: throw IllegalArgumentException("${names[0]} is not a number")
    }
}
