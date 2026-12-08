package org.polyfrost.polyplus.client.lobby

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.joml.Vector2f
import org.joml.Vector3f
import org.polyfrost.polyplus.client.utils.optionalArray
import org.polyfrost.polyplus.client.utils.optionalFloat
import org.polyfrost.polyplus.client.utils.optionalInt
import org.polyfrost.polyplus.client.utils.optionalObject
import org.polyfrost.polyplus.client.utils.optionalString
import org.polyfrost.polyplus.client.utils.toVec2
import org.polyfrost.polyplus.client.utils.toVec3

internal class PropGeometry(val textureWidth: Int, val textureHeight: Int, val bones: Map<String, PropBone>) {
    val order: List<String> = sorted()

    private fun sorted(): List<String> {
        val placed = LinkedHashSet<String>()
        while (placed.size < bones.size) {
            val before = placed.size
            for (bone in bones.values) {
                if (bone.name in placed) continue
                if (bone.parent !in bones || bone.parent in placed) placed += bone.name
            }
            if (placed.size == before) break
        }
        return placed.toList()
    }
}

internal class PropBone(val name: String, val parent: String, val pivot: Vector3f, val rotation: Vector3f, val cubes: List<PropCube>)

internal class PropCube(
    val origin: Vector3f,
    val size: Vector3f,
    val inflate: Float,
    val pivot: Vector3f?,
    val rotation: Vector3f,
    val north: PropFace?,
)

internal class PropFace(val uv: Vector2f, val size: Vector2f)

internal object PropGeometryParser {
    private const val DEFAULT_TEXTURE_SIZE = 64

    fun parse(root: JsonObject): PropGeometry {
        val geometry = geometry(root)
        val description = geometry.optionalObject("description")
        val bones = LinkedHashMap<String, PropBone>()
        for (element in geometry.optionalArray("bones")) {
            val bone = bone(element.asJsonObject)
            bones[bone.name] = bone
        }
        return PropGeometry(
            description.optionalInt("texture_width", DEFAULT_TEXTURE_SIZE),
            description.optionalInt("texture_height", DEFAULT_TEXTURE_SIZE),
            bones,
        )
    }

    fun lengths(root: JsonObject): Map<String, Double> =
        root.optionalObject("animations").entrySet().associate { (name, value) -> name to value.optionalFloat("animation_length").toDouble() }

    private fun geometry(root: JsonObject): JsonObject {
        root.get("minecraft:geometry")?.takeIf { it.isJsonArray && it.asJsonArray.size() > 0 }?.let { return it.asJsonArray[0].asJsonObject }
        val legacy = root.entrySet().firstOrNull { it.key.startsWith("geometry.") }?.value
        if (legacy != null && legacy.isJsonObject) return legacy.asJsonObject
        if (root.has("bones")) return root
        error("Unrecognized geometry format")
    }

    private fun bone(obj: JsonObject): PropBone = PropBone(
        name = obj.optionalString("name"),
        parent = obj.optionalString("parent"),
        pivot = obj.optionalArray("pivot").toVec3(),
        rotation = obj.optionalArray("rotation").toVec3(),
        cubes = obj.getAsJsonArray("cubes")?.map { cube(it.asJsonObject) }.orEmpty(),
    )

    private fun cube(obj: JsonObject): PropCube = PropCube(
        origin = obj.optionalArray("origin").toVec3(),
        size = obj.optionalArray("size").toVec3(Vector3f(1f, 1f, 1f)),
        inflate = obj.optionalFloat("inflate"),
        pivot = if (obj.has("pivot")) obj.getAsJsonArray("pivot").toVec3() else null,
        rotation = obj.optionalArray("rotation").toVec3(),
        north = north(obj.get("uv")),
    )

    private fun north(uv: JsonElement?): PropFace? {
        val face = uv?.takeIf { it.isJsonObject }?.asJsonObject?.get("north")?.takeIf { it.isJsonObject } ?: return null
        return PropFace(face.optionalArray("uv").toVec2(), face.optionalArray("uv_size").toVec2())
    }
}
