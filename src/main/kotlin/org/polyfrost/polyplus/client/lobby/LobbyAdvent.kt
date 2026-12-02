@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.lobby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.Vec3
//? if > 1.8.9
import net.minecraft.core.particles.ParticleTypes
import org.joml.Vector3f
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.events.SlotKey
import org.polyfrost.polyplus.client.utils.PlusRendererNatives
import java.io.InputStream
import java.io.InputStreamReader
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal enum class DoorLook { CLOSED, READY, TASKS, NOTE, OPEN, MISSED }

internal data class BoardDoor(val key: SlotKey, val day: Int, val look: DoorLook, val tasks: Int = 0)

internal class AdventFootprint(val half: Double, val depth: Double, val height: Double)

object LobbyAdvent {
    private const val ROOT = "/assets/polyplus/lobby/advent/board/"
    private const val TEXTURE = "lobby/advent/board/board.png"
    private const val PIXELS = 16.0
    private const val MISSED_TINT = 0xFF6A6A6A.toInt()
    private const val SPARK_DRIFT = 0.006
    private const val SPARK_LIFT_MIN = 0.012
    private const val SPARK_LIFT_MAX = 0.03
    private const val RING_SHARE = 4
    private val STATES = listOf("idle")

    private class Model(val prop: PropModel, val texture: Identifier, val shape: AdventBoardShape)

    private class DoorTarget(key: SlotKey, val door: AdventDoorShape) : GiftTarget(key, true)

    private class Placed(val level: ClientLevel, val entity: LobbyProp, val x: Double, val y: Double, val z: Double, val yaw: Float, val scale: Double) {
        val doorTargets = HashMap<String, DoorTarget>()
        val corners = List(AdventBoardShape.CORNERS) { Vector3f() }
        val mid = Vector3f()
        val motions = HashMap<String, AdventMotion>()
        val swings = HashMap<String, Double>()
        val targets = ArrayList<DoorTarget>()
        val opened = HashSet<String>()
        val days = HashMap<String, PropLabel>()
        val notes = HashMap<String, PropLabel>()
        val labelCorners = List(AdventBoardShape.CORNERS) { Vector3f() }
        var event: Int? = null
        var visible = false
        var clear = false
        var turn = 0
    }

    @Volatile
    internal var doors: List<BoardDoor> = emptyList()

    @Volatile
    var focused = false

    @Volatile
    internal var selected: SlotKey? = null

    var framed by mutableStateOf(false)
        internal set

    internal var tags by mutableStateOf<Map<SlotKey, GiftAnchor>>(emptyMap())

    internal var hovered by mutableStateOf<SlotKey?>(null)

    var isOpen by mutableStateOf(false)
        internal set

    private val model: Model? by lazy(::load)
    private var placed: Placed? = null
    private var charging: SlotKey? = null
    private val sparkle = GiftSparkle()
    private val ring = GiftSparkle()

    internal fun hit(x: Double, y: Double): SlotKey? = target(x, y)?.key

    internal fun hover(x: Double, y: Double): SlotKey? {
        val key = target(x, y)?.key
        if (key != hovered) hovered = key
        return key
    }

    fun leave() {
        if (hovered != null) hovered = null
    }

    internal fun charge(key: SlotKey) {
        val spot = placed ?: return
        val door = door(key) ?: return
        charging = key
        LobbyCelebration.anticipate(world(spot, model?.shape?.cubby(door) ?: return))
    }

    fun release() {
        if (charging == null) return
        charging = null
        LobbyCelebration.calm()
    }

    internal fun open(key: SlotKey): Boolean {
        val spot = placed ?: return false
        val shape = model?.shape ?: return false
        val door = door(key) ?: return false
        charging = null
        spot.opened += door.bone
        spot.motions.getOrPut(door.bone, ::AdventMotion).aim(AdventSwing.OPEN, System.nanoTime(), AdventSwing.OPEN_SECONDS, overshoot = !Motion.reduced)
        isOpen = true
        LobbyGift.sound(true)
        LobbyGift.cheer()
        LobbyCelebration.celebrate(world(spot, shape.cubby(door)), LobbyGift.crown())
        return true
    }

    fun close() {
        if (isOpen) isOpen = false
    }

    internal fun footprint(): AdventFootprint? = model?.shape?.shape?.let { AdventFootprint(it.halfX, it.halfZ, it.height) }

    internal fun place(level: ClientLevel, x: Double, y: Double, z: Double, yaw: Float, scale: Double = 1.0) {
        val loaded = model ?: return
        forget()
        val entity = LobbyProps.spawn(loaded.prop, level, loaded.texture, x, y, z, yaw, scale.toFloat())
        placed = Placed(level, entity, x, y, z, yaw, scale)
        present = true
        LOBBY_LOGGER.info("Advent board placed at {}, {}, {} facing {} at scale {}", x, y, z, yaw, scale)
    }

    internal fun shown(): Boolean = placed != null

    var present by mutableStateOf(false)
        private set

    internal fun lost(): Boolean = placed?.entity?.removed == true

    internal fun forget() {
        placed?.let { LobbyProps.remove(it.entity) }
        placed = null
        present = false
        charging = null
        sparkle.reset()
        ring.reset()
        if (framed) framed = false
        if (hovered != null) hovered = null
        if (isOpen) isOpen = false
    }

    internal fun tick(level: ClientLevel, eye: Vec3?) {
        val spot = placed ?: return
        if (spot.level !== level) {
            forget()
            return
        }
        val event = doors.firstOrNull()?.key?.eventId
        if (event != spot.event) {
            spot.event = event
            spot.opened.clear()
            spot.motions.clear()
        }
        val shape = model?.shape ?: return
        spot.clear = eye != null && LobbyStage.reach(level, eye, centre(spot, shape)) >= eye.distanceTo(centre(spot, shape)) - SIGHT_SLACK
        val looks = byDay()
        val prop = spot.entity.model
        for (door in shape.doors) {
            val state = looks[door.day]
            spot.entity.tint(prop.bone(door.bone), if (state?.look == DoorLook.MISSED && door.bone !in spot.opened) MISSED_TINT else 0)
            hide(spot, door, state)
        }
        twinkle(spot, shape, looks)
    }

    internal fun sight(projector: LobbyScene.Projector, eye: Vec3, look: Vec3) {
        val spot = placed
        val shape = model?.shape
        if (spot == null || shape == null) {
            if (framed) framed = false
            return
        }
        val now = System.nanoTime()
        val looks = byDay()
        val prop = spot.entity.model
        for (door in shape.doors) {
            val state = looks[door.day]
            val motion = spot.motions.getOrPut(door.bone) {
                AdventMotion().also { if (state?.look == DoorLook.OPEN) spot.opened += door.bone }
            }
            val open = door.bone in spot.opened || state?.look == DoorLook.OPEN
            if (open && door.bone !in spot.opened) {
                spot.opened += door.bone
                motion.aim(AdventSwing.OPEN, now, AdventSwing.OPEN_SECONDS, overshoot = !Motion.reduced)
            }
            when {
                open -> if (motion.target != AdventSwing.OPEN) motion.snap(AdventSwing.OPEN)
                state != null && state.key == hovered && !Motion.reduced -> motion.aim(AdventSwing.TEASE, now, AdventSwing.TEASE_SECONDS, overshoot = false)
                else -> motion.aim(0.0, now, AdventSwing.TEASE_SECONDS, overshoot = false)
            }
            var swing = motion.angle(now)
            if (state != null && state.key == charging && !open && !Motion.reduced) swing += AdventSwing.RATTLE * sin(now / 1_000_000_000.0 * AdventSwing.RATTLE_RATE)
            spot.swings[door.bone] = swing
            spot.entity.set(prop.variable(door.bone), door.hinge.degrees(swing))
            spot.days[door.bone]?.let { label(spot, shape, door, door.label, swing, it) }
            val note = door.note
            if (note != null) spot.notes[door.bone]?.let { label(spot, shape, door, note, swing, it) }
        }
        val ahead = (spot.x - eye.x) * look.x + (spot.y + 1.0 - eye.y) * look.y + (spot.z - eye.z) * look.z > 0.0
        spot.visible = ahead && spot.clear && LobbyGift.ready() && !LobbyScene.unrevealed(Math.floor(spot.x).toInt(), Math.floor(spot.z).toInt())
        spot.targets.clear()
        if (!spot.visible) {
            if (framed) framed = false
            return
        }
        var inside = true
        for (door in shape.doors) {
            val state = looks[door.day] ?: continue
            val swing = spot.swings[door.bone] ?: 0.0
            val target = spot.doorTargets[door.bone]?.takeIf { it.key == state.key } ?: DoorTarget(state.key, door).also { spot.doorTargets[door.bone] = it }
            target.box.clear()
            shape.face(door, swing, spot.corners)
            for (corner in spot.corners) {
                project(projector, spot, corner)
                target.box.include(projector.x, projector.y)
            }
            val mid = shape.cubby(door, spot.mid)
            target.depth = depth(spot, mid, eye, look)
            spot.targets += target
            project(projector, spot, mid)
            val x = projector.x
            val y = projector.y
            if (!x.isFinite() || !y.isFinite() || abs(x) > 1.0 || abs(y) > 1.0) inside = false
        }
        val next = inside && spot.targets.isNotEmpty()
        if (framed != next) framed = next
    }

    internal fun shot(view: LobbyEntrance.View): LobbyFraming.Shot? {
        if (!focused) return null
        val spot = placed ?: return null
        val shape = model?.shape ?: return null
        val board = shape.shape
        val reach = AdventFocus.reach(board.halfX * 2.0 * spot.scale, board.height * FOCUS_HEIGHT_SHARE * spot.scale, view.tanHalf, view.aspect, LobbyFraming.panelInset.toDouble())
        if (!reach.isFinite()) return null
        val centre = Vec3(spot.x, spot.y + board.height * FOCUS_CENTRE * spot.scale, spot.z)
        return LobbyFraming.Shot(centre, reach, centre)
    }

    private fun target(x: Double, y: Double): GiftTarget? {
        val spot = placed ?: return null
        if (!spot.visible || !LobbyGift.ready()) return null
        return GiftTargets.pick(spot.targets, x, y)
    }

    private fun door(key: SlotKey): AdventDoorShape? {
        val day = doors.firstOrNull { it.key == key }?.day ?: return null
        return model?.shape?.door(day)
    }

    private var dayCache: List<BoardDoor>? = null
    private var dayLookup: Map<Int, BoardDoor> = emptyMap()

    private fun byDay(): Map<Int, BoardDoor> {
        val current = doors
        if (current !== dayCache) {
            dayCache = current
            dayLookup = current.associateBy { it.day }
        }
        return dayLookup
    }

    private fun hide(spot: Placed, door: AdventDoorShape, state: BoardDoor?) {
        val prop = spot.entity
        val open = door.bone in spot.opened || state?.look == DoorLook.OPEN
        val shown = AdventMarkers.shown(door.bone, state?.look, open)
        val mark = AdventMarkers.all(door.bone).indexOfFirst { it in shown } + 1
        prop.set(prop.model.variable(AdventMarkers.mark(door.bone)), mark.toFloat())
        val missed = state?.look == DoorLook.MISSED && door.bone !in spot.opened
        swap(spot, spot.days, door.bone, door.day.toString(), if (missed) AdventInk.MISSED else door.ink)
        val count = AdventMarkers.count(state?.look, state?.tasks ?: 0, open)
        if (door.note != null && count != null) swap(spot, spot.notes, door.bone, count, AdventInk.NOTE) else spot.notes.remove(door.bone)?.let(prop.labels::remove)
    }

    private fun swap(spot: Placed, labels: HashMap<String, PropLabel>, bone: String, text: String, color: Int) {
        val current = labels[bone]
        if (current != null && current.text == text && current.color == color) return
        val next = PropLabel(text, color)
        if (current != null) {
            next.topLeft.set(current.topLeft.x, current.topLeft.y, current.topLeft.z)
            next.topRight.set(current.topRight.x, current.topRight.y, current.topRight.z)
            next.bottomLeft.set(current.bottomLeft.x, current.bottomLeft.y, current.bottomLeft.z)
            spot.entity.labels.remove(current)
        }
        labels[bone] = next
        spot.entity.labels += next
    }

    private fun label(spot: Placed, shape: AdventBoardShape, door: AdventDoorShape, rect: AdventRect, swing: Double, label: PropLabel) {
        val corners = spot.labelCorners
        shape.label(door, rect, swing, corners)
        world(spot, corners[0]).let { label.topLeft.set(it.x, it.y, it.z) }
        world(spot, corners[1]).let { label.topRight.set(it.x, it.y, it.z) }
        world(spot, corners[2]).let { label.bottomLeft.set(it.x, it.y, it.z) }
    }

    private fun centre(spot: Placed, shape: AdventBoardShape): Vec3 = Vec3(spot.x, spot.y + shape.shape.height * FOCUS_CENTRE * spot.scale, spot.z)

    private fun project(projector: LobbyScene.Projector, spot: Placed, at: Vector3f) {
        val radians = Math.toRadians(spot.yaw.toDouble())
        val c = cos(radians)
        val s = sin(radians)
        val x = at.x * spot.scale / PIXELS
        val z = at.z * spot.scale / PIXELS
        projector.project(spot.x + x * c + z * s, spot.y + at.y * spot.scale / PIXELS, spot.z + x * s - z * c)
    }

    private fun depth(spot: Placed, at: Vector3f, eye: Vec3, look: Vec3): Double {
        val radians = Math.toRadians(spot.yaw.toDouble())
        val c = cos(radians)
        val s = sin(radians)
        val x = at.x * spot.scale / PIXELS
        val z = at.z * spot.scale / PIXELS
        val y = at.y * spot.scale / PIXELS
        return (spot.x + x * c + z * s - eye.x) * look.x + (spot.y + y - eye.y) * look.y + (spot.z + x * s - z * c - eye.z) * look.z
    }

    private fun world(spot: Placed, at: Vector3f): Vec3 {
        val radians = Math.toRadians(spot.yaw.toDouble())
        val c = cos(radians)
        val s = sin(radians)
        val x = at.x * spot.scale / PIXELS
        val y = at.y * spot.scale / PIXELS
        val z = at.z * spot.scale / PIXELS
        return Vec3(spot.x + x * c + z * s, spot.y + y, spot.z + x * s - z * c)
    }

    private fun twinkle(spot: Placed, shape: AdventBoardShape, looks: Map<Int, BoardDoor>) {
        if (!LobbyScene.particlesAllowed() || !spot.visible) {
            sparkle.reset()
            ring.reset()
            return
        }
        val ready = shape.doors.filter { looks[it.day]?.look == DoorLook.READY && it.bone !in spot.opened }
        if (ready.isNotEmpty() && sparkle.due(Motion.reduced)) edge(spot, shape, ready[spot.turn++ % ready.size], true)
        val chosen = selected?.let(::door)
        if (chosen != null && chosen.bone !in spot.opened && ring.due(true) && Random.nextInt(RING_SHARE) != 0) edge(spot, shape, chosen, false)
    }

    private fun edge(spot: Placed, shape: AdventBoardShape, door: AdventDoorShape, gold: Boolean) {
        val corners = shape.face(door, spot.swings[door.bone] ?: 0.0)
        val side = Random.nextInt(4)
        val from = corners[side]
        val to = corners[(side + 1) % 4]
        val t = Random.nextFloat()
        val at = world(spot, Vector3f(from).lerp(to, t))
        spark(
            spot.level,
            at.x,
            at.y,
            at.z,
            Random.nextDouble(-SPARK_DRIFT, SPARK_DRIFT),
            Random.nextDouble(SPARK_LIFT_MIN, SPARK_LIFT_MAX),
            Random.nextDouble(-SPARK_DRIFT, SPARK_DRIFT),
            gold,
        )
    }

    private fun load(): Model? = if (!PlusRendererNatives.available) null else runCatching {
        val geometryJson = checkNotNull(text("board.geo.json")) { "board.geo.json is missing" }
        val geometry = PropGeometryParser.parse(JsonParser.parseString(geometryJson).asJsonObject)
        val png = checkNotNull(stream("board.png")) { "board.png is missing" }.use { it.readBytes() }
        val layout = checkNotNull(stream("layout.json")) { "layout.json is missing" }.use { AdventLayout.parse(JsonParser.parseReader(InputStreamReader(it)).asJsonObject) }
        val paint = runCatching { ImageIO.read(png.inputStream())?.let { image -> AdventPaint(image.width, image.height, image.getRGB(0, 0, image.width, image.height, null, 0, image.width), geometry.textureWidth, geometry.textureHeight) } }.getOrNull()
        val shape = checkNotNull(AdventShapes.of(geometry, layout, paint)) { "board.geo.json has no doors" }
        val variables = ArrayList<String>()
        val bones = JsonObject()
        for (door in shape.doors) {
            variables += door.bone
            val channel = "variable.${door.bone}"
            bones.add(door.bone, JsonObject().apply { add("rotation", vector(if (door.hinge.pitch) channel else "0", if (door.hinge.pitch) "0" else channel, "0")) })
            val mark = AdventMarkers.mark(door.bone)
            for ((index, marker) in AdventMarkers.all(door.bone).withIndex()) {
                if (marker !in geometry.bones) continue
                if (mark !in variables) variables += mark
                val scale = "variable.$mark == ${index + 1}"
                bones.add(marker, JsonObject().apply { add("scale", vector(scale, scale, scale)) })
            }
            val label = AdventMarkers.label(door.bone)
            if (label in geometry.bones) bones.add(label, JsonObject().apply { add("scale", vector("0", "0", "0")) })
        }
        val prop = PropModel.load(geometryJson, text("board.animation.json"), png, "board", STATES, bones, variables)
        Model(prop, Identifier.fromNamespaceAndPath(PolyPlusConstants.ID, TEXTURE), shape)
    }.onFailure { LOBBY_LOGGER.warn("Advent board did not load", it) }.getOrNull()

    private fun vector(x: String, y: String, z: String): JsonArray = JsonArray().apply {
        add(x)
        add(y)
        add(z)
    }

    private fun text(name: String): String? = stream(name)?.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun stream(name: String): InputStream? = LobbyAdvent::class.java.getResourceAsStream(ROOT + name)

    private const val SIGHT_SLACK = 0.5
    private const val FOCUS_CENTRE = 0.55
    private const val FOCUS_HEIGHT_SHARE = 1.12

    //? if > 1.8.9 {
    private fun spark(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double, gold: Boolean) =
        level.addAlwaysVisibleParticle(if (gold) ParticleTypes.WAX_ON else ParticleTypes.WAX_OFF, x, y, z, vx, vy, vz)
    //?} else {
    /*private fun spark(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double, gold: Boolean) =
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, true, x, y, z, vx, vy, vz)
    *///?}
}
