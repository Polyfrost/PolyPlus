package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.polyfrost.polyplus.server.OneClientProtocol.MAX_KEY_BYTES
import java.util.UUID

/** Layouts of the `lunarclient.apollo.common.v1` (and `hud.v1`) types the modules share, and their mappers. */
internal object ApolloCommon {
    const val MAX_LINES = 32

    val UUID_SCHEMA = Schema("common.v1.Uuid", fixed64(1, "high64"), fixed64(2, "low64"))
    val COLOR = Schema("common.v1.Color", int32(1, "color"))
    val LOCATION = Schema("common.v1.Location", string(1, "world", MAX_KEY_BYTES), double(2, "x"), double(3, "y"), double(4, "z"))
    val CUBOID_2D = Schema("common.v1.Cuboid2D", double(1, "min_x"), double(2, "min_z"), double(3, "max_x"), double(4, "max_z"))
    val ENTITY_ID = Schema("common.v1.EntityId", int32(1, "entity_id"), message(2, "entity_uuid", UUID_SCHEMA))
    val HUD_POSITION = Schema("hud.v1.HudPosition", float(1, "x"), float(2, "y"))

    private val DECORATORS = listOf("", "obfuscated", "bold", "strikethrough", "underlined", "italic")
    val COMPONENT: Schema = Schema(
        "common.v1.Component",
        string(1, "content"),
        message(2, "color", COLOR),
        enumField(3, "decorators", DECORATORS.map { "TEXT_DECORATOR_" + it.uppercase().ifEmpty { "UNSPECIFIED" } }, repeated = true),
        messageRef(4, "children", repeated = true) { COMPONENT },
    )

    val ITEM_STACK_ICON = Schema(
        "common.v1.ItemStackIcon",
        int32(1, "item_id"),
        string(2, "item_name", MAX_KEY_BYTES),
        int32(3, "custom_model_data"),
    )
    private val SIMPLE_ICON = Schema("common.v1.SimpleResourceLocationIcon", string(1, "resource_location", MAX_KEY_BYTES), int32(2, "size"))
    private val ADVANCED_ICON = Schema(
        "common.v1.AdvancedResourceLocationIcon",
        string(1, "resource_location", MAX_KEY_BYTES),
        float(2, "width"), float(3, "height"), float(4, "min_u"), float(5, "max_u"), float(6, "min_v"), float(7, "max_v"),
    )
    private val RESOURCE_ICON = Schema("common.v1.ResourceLocationIcon", string(1, "resource_location", MAX_KEY_BYTES))
    val ICON = Schema(
        "common.v1.Icon",
        message(1, "item_stack", ITEM_STACK_ICON),
        message(2, "simple_resource_location", SIMPLE_ICON),
        message(3, "advanced_resource_location", ADVANCED_ICON),
        message(4, "resource_location", RESOURCE_ICON),
    )

    fun uuid(msg: Msg?): UUID? = msg?.let { UUID(it.long(1), it.long(2)) }

    fun requireUuid(msg: Msg, number: Int): UUID = uuid(msg.msg(number)) ?: throw IllegalArgumentException("Missing player UUID")

    /** ARGB, or null when the field is missing. */
    fun color(msg: Msg, number: Int): Int? = msg.msg(number)?.int(1)

    fun location(msg: Msg?): ApolloLocation? = msg?.let { ApolloLocation(it.string(1), it.double(2), it.double(3), it.double(4)) }

    fun hudPosition(msg: Msg?): ApolloHudPosition? = msg?.let { ApolloHudPosition(it.float(1), it.float(2)) }

    fun entityRef(msg: Msg): ApolloEntityRef = ApolloEntityRef(msg.int(1), uuid(msg.msg(2)))

    fun itemStack(msg: Msg?): ApolloIcon.Item? = msg?.let { ApolloIcon.Item(it.string(2).ifEmpty { null }, it.int(1), it.int(3)) }

    fun icon(msg: Msg?): ApolloIcon? {
        if (msg == null) return null
        msg.msg(1)?.let { return itemStack(it) }
        msg.msg(2)?.let { return ApolloIcon.Resource(it.string(1), it.int(2).toFloat(), it.int(2).toFloat()) }
        msg.msg(3)?.let {
            return ApolloIcon.Resource(it.string(1), it.float(2), it.float(3), it.float(4), it.float(5), it.float(6), it.float(7))
        }
        msg.msg(4)?.let { return ApolloIcon.Resource(it.string(1), 0f, 0f) }
        return null
    }

    /** Text lines: the adventure JSON field when the server sent it, else the older `Component` messages. */
    fun lines(msg: Msg, adventureField: Int, componentField: Int): List<String> {
        val json = msg.strings(adventureField)
        return capped(json.ifEmpty { msg.msgs(componentField).map(::componentJson) }, MAX_LINES, "text lines")
    }

    /** The first [cap] entries; the rest are cut and logged once per session. */
    fun <T> capped(list: List<T>, cap: Int, what: String): List<T> {
        if (list.size <= cap) return list
        ApolloFeatures.capHit(what, cap)
        return list.take(cap)
    }

    fun text(msg: Msg, adventureField: Int, componentField: Int): String =
        msg.string(adventureField).ifEmpty { msg.msg(componentField)?.let(::componentJson).orEmpty() }

    /** `common.v1.Component` as Minecraft/adventure JSON text. */
    fun componentJson(msg: Msg): String = componentObject(msg, 0).toString()

    private fun componentObject(msg: Msg, depth: Int): JsonObject {
        require(depth < 16) { "Text nested too deeply" }
        val fields = LinkedHashMap<String, JsonElement>()
        fields["text"] = JsonPrimitive(msg.string(1))
        color(msg, 2)?.let { fields["color"] = JsonPrimitive("#%06X".format(it and 0xFFFFFF)) }
        for (decorator in msg.ints(3)) DECORATORS.getOrNull(decorator)?.takeIf { it.isNotEmpty() }?.let { fields[it] = JsonPrimitive(true) }
        val children = msg.msgs(4)
        if (children.isNotEmpty()) fields["extra"] = JsonArray(children.map { componentObject(it, depth + 1) })
        return JsonObject(fields)
    }
}

data class ApolloLocation(val world: String, val x: Double, val y: Double, val z: Double)

data class ApolloHudPosition(val x: Float, val y: Float)

/** An entity by network id, with its UUID when the server sent one. */
data class ApolloEntityRef(val entityId: Int, val uuid: UUID?)

sealed interface ApolloIcon {
    /** An item, by registry name (`minecraft:diamond_sword`) or, on old servers, numeric id. */
    data class Item(val name: String?, val id: Int, val customModelData: Int) : ApolloIcon

    /** A texture; width and height are 0 when the server left the size to the client. */
    data class Resource(
        val location: String,
        val width: Float,
        val height: Float,
        val minU: Float = 0f,
        val maxU: Float = 1f,
        val minV: Float = 0f,
        val maxV: Float = 1f,
    ) : ApolloIcon
}
