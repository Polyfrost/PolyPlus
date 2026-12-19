package org.polyfrost.polyplus.client.lobby

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.Identifier
import org.joml.Matrix4f
import org.joml.Vector3f
import org.polyfrost.plusrenderer.CosmeticAsset
import org.polyfrost.plusrenderer.Renderer
import org.polyfrost.polyplus.client.pets.PetRenderHook
import org.polyfrost.polyplus.client.render.Pose
import org.polyfrost.polyplus.client.render.PoseStack
import org.polyfrost.polyplus.client.render.VertexConsumer
import org.polyfrost.polyplus.client.utils.CosmeticClock
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

//? if >= 1.21.10 {
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.network.chat.Component
import org.polyfrost.polyplus.client.cosmetics.render.PooledGeometry
//?} elif > 1.8.9 {
/*import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.texture.OverlayTexture
*///?} else {
/*import net.minecraft.client.render.platform.GLX
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.client.render.platform.Lighting
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
*///?}

internal class PropLabel(val text: String, val color: Int) {
    val topLeft = Vector3d()
    val topRight = Vector3d()
    val bottomLeft = Vector3d()

    class Vector3d {
        var x = 0.0
        var y = 0.0
        var z = 0.0

        fun set(x: Double, y: Double, z: Double) {
            this.x = x
            this.y = y
            this.z = z
        }
    }
}

internal class PropScene(asset: CosmeticAsset, variableNames: List<String>, private val frames: Int) : AutoCloseable {
    private val renderer = Renderer()
    private val hostIds: IntArray
    private val sections = IntArray(Renderer.SECTION_INTS)
    private val rootAt: Int
    private val variablesAt: Int
    private val detailAt: Int
    private val stride: Int
    private val runsAt: Int
    private val outStride: Int
    private val positions: FloatArray
    private val normals: FloatArray
    private val uvs: FloatArray
    private val glow: ByteArray
    private val bones: IntArray
    private val runs: IntArray
    private var wearers = LongArray(INITIAL_ROWS)
    private var input: FloatArray
    private var out: FloatArray
    private var rows = 0
    private var clock = 0.0
    private var failed = false

    init {
        try {
            renderer.setRig(Renderer.RIG_ACTOR)
            renderer.loadAsset(SLOT, asset)
            renderer.play(SLOT, CosmeticClock.seconds())
            hostIds = IntArray(variableNames.size) { renderer.hostVariableId(variableNames[it]) }
            sections[Renderer.SECTION_ROOT] = 1
            sections[Renderer.SECTION_VARIABLES] = (hostIds.maxOrNull() ?: -1) + 1
            val layout = IntArray(Renderer.INPUT_LAYOUT_INTS)
            Renderer.inputLayout(sections, layout)
            rootAt = layout[Renderer.INPUT_ROOT_AT]
            variablesAt = layout[Renderer.INPUT_VARIABLES_AT]
            detailAt = layout[Renderer.INPUT_DETAIL_AT]
            stride = layout[Renderer.INPUT_STRIDE]
            renderer.buildSkin()
            positions = renderer.skinPositions()
            normals = renderer.skinNormals()
            uvs = renderer.skinUvs()
            glow = renderer.skinGlow()
            bones = renderer.skinBones()
            runs = renderer.skinRuns()
            val output = IntArray(Renderer.LAYOUT_INTS)
            renderer.outputLayout(sections, output)
            runsAt = output[Renderer.LAYOUT_RUNS_AT]
            outStride = output[Renderer.LAYOUT_STRIDE]
            input = FloatArray(stride * INITIAL_ROWS)
            out = FloatArray(outStride * INITIAL_ROWS)
        } catch (ex: RuntimeException) {
            renderer.close()
            throw ex
        } finally {
            asset.close()
        }
    }

    fun begin() {
        rows = 0
    }

    fun add(prop: LobbyProp, dx: Float, dy: Float, dz: Float): Int {
        if (failed) return -1
        ensure(rows + 1)
        val base = rows * stride
        input.fill(0f, base, base + stride)
        input[base + detailAt] = Renderer.DETAIL_FULL.toFloat()
        root(input, base + rootAt, dx, dy, dz, Math.toRadians(prop.yaw.toDouble()).toFloat(), prop.scale / PIXELS)
        for (i in hostIds.indices) input[base + variablesAt + hostIds[i]] = prop.variables[i]
        wearers[rows] = prop.wearer
        return rows++
    }

    fun compute(now: Double) {
        if (failed || rows == 0) return
        try {
            renderer.frameWearersShaped(now, wearers, rows, sections, input, Renderer.CORE_SPACE, out)
            clock = now
        } catch (ex: RuntimeException) {
            failed = true
            LOBBY_LOGGER.error("Stopped drawing a lobby prop after plusrenderer failed to pose it", ex)
        }
    }

    fun emit(row: Int, tints: IntArray, pose: Pose, buffer: VertexConsumer, light: Int, overlay: Int) {
        if (failed || row !in 0 until rows) return
        val at = row * outStride
        val vScale = 1f / frames
        val strip = if (frames > 1) (floor(clock / STRIP_FRAME_SECONDS).toLong() % frames).toFloat() / frames else 0f
        var current = -1
        var color = WHITE
        for (run in 0 until runs.size / 4) {
            val vOffset = out[at + runsAt + run] * vScale + strip
            val start = runs[run * 4 + 1] * 4
            val end = start + runs[run * 4 + 2] * 4
            for (i in start until end) {
                if (bones[i] != current) {
                    current = bones[i]
                    val b = at + current * 12
                    BONE.set(
                        out[b], out[b + 4], out[b + 8], 0f,
                        out[b + 1], out[b + 5], out[b + 9], 0f,
                        out[b + 2], out[b + 6], out[b + 10], 0f,
                        out[b + 3], out[b + 7], out[b + 11], 1f,
                    )
                    MATRIX.set(pose.pose()).mul(BONE)
                    color = tints.getOrElse(current) { 0 }.takeIf { it != 0 } ?: WHITE
                }
                MATRIX.transformPosition(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2], POSITION)
                BONE.transformDirection(normals[i * 3], normals[i * 3 + 1], normals[i * 3 + 2], DIRECTION)
                val length = DIRECTION.length()
                val inverse = if (length > 0f) 1f / length else 0f
                pose.transformNormal(DIRECTION.x * inverse, DIRECTION.y * inverse, DIRECTION.z * inverse, NORMAL)
                buffer.addVertex(
                    POSITION.x, POSITION.y, POSITION.z, color,
                    uvs[i * 2], uvs[i * 2 + 1] * vScale + vOffset,
                    overlay, emissive(light, glow[i].toInt()), NORMAL.x, NORMAL.y, NORMAL.z,
                )
            }
        }
    }

    fun forget(wearer: Long) {
        try {
            renderer.forgetWearer(wearer)
        } catch (closed: IllegalStateException) {
            LOBBY_LOGGER.debug("Skipped forgetting a lobby prop of a freed scene", closed)
        }
    }

    override fun close() {
        renderer.close()
    }

    private fun ensure(needed: Int) {
        if (wearers.size >= needed) return
        val capacity = max(needed, wearers.size * 2)
        wearers = wearers.copyOf(capacity)
        input = input.copyOf(capacity * stride)
        out = out.copyOf(capacity * outStride)
    }

    private fun emissive(base: Int, level: Int): Int {
        if (level == 0) return base
        val block = maxOf((base shr 4) and 0xF, level)
        val sky = maxOf((base shr 20) and 0xF, level)
        return (block shl 4) or (sky shl 20)
    }

    private companion object {
        const val SLOT = 0
        const val INITIAL_ROWS = 4
        const val PIXELS = 16f
        const val WHITE = -1
        const val STRIP_FRAME_SECONDS = 0.1
        val MATRIX = Matrix4f()
        val BONE = Matrix4f()
        val POSITION = Vector3f()
        val DIRECTION = Vector3f()
        val NORMAL = Vector3f()

        fun root(out: FloatArray, at: Int, dx: Float, dy: Float, dz: Float, yaw: Float, k: Float) {
            val c = cos(yaw)
            val s = sin(yaw)
            out[at] = c * k
            out[at + 1] = 0f
            out[at + 2] = -s * k
            out[at + 3] = dx
            out[at + 4] = 0f
            out[at + 5] = k
            out[at + 6] = 0f
            out[at + 7] = dy
            out[at + 8] = s * k
            out[at + 9] = 0f
            out[at + 10] = c * k
            out[at + 11] = dz
        }
    }
}

internal class PropModel private constructor(
    geometry: PropGeometry,
    private val lengths: Map<String, Double>,
    private val states: List<String>,
    variableNames: List<String>,
    val scenes: List<PropScene>,
) : AutoCloseable {
    private val names = geometry.order.withIndex().associate { (index, name) -> name to index }
    private val variableIndex = variableNames.withIndex().associate { (index, name) -> name to index }

    val boneCount: Int = geometry.order.size

    val variableCount: Int = variableNames.size

    fun state(name: String): Int = max(0, states.indexOf(name))

    fun variable(name: String): Int = variableIndex[name] ?: -1

    fun bone(name: String): Int = names[name] ?: -1

    fun ticks(state: String, fallback: Int): Int {
        val seconds = lengths[state] ?: return fallback
        val ticks = ceil(seconds * TICKS_PER_SECOND).toInt()
        return if (ticks > 0) ticks else fallback
    }

    override fun close() {
        scenes.forEach(PropScene::close)
    }

    companion object {
        private const val TICKS_PER_SECOND = 20.0
        private const val HOLD = "hold_on_last_frame"
        private const val IDLE = "idle"
        private val CAPABILITIES = arrayOf("controllers", "pets")

        fun load(
            geometryJson: String,
            animationJson: String?,
            png: ByteArray,
            kind: String,
            states: List<String>,
            extraBones: JsonObject? = null,
            variables: List<String> = emptyList(),
        ): PropModel {
            val geometry = PropGeometryParser.parse(JsonParser.parseString(geometryJson).asJsonObject)
            val clips = animationJson?.let { JsonParser.parseString(it).asJsonObject.getAsJsonObject("animations") } ?: JsonObject()
            val idle = clips.getAsJsonObject("animation.$kind.${states.first()}")
            val lengths = HashMap<String, Double>()
            val frames = GiftShapes.frames(int(png, 16), int(png, 20), geometry.textureWidth, geometry.textureHeight)
            val pet = JsonObject().apply { addProperty("archetype", "flying") }.toString().toByteArray()
            val scenes = ArrayList<PropScene>()
            try {
                for (state in states) {
                    val clip = (clips.getAsJsonObject("animation.$kind.$state") ?: idle)?.deepCopy() ?: JsonObject().apply { addProperty("loop", true) }
                    lengths[state] = clip.get("animation_length")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble ?: 0.0
                    val loop = clip.get("loop")
                    if (loop == null || (loop.isJsonPrimitive && loop.asJsonPrimitive.isBoolean && !loop.asBoolean)) clip.addProperty("loop", HOLD)
                    if (extraBones != null) {
                        if (!(lengths.getValue(state) > 0.0)) clip.addProperty("animation_length", 1)
                        val bones = clip.getAsJsonObject("bones") ?: JsonObject().also { clip.add("bones", it) }
                        for ((bone, channels) in extraBones.entrySet()) bones.add(bone, channels)
                    }
                    val animations = JsonObject().apply {
                        addProperty("format_version", "1.8.0")
                        add("animations", JsonObject().apply { add("animation.$kind.$IDLE", clip) })
                    }
                    val bytes = zip(
                        "pet.json" to pet,
                        "prop.geo.json" to geometryJson.toByteArray(),
                        "prop.animation.json" to animations.toString().toByteArray(),
                        "prop.png" to png,
                    )
                    val crc = CRC32().apply { update(bytes) }
                    val asset = CosmeticAsset.parse(bytes, CosmeticAsset.MODE_CLIENT, crc.value, CAPABILITIES)
                    if (!asset.loaded()) {
                        val issues = asset.issuesJson()
                        asset.close()
                        error("plusrenderer could not load the $state clip of the $kind prop: $issues")
                    }
                    scenes += PropScene(asset, variables, frames)
                }
            } catch (ex: RuntimeException) {
                scenes.forEach(PropScene::close)
                throw ex
            }
            return PropModel(geometry, lengths, states, variables, scenes)
        }

        private fun zip(vararg files: Pair<String, ByteArray>): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                for ((name, data) in files) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(data)
                    zip.closeEntry()
                }
            }
            return out.toByteArray()
        }

        private fun int(bytes: ByteArray, at: Int): Int {
            if (bytes.size < at + 4) return 0
            return ((bytes[at].toInt() and 0xFF) shl 24) or ((bytes[at + 1].toInt() and 0xFF) shl 16) or ((bytes[at + 2].toInt() and 0xFF) shl 8) or (bytes[at + 3].toInt() and 0xFF)
        }
    }
}

internal class LobbyProp(
    val model: PropModel,
    val level: ClientLevel,
    val texture: Identifier,
    val x: Double,
    val y: Double,
    val z: Double,
    val yaw: Float,
    val scale: Float,
) {
    internal var wearer = Renderer.actorWearer(LobbyProps.serial(), 0)
        private set
    internal var state = 0
        private set
    internal val variables = FloatArray(model.variableCount)
    internal val tints = IntArray(model.boneCount)
    val labels = ArrayList<PropLabel>()
    var removed = false
        internal set

    val scene: PropScene get() = model.scenes[state]

    fun play(name: String) {
        val next = model.state(name)
        if (next == state) return
        scene.forget(wearer)
        state = next
        wearer = Renderer.actorWearer(LobbyProps.serial(), 0)
    }

    fun set(variable: Int, value: Float) {
        if (variable in variables.indices) variables[variable] = value
    }

    fun tint(bone: Int, color: Int) {
        if (bone in tints.indices) tints[bone] = color
    }
}

internal object LobbyProps {
    private const val FULL_BRIGHT = 0xF000F0
    private const val GLYPH = 7f
    private const val FILL = 0.78f
    private const val LIGHT_LIFT = 0.25

    private val props = ArrayList<LobbyProp>()
    private val scenes = LinkedHashSet<PropScene>()
    private val drawn = ArrayList<Drawn>()
    private val texts = ArrayList<Text>()
    private var serials = 1L

    private class Drawn(val prop: LobbyProp, val scene: PropScene, val row: Int, val light: Int)

    private class Text(val text: String, val color: Int, val matrix: Matrix4f)

    internal fun serial(): Long = serials++

    fun spawn(model: PropModel, level: ClientLevel, texture: Identifier, x: Double, y: Double, z: Double, yaw: Float, scale: Float = 1f): LobbyProp =
        LobbyProp(model, level, texture, x, y, z, yaw, scale).also(props::add)

    fun remove(prop: LobbyProp) {
        if (prop.removed) return
        prop.removed = true
        props.remove(prop)
        prop.scene.forget(prop.wearer)
    }

    private fun prepare(level: ClientLevel, cameraX: Double, cameraY: Double, cameraZ: Double) {
        drawn.clear()
        texts.clear()
        if (props.isEmpty()) return
        scenes.clear()
        for (prop in props) if (prop.level === level) scenes += prop.scene
        for (scene in scenes) scene.begin()
        for (prop in props) {
            if (prop.level !== level || LobbyScene.unrevealed(floor(prop.x).toInt(), floor(prop.z).toInt())) continue
            val scene = prop.scene
            val row = scene.add(prop, (prop.x - cameraX).toFloat(), (prop.y - cameraY).toFloat(), (prop.z - cameraZ).toFloat())
            if (row < 0) continue
            drawn += Drawn(prop, scene, row, PetRenderHook.light(level, prop.x, prop.y + LIGHT_LIFT, prop.z))
            for (label in prop.labels) text(label, cameraX, cameraY, cameraZ)?.let(texts::add)
        }
        val now = CosmeticClock.seconds()
        for (scene in scenes) scene.compute(now)
    }

    private fun text(label: PropLabel, cameraX: Double, cameraY: Double, cameraZ: Double): Text? {
        val width = textWidth(label.text)
        if (width <= 0) return null
        val origin = label.topLeft
        val rx = label.topRight.x - origin.x
        val ry = label.topRight.y - origin.y
        val rz = label.topRight.z - origin.z
        val dx = label.bottomLeft.x - origin.x
        val dy = label.bottomLeft.y - origin.y
        val dz = label.bottomLeft.z - origin.z
        val across = sqrt(rx * rx + ry * ry + rz * rz)
        val down = sqrt(dx * dx + dy * dy + dz * dz)
        if (!(across > 0.0) || !(down > 0.0)) return null
        val right = Vector3f((rx / across).toFloat(), (ry / across).toFloat(), (rz / across).toFloat())
        val below = Vector3f((dx / down).toFloat(), (dy / down).toFloat(), (dz / down).toFloat())
        val toward = Vector3f(right).cross(below).negate()
        val scale = min(across.toFloat() / width, down.toFloat() / GLYPH) * FILL
        val inset = (across.toFloat() - width * scale) / 2f
        val drop = (down.toFloat() - GLYPH * scale) / 2f
        val x = (origin.x - cameraX).toFloat() + right.x * inset + below.x * drop
        val y = (origin.y - cameraY).toFloat() + right.y * inset + below.y * drop
        val z = (origin.z - cameraZ).toFloat() + right.z * inset + below.z * drop
        val matrix = Matrix4f(
            right.x * scale, right.y * scale, right.z * scale, 0f,
            below.x * scale, below.y * scale, below.z * scale, 0f,
            toward.x * scale, toward.y * scale, toward.z * scale, 0f,
            x, y, z, 1f,
        )
        return Text(label.text, label.color, matrix)
    }

    //? if >= 1.21.10 {
    private val draws = ArrayList<PropDraw>()

    private class PropDraw : PooledGeometry {
        var prop: LobbyProp? = null
        var scene: PropScene? = null
        var row = -1
        var light = 0

        override fun render(pose: Pose, buffer: VertexConsumer) {
            val prop = prop ?: return
            scene?.emit(row, prop.tints, pose, buffer, light, OverlayTexture.NO_OVERLAY)
        }
    }

    private fun textWidth(text: String): Int = Minecraft.getInstance().font.width(text)

    @JvmStatic
    fun extract(level: ClientLevel?, cameraX: Double, cameraY: Double, cameraZ: Double) {
        if (level == null) {
            drawn.clear()
            texts.clear()
            return
        }
        prepare(level, cameraX, cameraY, cameraZ)
    }

    @JvmStatic
    fun submit(poseStack: PoseStack, collector: SubmitNodeCollector) {
        for (draw in draws) {
            draw.prop = null
            draw.scene = null
        }
        for (i in drawn.indices) {
            if (i == draws.size) draws += PropDraw()
            val draw = draws[i]
            val entry = drawn[i]
            draw.prop = entry.prop
            draw.scene = entry.scene
            draw.row = entry.row
            draw.light = entry.light
            collector.submitCustomGeometry(poseStack, PetRenderHook.renderType(entry.prop.texture), draw)
        }
        for (text in texts) {
            poseStack.pushPose()
            poseStack.last().pose().mul(text.matrix)
            collector.submitText(poseStack, 0f, 0f, Component.literal(text.text).visualOrderText, false, Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, text.color, 0, 0)
            poseStack.popPose()
        }
    }
    //?} elif > 1.8.9 {
    /*private fun textWidth(text: String): Int = Minecraft.getInstance().font.width(text)

    @JvmStatic
    fun render(level: ClientLevel?, cameraX: Double, cameraY: Double, cameraZ: Double, poseStack: PoseStack, buffers: MultiBufferSource) {
        if (level == null) return
        prepare(level, cameraX, cameraY, cameraZ)
        val pose = poseStack.last()
        for (entry in drawn) {
            entry.scene.emit(entry.row, entry.prop.tints, pose, buffers.getBuffer(PetRenderHook.renderType(entry.prop.texture)), entry.light, OverlayTexture.NO_OVERLAY)
        }
        val font = Minecraft.getInstance().font
        for (text in texts) {
            val matrix = Matrix4f(pose.pose()).mul(text.matrix)
            font.drawInBatch(text.text, 0f, 0f, text.color, false, matrix, buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT)
        }
    }
    *///?} else {
    /*private val identity = PoseStack()
    private val buffer = BufferUtils.createFloatBuffer(16)

    private fun textWidth(text: String): Int = Minecraft.getInstance().textRenderer.getWidth(text)

    @JvmStatic
    fun render(level: ClientLevel?, cameraX: Double, cameraY: Double, cameraZ: Double) {
        if (level == null) return
        prepare(level, cameraX, cameraY, cameraZ)
        if (drawn.isEmpty() && texts.isEmpty()) return
        val mc = Minecraft.getInstance()
        mc.gameRenderer.enableLightMap()
        Lighting.turnOn()
        GlStateManager.enableRescaleNormal()
        GlStateManager.disableCull()
        GlStateManager.enableAlphaTest()
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        val blend = GL11.glIsEnabled(GL11.GL_BLEND)
        GlStateManager.disableBlend()
        val pose = identity.last()
        for (entry in drawn) {
            VertexConsumer.draw(entry.prop.texture, false) { consumer -> entry.scene.emit(entry.row, entry.prop.tints, pose, consumer, entry.light, 0) }
        }
        GlStateManager.disableRescaleNormal()
        Lighting.turnOff()
        if (texts.isNotEmpty()) {
            val font = mc.textRenderer
            GlStateManager.enableBlend()
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GlStateManager.disableLighting()
            GLX.multiTexCoord2f(GLX.GL_TEXTURE1, 240f, 240f)
            GlStateManager.enablePolygonOffset()
            GlStateManager.polygonOffset(-1f, -10f)
            GlStateManager.depthMask(false)
            for (text in texts) {
                buffer.clear()
                text.matrix.get(buffer)
                GlStateManager.pushMatrix()
                GlStateManager.multMatrix(buffer)
                font.draw(text.text, 0f, 0f, text.color, false)
                GlStateManager.popMatrix()
            }
            GlStateManager.depthMask(true)
            GlStateManager.polygonOffset(0f, 0f)
            GlStateManager.disablePolygonOffset()
            GlStateManager.color4f(1f, 1f, 1f, 1f)
            GlStateManager.enableLighting()
        }
        if (blend) GlStateManager.enableBlend() else GlStateManager.disableBlend()
        GlStateManager.enableCull()
        mc.gameRenderer.disableLightMap()
    }
    *///?}
}
