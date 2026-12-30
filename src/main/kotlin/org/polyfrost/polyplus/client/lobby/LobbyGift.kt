@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.lobby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents
//? if >= 26.4
import net.minecraft.core.Holder
import net.minecraft.util.Mth
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.core.SectionPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.block.LightBlock
//?} else {
/*import net.minecraft.entity.particle.ParticleType
*///?}
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.events.SlotKey
import org.polyfrost.polyplus.client.utils.PlusRendererNatives
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

data class GiftAnchor(val x: Float, val y: Float)

internal data class GiftCell(val x: Int, val y: Int, val z: Int, val floor: Double = y.toDouble(), val sunk: Boolean = false, val room: Double = Double.MAX_VALUE)

internal class GiftFigure(val x: Double, val y: Double, val z: Double, val half: Double, val height: Double)

internal class GiftView(val x: Double, val y: Double, val z: Double, yaw: Double, pitch: Double, fov: Double = SQUARE_FOV, aspect: Double = 1.0) {
    private val lookX: Double
    private val lookY: Double
    private val lookZ: Double
    val forwardX: Double
    val forwardZ: Double
    val rightX: Double
    val rightZ: Double
    private val upX: Double
    private val upY: Double
    private val upZ: Double
    private val spanX: Double
    private val spanY: Double

    init {
        val yawRad = Math.toRadians(yaw)
        val pitchRad = Math.toRadians(pitch)
        forwardX = -sin(yawRad)
        forwardZ = cos(yawRad)
        lookX = forwardX * cos(pitchRad)
        lookY = -sin(pitchRad)
        lookZ = forwardZ * cos(pitchRad)
        rightX = -forwardZ
        rightZ = forwardX
        upX = -rightZ * lookY
        upY = rightZ * lookX - rightX * lookZ
        upZ = rightX * lookY
        val half = tan(Math.toRadians(fov / 2.0)).takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        spanY = half
        spanX = half * (aspect.takeIf { it.isFinite() && it > 0.0 } ?: 1.0)
    }

    fun depth(px: Double, py: Double, pz: Double): Double = (px - x) * lookX + (py - y) * lookY + (pz - z) * lookZ

    fun frame(box: GiftBox, minX: Double, minY: Double, minZ: Double, maxX: Double, maxY: Double, maxZ: Double): Boolean {
        for (corner in 0 until 8) {
            val px = if (corner and 1 == 0) minX else maxX
            val py = if (corner and 2 == 0) minY else maxY
            val pz = if (corner and 4 == 0) minZ else maxZ
            val depth = depth(px, py, pz)
            if (depth <= MIN_DEPTH) return false
            val dx = px - x
            val dy = py - y
            val dz = pz - z
            box.include((dx * rightX + dz * rightZ) / depth / spanX, (dx * upX + dy * upY + dz * upZ) / depth / spanY)
        }
        return true
    }

    private companion object {
        const val MIN_DEPTH = 0.1
        const val SQUARE_FOV = 90.0
    }
}

internal class GiftBox {
    private var left = Double.POSITIVE_INFINITY
    private var right = Double.NEGATIVE_INFINITY
    private var bottom = Double.POSITIVE_INFINITY
    var top = Double.NEGATIVE_INFINITY
        private set

    val empty: Boolean get() = left > right || bottom > top

    fun clear() {
        left = Double.POSITIVE_INFINITY
        right = Double.NEGATIVE_INFINITY
        bottom = Double.POSITIVE_INFINITY
        top = Double.NEGATIVE_INFINITY
    }

    fun include(x: Double, y: Double) {
        if (x < left) left = x
        if (x > right) right = x
        if (y < bottom) bottom = y
        if (y > top) top = y
    }

    fun include(other: GiftBox) {
        if (other.empty) return
        include(other.left, other.bottom)
        include(other.right, other.top)
    }

    fun contains(x: Double, y: Double): Boolean = !empty && x >= left && x <= right && y >= bottom && y <= top

    fun within(limit: Double): Boolean = !empty && left >= -limit && right <= limit && bottom >= -limit && top <= limit

    fun overlaps(other: GiftBox): Boolean =
        !empty && !other.empty && left < other.right && other.left < right && bottom < other.top && other.bottom < top

    fun touches(x: Double, y: Double): Boolean = contains(x * 2.0 - 1.0, 1.0 - y * 2.0)
}

internal class GiftLatch {
    var isOpen = false
        private set

    fun open(): Boolean {
        if (isOpen) return false
        isOpen = true
        return true
    }

    fun close(): Boolean {
        if (!isOpen) return false
        isOpen = false
        return true
    }

    fun reset() {
        isOpen = false
    }
}

private class GiftSize(val half: Double, val height: Double)

internal object GiftSpot {
    const val INSET = 0.09375
    const val HEIGHT = 0.9375
    private const val IDEAL_LATERAL = 1.6
    private const val IDEAL_TOWARD = 0.3
    private const val MIN_LATERAL = 0.8
    private const val MAX_LATERAL = 2.6
    private const val MIN_TOWARD = -0.4
    private const val MAX_TOWARD = 2.2
    private const val TOWARD_WEIGHT = 0.8
    private const val SIDE_COST = 0.6
    private const val RISE_COST = 1.5
    private const val MIN_CAMERA = 3.0
    private const val FLUSH = 0.3
    private const val SUNK_RISE = 0.75
    private const val FOOT_SHARE = 0.9
    private const val FOOT_FLAT = 0.2

    fun choose(
        view: GiftView,
        local: GiftFigure,
        cells: List<GiftCell>,
        figures: List<GiftFigure>,
        side: Double,
        panels: List<GiftBox> = emptyList(),
        half: Double = 0.5 - INSET,
        height: Double = HEIGHT,
        sees: (Double, Double, Double) -> Boolean = { _, _, _ -> true },
    ): GiftCell? {
        val size = GiftSize(half, height)
        val grid = HashMap<Long, GiftCell>(cells.size * 2)
        for (cell in cells) grid.putIfAbsent(GiftStage.key(cell.x, cell.z), cell)
        return pick(view, local, cells.filter { !it.sunk && abs(it.floor - local.y) < FLUSH }, figures, side, panels, size, sees, grid)
            ?: pick(view, local, cells, figures, side, panels, size, sees, grid)
    }

    private fun footing(grid: Map<Long, GiftCell>, cell: GiftCell, size: GiftSize): Boolean {
        val reach = size.half * FOOT_SHARE
        for (bx in floor(cell.x + 0.5 - reach).toInt()..floor(cell.x + 0.5 + reach).toInt()) {
            for (bz in floor(cell.z + 0.5 - reach).toInt()..floor(cell.z + 0.5 + reach).toInt()) {
                val under = grid[GiftStage.key(bx, bz)] ?: return false
                if (under.sunk || abs(under.floor - cell.floor) > FOOT_FLAT || under.room < size.height) return false
            }
        }
        return true
    }

    fun sunk(floor: Double, neighbours: DoubleArray): Boolean = neighbours.size == 4 && neighbours.all { it - floor >= SUNK_RISE }

    private fun pick(
        view: GiftView,
        local: GiftFigure,
        cells: List<GiftCell>,
        figures: List<GiftFigure>,
        side: Double,
        panels: List<GiftBox>,
        size: GiftSize,
        sees: (Double, Double, Double) -> Boolean,
        grid: Map<Long, GiftCell>,
    ): GiftCell? =
        cells.mapNotNull { cell -> cost(view, local, cell, side)?.let { cell to it } }
            .sortedBy { it.second }
            .firstOrNull { (cell, _) ->
                clear(view, cell, figures, panels, size.half, size.height) && cell.room >= size.height && footing(grid, cell, size) &&
                    sees(cell.x + 0.5, cell.floor + size.height / 2.0, cell.z + 0.5)
            }
            ?.first

    private fun cost(view: GiftView, local: GiftFigure, cell: GiftCell, side: Double): Double? {
        val dx = cell.x + 0.5 - local.x
        val dz = cell.z + 0.5 - local.z
        val lateral = dx * view.rightX + dz * view.rightZ
        val toward = -(dx * view.forwardX + dz * view.forwardZ)
        val reach = abs(lateral)
        if (reach < MIN_LATERAL || reach > MAX_LATERAL || toward < MIN_TOWARD || toward > MAX_TOWARD) return null
        val away = if (side != 0.0 && lateral * side < 0.0) SIDE_COST else 0.0
        return abs(reach - IDEAL_LATERAL) + abs(toward - IDEAL_TOWARD) * TOWARD_WEIGHT + away + abs(cell.floor - local.y) * RISE_COST
    }

    fun clear(view: GiftView, cell: GiftCell, figures: List<GiftFigure>, panels: List<GiftBox> = emptyList(), half: Double = 0.5 - INSET, height: Double = HEIGHT): Boolean {
        if (view.depth(cell.x + 0.5, cell.floor + height / 2.0, cell.z + 0.5) < MIN_CAMERA) return false
        val chest = GiftBox()
        if (!view.frame(chest, cell.x + 0.5 - half, cell.floor, cell.z + 0.5 - half, cell.x + 0.5 + half, cell.floor + height, cell.z + 0.5 + half)) return false
        if (panels.isNotEmpty() && (!chest.within(GiftStage.EDGE) || panels.any(chest::overlaps))) return false
        val other = GiftBox()
        return figures.none { figure ->
            other.clear()
            view.frame(other, figure.x - figure.half, figure.y, figure.z - figure.half, figure.x + figure.half, figure.y + figure.height, figure.z + figure.half) && chest.overlaps(other)
        }
    }
}

internal object GiftGlow {
    fun rise(above: Boolean, inside: Boolean): Int? = when {
        inside -> 0
        above -> 1
        else -> null
    }
}

internal class GiftSparkle(private val random: Random = Random.Default) {
    private var wait = 0

    fun due(reduced: Boolean): Boolean {
        if (wait <= 0) wait = if (reduced) random.nextInt(REDUCED_MIN, REDUCED_MAX + 1) else random.nextInt(GAP_MIN, GAP_MAX + 1)
        wait--
        return wait <= 0
    }

    fun reset() {
        wait = 0
    }

    private companion object {
        const val GAP_MIN = 4
        const val GAP_MAX = 6
        const val REDUCED_MIN = 24
        const val REDUCED_MAX = 32
    }
}

object LobbyGift {
    private const val FLAGS = 2 or 16
    private const val COVER_APRON = 2.5
    private const val COVER_STEP = 0.5
    private const val COVER_HEIGHT = 2
    private const val NANOS = 1_000_000_000.0
    private const val REACH = 6
    private const val MAX_ROOM = 4
    private const val HOME_WAIT_TICKS = 60
    private const val FLOOR_MIN = 0.85
    private const val FLUSH = 0.3
    private const val LOCAL_MARGIN = 0.1
    private const val FIGURE_HALF = 0.5
    private const val FIGURE_HEIGHT = 1.8
    private const val ANCHOR_LIFT = 0.35
    private const val SIGHT_LIFT = 1.0
    private const val SIGHT_SLACK = 0.5
    private const val LOOK_SECONDS = 3.5
    private const val EYE = 1.62
    private const val BODY_SHARE = 0.55f
    private const val PITCH_LIMIT = 45f
    private const val SCREEN_LEFT = -1.0
    private const val PANEL_PAD = 0.04
    private const val SLOT_CLEARANCE = 1.0
    private const val PEEK_TICKS = 10
    private const val CLOSE_TICKS = 10
    private const val CHEER_TICKS = 30
    private const val STEADY_TICKS = 3
    private const val SIGNATURE_GRAIN = 400f
    private const val LEAVE_PAUSE = 4
    private const val PEEK_GAP_NANOS = 600_000_000L
    private const val OPEN_PITCH = 1.1f
    private const val CLOSE_PITCH = 1.0f
    private const val VOLUME = 0.8f
    private const val GLOW_LEVEL = 15
    private const val RIM_OUT = 0.015
    private const val RIM_SHARE = 0.8
    private const val BOW_SHARE = 0.3
    private const val BOW_REACH = 0.18
    private const val SPARK_LIFT_MIN = 0.02
    private const val SPARK_LIFT_MAX = 0.045
    private const val SPARK_DRIFT = 0.006
    private const val SPARK_PUSH = 0.008
    private const val PUFFS = 10
    private const val REDUCED_PUFFS = 3
    private const val PUFF_SPREAD = 0.25
    private const val PUFF_DRIFT = 0.025
    private const val PUFF_LIFT = 0.04
    private const val BOARD_GAP = 0.35
    private const val BOARD_TOWARD = -0.4
    private const val BOARD_TURN = -20f
    private val BOARD_SCALES = doubleArrayOf(1.0, 0.85, 0.7)
    private val BOARD_SIDES = doubleArrayOf(1.0, -1.0)
    private const val BOARD_BACK = -2.4
    private const val BOARD_BACK_SHARE = 0.85
    private const val ROOT = "/assets/polyplus/lobby/advent/"
    private const val TEXTURES = "lobby/advent/"
    private const val GIFTS = "gifts/"
    private const val TREE_DIR = "tree/"
    private const val GIFT = "gift"
    private const val TREE = "tree"
    private const val LID = "lid"
    private const val BOW = "bow"
    private const val STAR = "star"
    private const val IDLE = "idle"
    private const val OPEN = "open"
    private const val CLOSE = "close"
    private const val PEEK = "peek"
    private const val CHARGE = "charge"
    private const val CHEER = "cheer"
    private val GIFT_STATES = listOf(IDLE, PEEK, CHARGE, OPEN, CLOSE)
    private val TREE_STATES = listOf(IDLE, CHEER)
    private val PILE_SIZES = intArrayOf(GiftArc.SLOTS, 4, 3, 2)
    private val TREE_SCALES = floatArrayOf(1f, 0.8f, 0.65f)
    private const val COVER_TOP = 0.0625 + 1e-4
    private val VARIANT = Regex("[a-z0-9_-]+")
    private val RISES = intArrayOf(0, -1, 1)
    private val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    private class Model(val prop: PropModel, val geometry: PropGeometry, val texture: Identifier, val shape: GiftShape, val scale: Float = 1f) {
        fun ticks(state: String, fallback: Int): Int = prop.ticks(state, fallback)
    }

    private class Prop(
        val seat: GiftSeat?,
        val model: Model,
        val entity: LobbyProp,
        val x: Double,
        val y: Double,
        val z: Double,
        val yaw: Float,
        val offset: GiftOffset?,
        val radius: Double,
    ) : GiftTarget(seat?.key, seat != null) {
        var peek = 0
        var peekedNanos = 0L
        var leave = 0
        var proxy = false
    }

    private class Plan(
        val view: GiftView,
        val camera: Vec3,
        val scene: GiftScene,
        val stray: GiftScene?,
        val claim: LobbySlot?,
        val model: Model?,
        val seed: Long,
        val path: String,
        val reasons: GiftReasons,
    ) {
        val board: Boolean get() = stray != null || scene.piece.board != null
    }

    private class Placed(
        val level: ClientLevel,
        val pos: BlockPos,
        val x: Double,
        val y: Double,
        val z: Double,
        val view: GiftView,
        val cameraX: Double,
        val cameraZ: Double,
        val piece: GiftPiece,
        val pile: GiftPile,
        val seed: Long,
        val festive: Boolean,
    ) {
        var tree: Prop? = null
        val gifts = ArrayList<Prop>()
        val targets = ArrayList<GiftTarget>()
        var doors: List<GiftDoor>? = null
        var glow: Pair<BlockPos, BlockState>? = null
        val cleared = ArrayList<Pair<BlockPos, BlockState>>()
        var cheer = 0
        var turn = 0
        var screen: List<GiftBox> = emptyList()
    }

    @Volatile
    var wanted = false

    @Volatile
    var festive = false

    @Volatile
    var home = false

    private var homePanels: List<GiftBox>? = null
    private var lastShown: Set<List<Int>> = emptySet()
    private var waited = 0
    private var window = 0L
    private var redo = false
    private var failedInputs: List<Any>? = null
    private var partialInputs: List<Any>? = null
    private var homeMark: Set<List<Int>> = emptySet()
    private var steady = 0

    @Volatile
    internal var doors: List<GiftDoor> = emptyList()

    @Volatile
    internal var reserved: List<LobbySlot> = emptyList()

    var anchor by mutableStateOf<GiftAnchor?>(null)
        private set

    var isOpen by mutableStateOf(false)
        private set

    internal var hovered by mutableStateOf<GiftHit?>(null)
        private set

    private val gifts: List<Model> by lazy(::loadGifts)
    private val tree: Model? by lazy(::loadTree)
    private val trees: List<Model> by lazy {
        val base = tree ?: return@lazy emptyList()
        TREE_SCALES.map { scale ->
            if (scale == 1f) base else GiftShapes.of(base.geometry, scale.toDouble(), LID, STAR)?.let { Model(base.prop, base.geometry, base.texture, it, scale) }
        }.filterNotNull()
    }
    private var placed: Placed? = null
    private var tried: ClientLevel? = null
    private var clear = false
    private var framed = false
    private val latch = GiftLatch()
    private val sparkle = GiftSparkle()
    private var opened: Prop? = null
    private var charging: Prop? = null
    private var pointed: GiftTarget? = null
    private var gaze: Vec3? = null
    private var openedNanos = 0L

    internal fun ready(): Boolean = LobbyScene.showing() && LobbyScene.revealStarted() && !LobbyScene.introPlaying()

    internal fun hit(x: Double, y: Double): GiftHit? = target(x, y)?.let { GiftHit(it.key, it.gift) }

    internal fun hover(x: Double, y: Double): GiftHit? {
        val over = target(x, y)
        if (over !== pointed) {
            pointed = over
            if (over is Prop && over.seat != null) peek(over)
        }
        val hit = over?.let { GiftHit(it.key, it.gift) }
        if (hit != hovered) hovered = hit
        return hit
    }

    fun leave() {
        pointed = null
        if (hovered != null) hovered = null
    }

    internal fun charge(key: SlotKey) {
        if (isOpen) return
        val prop = placed?.gifts?.firstOrNull { it.seat?.key == key && it.leave == 0 } ?: return
        charging = prop
        prop.peek = 0
        prop.entity.play(if (Motion.reduced) IDLE else CHARGE)
        LobbyCelebration.anticipate(lid(prop))
    }

    fun release() {
        val prop = charging ?: return
        charging = null
        if (prop !== opened) prop.entity.play(IDLE)
        LobbyCelebration.calm()
    }

    internal fun open(key: SlotKey?) {
        val spot = placed
        val prop = spot?.let { pick(it, key) }
        prop?.proxy = key != null && prop.seat?.key != key
        if (spot == null || prop == null) {
            charging = null
            LobbyCelebration.celebrate()
            return
        }
        if (!latch.open()) return
        isOpen = true
        opened = prop
        charging = null
        prop.seat?.pinned = true
        prop.peek = 0
        prop.entity.play(OPEN)
        sound(true)
        openedNanos = System.nanoTime()
        val origin = lid(prop)
        gaze = origin
        val crown = spot.tree?.let { tip(it) }
        cheer()
        LobbyCelebration.celebrate(origin, crown)
    }

    private fun pick(spot: Placed, key: SlotKey?): Prop? {
        val live = spot.gifts.filter { it.leave == 0 }
        key?.let { wanted -> live.firstOrNull { it.seat?.key == wanted } }?.let { return it }
        return live.filter { lit(it) }.minByOrNull { it.seat?.slot ?: Int.MAX_VALUE }
    }

    fun close() {
        if (!latch.close()) return
        isOpen = false
        val prop = opened ?: return
        opened = null
        prop.entity.play(CLOSE)
        sound(false)
        prop.live = false
        prop.leave = prop.model.ticks(CLOSE, CLOSE_TICKS) + LEAVE_PAUSE
        if (pointed === prop) leave()
    }

    internal fun tick(level: ClientLevel, stage: LobbyStage, avatars: List<LobbyAvatar>, eye: Vec3?, allowed: Boolean) {
        settle()
        placed?.takeIf { it.level !== level }?.let { gone -> runCatching { restore(gone) }.onFailure { drop() } }
        val local = avatars.firstOrNull { it.isLocal }
        val current = placed
        if (!wanted || !allowed || local == null) {
            if (current != null) restore(current)
            return
        }
        val stale = current != null && (current.festive != festive || current.tree?.entity?.removed == true || current.gifts.any { it.entity.removed } || LobbyAdvent.lost())
        if (current != null && stale) restore(current)
        val inputs = if (placed == null || partialInputs != null) inputs(avatars) else null
        if (placed == null) {
            val failed = failedInputs
            if (tried === level && failed != null && inputs != failed) tried = null
            if (tried === level || !stale && !settled()) return
            tried = level
            if (homePanels == null) redo = true
            waited = 0
            val plan = plan(level, stage, avatars, local)
            failedInputs = if (plan == null && gifts.isNotEmpty()) inputs else null
            if (plan == null) return
            place(level, stage, local, plan)
            partialInputs = inputs.takeIf { boardMissing() }
        } else if (current != null && inputs != partialInputs) {
            partialInputs = inputs
            val plan = plan(level, stage, avatars, local)
            if (plan != null && (plan.board || current.piece.tree == null && plan.scene.piece.tree != null)) {
                restore(current)
                place(level, stage, local, plan)
                partialInputs = inputs.takeIf { boardMissing() }
            }
        }
        val spot = placed ?: return
        sync(spot, force = false)
        keep(spot)
        animate(spot)
        twinkle(spot)
        clear = eye != null && visible(level, eye, spot)
        LobbyAdvent.tick(level, eye)
    }

    internal fun sight(projector: LobbyScene.Projector, eye: Vec3, look: Vec3) {
        LobbyAdvent.sight(projector, eye, look)
        val spot = placed
        framed = false
        if (spot == null || !clear || !ready() || LobbyScene.unrevealed(spot.pos.x, spot.pos.z)) {
            hide()
            return
        }
        if ((spot.x - eye.x) * look.x + (spot.y + SIGHT_LIFT - eye.y) * look.y + (spot.z - eye.z) * look.z <= 0.0) {
            hide()
            return
        }
        spot.tree?.let { frame(projector, eye, look, it) }
        for (prop in spot.gifts) frame(projector, eye, look, prop)
        val top = spot.tree?.let { it.y + it.model.shape.height } ?: spot.gifts.maxOfOrNull { it.y + it.model.shape.height } ?: (spot.y + SIGHT_LIFT)
        projector.project(spot.x, top + ANCHOR_LIFT, spot.z)
        val x = projector.x.toFloat()
        val y = projector.y.toFloat()
        if (abs(x) > 1f || abs(y) > 1f || !x.isFinite() || !y.isFinite()) {
            hide()
            return
        }
        framed = true
        val known = anchor
        if (known == null || known.x != x || known.y != y) anchor = GiftAnchor(x, y)
    }

    internal fun steer(avatar: LobbyAvatar) {
        val target = gaze ?: return
        if (placed == null || openedNanos == 0L) return
        if ((System.nanoTime() - openedNanos) / NANOS > LOOK_SECONDS) {
            openedNanos = 0L
            gaze = null
            return
        }
        val feet = avatar.position()
        val dx = target.x - feet.x
        val dy = target.y - (feet.y + EYE)
        val dz = target.z - feet.z
        val yaw = Math.toDegrees(atan2(-dx, dz)).toFloat()
        val pitch = (-Math.toDegrees(atan2(dy, hypot(dx, dz)))).toFloat().coerceIn(-PITCH_LIMIT, PITCH_LIMIT)
        val rest = avatar.rest.yaw
        avatar.gaze.aim(yaw, pitch, rest + Mth.wrapDegrees(yaw - rest) * BODY_SHARE)
    }

    fun forget() {
        val _ = placed?.let { spot -> runCatching { restore(spot) } }
        LobbyCelebration.forget()
        LobbyAdvent.forget()
        drop()
        tried = null
    }

    private fun hide() {
        if (anchor != null) anchor = null
    }

    private fun target(x: Double, y: Double): GiftTarget? {
        val spot = placed ?: return null
        if (!framed || anchor == null || !ready()) return null
        return GiftTargets.pick(spot.targets, x, y)
    }

    private fun settled(): Boolean = LobbyScene.revealStarted() && (homePanels != null || !LobbyFraming.onboarding && ++waited > HOME_WAIT_TICKS)

    private fun loadGifts(): List<Model> {
        val shapes = runCatching {
            checkNotNull(stream(GIFTS + "index.json")) { "gifts/index.json is missing" }.use { input ->
                JsonParser.parseReader(InputStreamReader(input)).asJsonObject.entrySet().map { (shape, colors) -> shape to colors.asJsonArray.map { it.asString } }
            }
        }.onFailure { LOBBY_LOGGER.warn("Gift list did not load", it) }.getOrNull().orEmpty()
        val models = ArrayList<Model>()
        for ((shape, colors) in shapes) {
            if (!VARIANT.matches(shape)) {
                LOBBY_LOGGER.warn("Gift shape {} has an invalid id", shape)
                continue
            }
            for (color in colors.distinct()) {
                if (!VARIANT.matches(color)) {
                    LOBBY_LOGGER.warn("Gift colour {} of {} has an invalid id", color, shape)
                    continue
                }
                model("$GIFTS$shape/", GIFT, GIFT_STATES, BOW, color)?.let(models::add)
            }
        }
        return models
    }

    private fun loadTree(): Model? = model(TREE_DIR, TREE, TREE_STATES, STAR)

    private val props = HashMap<String, PropModel>()

    private fun model(dir: String, name: String, states: List<String>, tip: String, skin: String = name): Model? = if (!PlusRendererNatives.available) null else runCatching {
        val geometryJson = checkNotNull(text("$dir$name.geo.json")) { "$dir$name.geo.json is missing" }
        val geometry = PropGeometryParser.parse(JsonParser.parseString(geometryJson).asJsonObject)
        val shape = checkNotNull(GiftShapes.of(geometry, 1.0, LID, tip)) { "$dir$name.geo.json has no cubes" }
        val png = checkNotNull(stream("$dir$skin.png")) { "$dir$skin.png is missing" }.use { it.readBytes() }
        val prop = props[dir] ?: PropModel.load(geometryJson, text("$dir$name.animation.json"), png, name, states).also { props[dir] = it }
        Model(prop, geometry, Identifier.fromNamespaceAndPath(PolyPlusConstants.ID, "$TEXTURES$dir$skin.png"), shape)
    }.onFailure { LOBBY_LOGGER.warn("Lobby model {} did not load", dir, it) }.getOrNull()

    private fun text(name: String): String? = stream(name)?.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun layout(): List<GiftBox> = homePanels ?: panels()

    private fun settle() {
        val size = windowKey()
        if (size != window) {
            if (window != 0L) redo = true
            window = size
            homePanels = null
            steady = 0
        }
        val shown = LobbyGlass.laidOut()
        if (!home || shown.isEmpty()) {
            steady = 0
            return
        }
        val mark = signature(shown)
        if (mark != lastShown) {
            lastShown = mark
            steady = 0
            return
        }
        if (++steady == STEADY_TICKS) {
            val layout = panels()
            homePanels = layout
            homeMark = mark
            if (redo || covers(layout)) {
                redo = false
                placed?.let(::restore)
            }
        }
    }

    private fun boardMissing(): Boolean = festive && LobbyAdvent.footprint() != null && !LobbyAdvent.shown()

    private fun inputs(avatars: List<LobbyAvatar>): List<Any> = listOf(homeMark, festive, window, avatars.map { LobbyCompat.blockAt(it.rest.pos) })

    private fun covers(panels: List<GiftBox>): Boolean = placed?.screen?.any { box -> panels.any(box::overlaps) } == true

    private fun signature(panels: List<LobbyGlass.Panel>): Set<List<Int>> =
        panels.mapTo(HashSet()) { panel -> listOf(panel.centerX, panel.centerY, panel.halfWidth, panel.halfHeight).map { (it * SIGNATURE_GRAIN).roundToInt() } }

    internal fun cheer() {
        val spot = placed ?: return
        val tree = spot.tree ?: return
        if (Motion.reduced) return
        tree.entity.play(CHEER)
        spot.cheer = tree.model.ticks(CHEER, CHEER_TICKS)
    }

    private fun panels(): List<GiftBox> {
        val shown = LobbyGlass.laidOut()
        if (shown.isEmpty()) return listOf(GiftStage.PLAY)
        return shown.map { panel ->
            GiftBox().apply {
                include((panel.centerX - panel.halfWidth) * 2.0 - 1.0 - PANEL_PAD, 1.0 - (panel.centerY + panel.halfHeight) * 2.0 - PANEL_PAD)
                include((panel.centerX + panel.halfWidth) * 2.0 - 1.0 + PANEL_PAD, 1.0 - (panel.centerY - panel.halfHeight) * 2.0 + PANEL_PAD)
            }
        }
    }

    private fun stream(name: String): InputStream? = LobbyGift::class.java.getResourceAsStream(ROOT + name)

    private fun plan(level: ClientLevel, stage: LobbyStage, avatars: List<LobbyAvatar>, local: LobbyAvatar): Plan? {
        val models = gifts
        if (models.isEmpty()) return null
        val rest = local.rest.pos
        val camera = stage.camera()
        val view = GiftView(camera.x, camera.y, camera.z, stage.yaw.toDouble(), stage.pitch.toDouble(), LobbyStage.CAMERA_FOV, aspect())
        val home = LobbyCompat.blockAt(rest)
        val cells = scan(level, stage, home)
        val self = GiftFigure(rest.x, rest.y, rest.z, LobbyAntics.HALF_WIDTH + LOCAL_MARGIN, FIGURE_HEIGHT)
        val present = avatars.filterNot { it.isLocal }.map { figure(it.rest.pos) }
        val slots = (stage.slots + stage.background).filter { slot -> slot !== local.rest }.map { it.pos }
        val reserved = cells.filter { cell -> slots.any { abs(it.x - (cell.x + 0.5)) < SLOT_CLEARANCE && abs(it.z - (cell.z + 0.5)) < SLOT_CLEARANCE } }
            .mapTo(HashSet()) { GiftStage.key(it.x, it.z) }
        val seed = home.asLong() * 31L + stage.yaw.toBits()
        val radius = models.maxOf { max(it.shape.spread, it.shape.round) }
        val height = models.maxOf { it.shape.height }
        val pieces = ArrayList<GiftPiece>(PILE_SIZES.size + TREE_SCALES.size)
        val owners = HashMap<GiftShape, Model>()
        if (festive) {
            val board = LobbyAdvent.footprint()
            if (board != null) {
                for (scale in BOARD_SCALES) {
                    for (option in trees) {
                        for (back in booleanArrayOf(true, false)) {
                            for (side in BOARD_SIDES) {
                                val half = board.half * scale
                                val lateral = side * if (back) (option.shape.round + half) * BOARD_BACK_SHARE else option.shape.round + half + BOARD_GAP
                                val toward = if (back) BOARD_BACK else BOARD_TOWARD
                                val stand = GiftBoard(lateral, toward, half, board.depth * scale, board.height * scale, scale)
                                pieces += GiftPiece(option.shape, GiftArc.plan(option.shape.round, radius, seed), radius, height, board = stand)
                                owners[option.shape] = option
                            }
                        }
                    }
                }
            }
            for (option in trees) {
                pieces += GiftPiece(option.shape, GiftArc.plan(option.shape.round, radius, seed), radius, height)
                owners[option.shape] = option
            }
        }
        for (size in PILE_SIZES) pieces += GiftPiece(null, GiftArc.plan(null, radius, seed, size), radius, height)
        val reasons = GiftReasons()
        val figures = listOf(self) + present
        val sees = { x: Double, y: Double, z: Double -> seen(level, camera, Vec3(x, y, z)) }
        var scene = GiftStage.choose(view, self, cells, figures, SCREEN_LEFT, pieces, reserved, layout(), reasons, sees = sees)
        var path = "normal"
        var claim: LobbySlot? = null
        var stray: GiftSlotScene? = null
        val stand = LobbyAdvent.footprint()?.takeIf { festive }
        if (stand != null && scene?.piece?.board == null) {
            val free = (stage.slots + stage.background).filter { it !== local.rest }
            val spots = free.map { GiftSlotSpot(it.pos.x, it.pos.z) }
            val alone = GiftPiece(null, emptyList(), radius, height, board = GiftBoard(0.0, 0.0, stand.half, stand.depth, stand.height))
            val current = scene
            if (current == null) {
                val found = GiftStage.slot(view, self, cells, figures, SCREEN_LEFT, pieces.filter { it.board != null } + alone, spots, layout(), reasons, sees)
                    ?: GiftStage.slot(view, self, cells, listOf(self), SCREEN_LEFT, listOf(alone), spots, layout(), reasons, sees)
                if (found != null) {
                    scene = found.scene
                    claim = free[found.slot]
                    path = if (found.scene.piece.tree != null) "party slot with tree" else "party slot"
                }
            } else {
                val placedProps = occupied(view, current)
                stray = GiftStage.slot(view, self, cells, figures, SCREEN_LEFT, listOf(alone), spots, layout(), reasons, sees, placedProps)
                    ?: GiftStage.slot(view, self, cells, listOf(self), SCREEN_LEFT, listOf(alone), spots, layout(), reasons, sees, placedProps)
                stray?.let {
                    claim = free[it.slot]
                    path = "normal, board on party slot"
                }
            }
        }
        if (stand != null && scene?.piece?.board == null && stray == null && claim == null) {
            val current = scene
            val props = if (current == null) figures else figures + occupied(view, current)
            val near = beside(view, self, cells, props, reserved, stand, radius, height, reasons, sees)
            when {
                near != null && current == null -> {
                    scene = near.scene
                    path = "board alone"
                }

                near != null -> {
                    stray = near
                    path = "$path, board beside"
                }

                current != null -> {
                    val first = beside(view, self, cells, figures, reserved, stand, radius, height, reasons, sees)
                    if (first != null) {
                        val props = figures + occupied(view, first.scene)
                        val rest = GiftStage.choose(view, self, cells, props, SCREEN_LEFT, pieces.filter { it.board == null }, reserved, layout(), reasons, sees = sees)
                        if (rest != null) {
                            scene = rest
                            stray = first
                            path = "board first"
                        }
                    }
                }
            }
        }
        if (scene == null) {
            LOBBY_LOGGER.info("No gift spot near {} among {} cells, rejected {}", home, cells.size, reasons)
            return null
        }
        return Plan(view, camera, scene, stray?.scene, claim, scene.piece.tree?.let(owners::get), seed, path, reasons)
    }

    private fun place(level: ClientLevel, stage: LobbyStage, local: LobbyAvatar, plan: Plan) {
        val view = plan.view
        val camera = plan.camera
        val scene = plan.scene
        val stray = plan.stray
        val model = plan.model
        val seed = plan.seed
        val cell = scene.cell
        val piece = scene.piece
        val pos = BlockPos(cell.x, cell.y, cell.z)
        val floor = cell.floor
        val x = cell.x + 0.5
        val z = cell.z + 0.5
        val spot = Placed(level, pos, x, floor, z, view, camera.x, camera.z, piece, GiftPile(gifts.size, seed, piece.offsets.size), seed, festive)
        if (piece.tree != null && model != null) {
            val yaw = facing(x, z, camera.x, camera.z)
            spot.tree = Prop(null, model, spawn(level, model, x, floor, z, yaw), x, floor, z, yaw, null, model.shape.half)
        }
        placed = spot
        piece.board?.let { board ->
            val (bx, bz) = GiftStage.spot(view, x, z, GiftOffset(board.toward, board.lateral, 0.0))
            val under = BlockPos(Math.floor(bx).toInt(), pos.y, Math.floor(bz).toInt())
            val by = floorOf(level, under)?.takeIf { abs(it - floor) < FLUSH } ?: floor
            val turn = if (board.lateral > 0.0) -BOARD_TURN else BOARD_TURN
            LobbyAdvent.place(level, bx, by, bz, facing(bx, bz, camera.x, camera.z) + turn, board.scale)
        }
        stray?.let { found ->
            val at = found.cell
            val bx = at.x + 0.5
            val bz = at.z + 0.5
            val turn = if (found.piece.tree != null) BOARD_TURN else 0f
            LobbyAdvent.place(level, bx, at.floor, bz, facing(bx, bz, camera.x, camera.z) + turn, found.piece.board?.scale ?: 1.0)
        }
        spot.screen = GiftStage.boxes(view, scene) + (stray?.let { GiftStage.boxes(view, it) } ?: emptyList())
        clearCover(level, spot, view, scene)
        stray?.let { clearCover(level, spot, view, it) }
        val taken = occupied(view, scene) + (stray?.let { occupied(view, it) } ?: emptyList())
        val covered = (stage.slots + stage.background).filter { slot -> slot !== local.rest && taken.any { abs(it.x - slot.pos.x) < it.half + SLOT_CLEARANCE && abs(it.z - slot.pos.z) < it.half + SLOT_CLEARANCE } }
        LobbyGift.reserved = (listOfNotNull(plan.claim) + covered).distinct()
        sync(spot, force = true, initial = true)
        sparkle.reset()
        LOBBY_LOGGER.info(
            "Gift set piece at {} on floor {} via {}: tree scale {}, board {}, slot {}, {} slots, {} gifts, rejected {}",
            pos, floor, plan.path, model?.scale ?: 0f, plan.board, plan.claim?.pos, piece.offsets.size, spot.gifts.size, plan.reasons,
        )
    }

    private fun beside(
        view: GiftView,
        self: GiftFigure,
        cells: List<GiftCell>,
        props: List<GiftFigure>,
        reserved: Set<Long>,
        stand: AdventFootprint,
        radius: Double,
        height: Double,
        reasons: GiftReasons,
        sees: (Double, Double, Double) -> Boolean,
    ): GiftSlotScene? {
        for (loose in booleanArrayOf(false, true)) {
            for (scale in BOARD_SCALES) {
                val board = GiftBoard(0.0, 0.0, stand.half * scale, stand.depth * scale, stand.height * scale, scale)
                val alone = GiftPiece(null, emptyList(), radius, height, board = board)
                val found = GiftStage.choose(view, self, cells, props, SCREEN_LEFT, listOf(alone), reserved, layout(), reasons, single = false, loose = loose, sees = sees)
                if (found != null) return GiftSlotScene(-1, found)
            }
        }
        return null
    }

    private fun occupied(view: GiftView, scene: GiftScene): List<GiftFigure> {
        val x = scene.cell.x + 0.5
        val z = scene.cell.z + 0.5
        val y = scene.cell.floor
        val piece = scene.piece
        val props = ArrayList<GiftFigure>(piece.offsets.size + 1)
        piece.tree?.let { props += GiftFigure(x, y, z, it.round, it.height) }
        piece.board?.let { board ->
            val (bx, bz) = GiftStage.spot(view, x, z, GiftOffset(board.toward, board.lateral, 0.0))
            props += GiftFigure(bx, y, bz, board.half, board.height)
        }
        for (offset in piece.offsets) {
            val (gx, gz) = GiftStage.spot(view, x, z, offset)
            props += GiftFigure(gx, y, gz, piece.radius, piece.height)
        }
        return props
    }

    private fun scan(level: ClientLevel, stage: LobbyStage, home: BlockPos): List<GiftCell> {
        val cells = ArrayList<GiftCell>()
        for (dx in -REACH..REACH) {
            for (dz in -REACH..REACH) {
                if (dx == 0 && dz == 0) continue
                if (stage.lanterns.any { it.x == home.x + dx && it.z == home.z + dz }) continue
                for (rise in RISES) {
                    val pos = home.offset(dx, rise, dz)
                    val floor = floorOf(level, pos) ?: continue
                    val around = DoubleArray(NEIGHBOURS.size) { surfaceOf(level, pos.offset(NEIGHBOURS[it].first, 0, NEIGHBOURS[it].second)) }
                    cells += GiftCell(pos.x, pos.y, pos.z, floor, GiftSpot.sunk(floor, around), room(level, pos, floor))
                    break
                }
            }
        }
        return cells
    }

    private fun sync(spot: Placed, force: Boolean, initial: Boolean = false) {
        val now = doors
        if (!force && now == spot.doors) return
        spot.doors = now
        val change = spot.pile.sync(now)
        if (change.added.isEmpty() && change.removed.isEmpty()) {
            glowing(spot)
            return
        }
        for (seat in change.removed) spot.gifts.firstOrNull { it.seat === seat }?.let { unseat(spot, it, !initial) }
        for (seat in change.added.sortedBy { it.slot }) seat(spot, seat, !initial)
        spot.targets.clear()
        spot.targets.addAll(spot.gifts)
        spot.tree?.let(spot.targets::add)
        glowing(spot)
    }

    private fun seat(spot: Placed, seat: GiftSeat, puff: Boolean) {
        val model = gifts.getOrNull(seat.variant) ?: return
        val level = spot.level
        val radius = model.shape.spread
        val offset = spot.piece.offsets.getOrNull(seat.slot) ?: return
        val (x, z) = GiftStage.spot(spot.view, spot.x, spot.z, offset)
        val floor = (standing(spot, offset) ?: spot.y) + draped(spot, offset, radius)
        val yaw = facing(x, z, spot.cameraX, spot.cameraZ) + offset.yaw.toFloat()
        val prop = Prop(seat, model, spawn(level, model, x, floor, z, yaw), x, floor, z, yaw, offset, radius)
        spot.gifts += prop
        if (puff) puff(level, x, floor + model.shape.height / 2.0, z)
    }

    private fun draped(spot: Placed, offset: GiftOffset, radius: Double): Double {
        val shape = spot.tree?.model?.shape ?: return 0.0
        return if (shape.skirt > 0.0 && offset.reach < shape.skirt + radius * 0.5) shape.skirtTop else 0.0
    }

    private fun standing(spot: Placed, offset: GiftOffset): Double? {
        val (x, z) = GiftStage.spot(spot.view, spot.x, spot.z, offset)
        val cell = BlockPos(floor(x).toInt(), spot.pos.y, floor(z).toInt())
        return floorOf(spot.level, cell)?.takeIf { abs(it - spot.y) < FLUSH }
    }

    private fun unseat(spot: Placed, prop: Prop, puff: Boolean) {
        LobbyProps.remove(prop.entity)
        spot.gifts -= prop
        spot.targets -= prop
        if (puff) puff(spot.level, prop.x, prop.y + prop.model.shape.height / 2.0, prop.z)
        if (pointed === prop) leave()
        if (charging === prop) {
            charging = null
            LobbyCelebration.calm()
        }
    }

    private fun depart(spot: Placed, prop: Prop) {
        unseat(spot, prop, true)
        prop.seat?.let {
            it.pinned = false
            if (prop.proxy) spot.pile.release(it) else spot.pile.claim(it)
        }
        sync(spot, force = true)
    }

    private fun lit(prop: Prop): Boolean = prop.leave == 0 && prop !== opened && prop.seat?.takeIf { it.key != null }?.ready == true

    private fun glowing(spot: Placed) {
        val wanted = opened != null || spot.gifts.any { lit(it) }
        val current = spot.glow
        if (wanted && current == null) {
            spot.glow = light(spot.level, spot.pos)
        } else if (!wanted && current != null) {
            spot.glow = null
            spot.level.setBlock(current.first, current.second, FLAGS)
            refresh(spot.level, current.first)
        }
    }

    private fun keep(spot: Placed) {
        val level = spot.level
        spot.glow?.let { keepGlow(level, it.first) }
    }

    private fun animate(spot: Placed) {
        glowing(spot)
        for (prop in spot.gifts.toList()) {
            if (prop.peek > 0 && --prop.peek == 0 && prop !== opened && prop !== charging && prop.leave == 0) prop.entity.play(IDLE)
            if (prop.leave > 0 && --prop.leave == 0) depart(spot, prop)
        }
        val tree = spot.tree ?: return
        if (spot.cheer > 0 && --spot.cheer == 0) tree.entity.play(IDLE)
    }

    private fun figure(pos: Vec3): GiftFigure = GiftFigure(pos.x, pos.y, pos.z, FIGURE_HALF, FIGURE_HEIGHT)

    private fun facing(x: Double, z: Double, cameraX: Double, cameraZ: Double): Float = Math.toDegrees(atan2(-(cameraX - x), cameraZ - z)).toFloat()

    private fun point(prop: Prop, at: GiftPoint): Vec3 {
        val radians = Math.toRadians(prop.yaw.toDouble())
        val c = cos(radians)
        val s = sin(radians)
        return Vec3(prop.x + at.x * c + at.z * s, prop.y + at.y, prop.z + at.x * s - at.z * c)
    }

    private fun lid(prop: Prop): Vec3 = point(prop, prop.model.shape.lid)

    private fun tip(prop: Prop): Vec3 = point(prop, prop.model.shape.tip)

    private fun frame(projector: LobbyScene.Projector, eye: Vec3, look: Vec3, prop: Prop) {
        val shape = prop.model.shape
        val radians = Math.toRadians(prop.yaw.toDouble())
        val c = cos(radians)
        val s = sin(radians)
        prop.box.clear()
        for (corner in 0 until 8) {
            val mx = if (corner and 1 == 0) -shape.halfX else shape.halfX
            val mz = if (corner and 4 == 0) -shape.halfZ else shape.halfZ
            val y = if (corner and 2 == 0) 0.0 else shape.height
            projector.project(prop.x + mx * c + mz * s, prop.y + y, prop.z + mx * s - mz * c)
            prop.box.include(projector.x, projector.y)
        }
        prop.depth = (prop.x - eye.x) * look.x + (prop.y + shape.height / 2.0 - eye.y) * look.y + (prop.z - eye.z) * look.z
    }

    private fun floorOf(level: ClientLevel, pos: BlockPos): Double? {
        val state = level.getBlockState(pos)
        if (!state.fluidState.isEmpty) return null
        val above = pos.above()
        if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty || !level.getFluidState(above).isEmpty) return null
        val shape = state.getCollisionShape(level, pos)
        if (state.`is`(Blocks.SNOW) && !shape.isEmpty) return pos.y + shape.max(Direction.Axis.Y)
        if (!state.isAir && !cover(level, pos, state)) return null
        val below = pos.below()
        val ground = level.getBlockState(below).getCollisionShape(level, below)
        if (ground.isEmpty || !level.getFluidState(below).isEmpty) return null
        val top = ground.max(Direction.Axis.Y)
        return if (top >= FLOOR_MIN && top <= 1.0) below.y + top else null
    }

    private fun clearCover(level: ClientLevel, spot: Placed, view: GiftView, scene: GiftScene) {
        val cx = scene.cell.x + 0.5
        val cz = scene.cell.z + 0.5
        val piece = scene.piece
        val columns = LinkedHashSet<Long>()
        fun area(x: Double, z: Double, radius: Double) {
            for (bx in floor(x - radius).toInt()..floor(x + radius).toInt()) {
                for (bz in floor(z - radius).toInt()..floor(z + radius).toInt()) columns += GiftStage.key(bx, bz)
            }
        }
        piece.tree?.let { area(cx, cz, it.round) }
        for (offset in piece.offsets) {
            val (gx, gz) = GiftStage.spot(view, cx, cz, offset)
            area(gx, gz, piece.radius)
        }
        piece.board?.let { board ->
            var along = board.toward - board.depth
            while (along <= board.toward + board.depth + COVER_APRON) {
                var across = board.lateral - board.half
                while (across <= board.lateral + board.half) {
                    val (px, pz) = GiftStage.spot(view, cx, cz, GiftOffset(along, across, 0.0))
                    columns += GiftStage.key(floor(px).toInt(), floor(pz).toInt())
                    across += COVER_STEP
                }
                along += COVER_STEP
            }
        }
        for (column in columns) {
            val x = (column shr Int.SIZE_BITS).toInt()
            val z = column.toInt()
            for (rise in 0..COVER_HEIGHT) {
                val at = BlockPos(x, scene.cell.y + rise, z)
                val state = level.getBlockState(at)
                if (state.isAir || !state.fluidState.isEmpty || !state.canBeReplaced() || state.`is`(Blocks.SNOW)) continue
                spot.cleared += at to state
                level.setBlock(at, Blocks.AIR.defaultBlockState(), FLAGS)
                refresh(level, at)
            }
        }
    }

    private fun cover(level: ClientLevel, pos: BlockPos, state: BlockState): Boolean {
        if (state.isAir || !state.fluidState.isEmpty || entity(state)) return false
        if (state.canBeReplaced()) return true
        val shape = state.getCollisionShape(level, pos)
        return shape.isEmpty || shape.max(Direction.Axis.Y) <= COVER_TOP
    }

    private fun room(level: ClientLevel, pos: BlockPos, floor: Double): Double {
        for (step in 1..MAX_ROOM) {
            val at = pos.above(step)
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty) return at.y - floor
        }
        return Double.MAX_VALUE
    }

    private fun surfaceOf(level: ClientLevel, pos: BlockPos): Double {
        val shape = level.getBlockState(pos).getCollisionShape(level, pos)
        if (!shape.isEmpty) return pos.y + shape.max(Direction.Axis.Y)
        val below = pos.below()
        val ground = level.getBlockState(below).getCollisionShape(level, below)
        return if (ground.isEmpty) below.y.toDouble() else below.y + ground.max(Direction.Axis.Y)
    }

    private fun seen(level: ClientLevel, eye: Vec3, point: Vec3): Boolean = LobbyStage.reach(level, eye, point) >= eye.distanceTo(point) - SIGHT_SLACK

    private fun visible(level: ClientLevel, eye: Vec3, spot: Placed): Boolean = seen(level, eye, Vec3(spot.x, spot.y + SIGHT_LIFT, spot.z))

    private fun peek(prop: Prop) {
        if (prop === opened || prop === charging || prop.leave > 0 || Motion.reduced || prop.peek > 0) return
        val now = System.nanoTime()
        if (prop.peekedNanos != 0L && now - prop.peekedNanos < PEEK_GAP_NANOS) return
        prop.peekedNanos = now
        prop.peek = prop.model.ticks(PEEK, PEEK_TICKS)
        prop.entity.play(PEEK)
    }

    private fun twinkle(spot: Placed) {
        if (!LobbyScene.particlesAllowed()) {
            sparkle.reset()
            return
        }
        val shining = spot.gifts.filter { lit(it) }
        if (shining.isEmpty()) {
            sparkle.reset()
            return
        }
        if (!sparkle.due(Motion.reduced)) return
        val prop = shining[spot.turn++ % shining.size]
        val shape = prop.model.shape
        val lift = Random.nextDouble(SPARK_LIFT_MIN, SPARK_LIFT_MAX)
        if (Random.nextDouble() < BOW_SHARE) {
            val tip = tip(prop)
            val angle = Random.nextDouble(0.0, Math.PI * 2.0)
            val reach = Random.nextDouble(0.0, BOW_REACH)
            spark(
                spot.level,
                tip.x + cos(angle) * reach,
                tip.y,
                tip.z + sin(angle) * reach,
                Random.nextDouble(-SPARK_DRIFT, SPARK_DRIFT),
                lift,
                Random.nextDouble(-SPARK_DRIFT, SPARK_DRIFT),
            )
            return
        }
        val rim = shape.half + RIM_OUT
        val along = Random.nextDouble(-rim, rim)
        val edge = if (Random.nextBoolean()) rim else -rim
        val across = Random.nextBoolean()
        val dx = if (across) edge else along
        val dz = if (across) along else edge
        spark(
            spot.level,
            prop.x + dx,
            prop.y + shape.height * RIM_SHARE,
            prop.z + dz,
            dx / rim * SPARK_PUSH + Random.nextDouble(-SPARK_DRIFT, SPARK_DRIFT),
            lift,
            dz / rim * SPARK_PUSH + Random.nextDouble(-SPARK_DRIFT, SPARK_DRIFT),
        )
    }

    private fun puff(level: ClientLevel, x: Double, y: Double, z: Double) {
        if (LobbyAdvent.focused) return
        if (!LobbyScene.particlesAllowed()) return
        repeat(if (Motion.reduced) REDUCED_PUFFS else PUFFS) {
            smoke(
                level,
                x + Random.nextDouble(-PUFF_SPREAD, PUFF_SPREAD),
                y + Random.nextDouble(-PUFF_SPREAD, PUFF_SPREAD),
                z + Random.nextDouble(-PUFF_SPREAD, PUFF_SPREAD),
                Random.nextDouble(-PUFF_DRIFT, PUFF_DRIFT),
                Random.nextDouble(0.0, PUFF_LIFT),
                Random.nextDouble(-PUFF_DRIFT, PUFF_DRIFT),
            )
        }
    }

    private fun restore(spot: Placed) {
        val level = spot.level
        spot.tree?.let { LobbyProps.remove(it.entity) }
        for (prop in spot.gifts) LobbyProps.remove(prop.entity)
        val glow = spot.glow
        glow?.let { level.setBlock(it.first, it.second, FLAGS) }
        glow?.let { refresh(level, it.first) }
        for ((at, state) in spot.cleared) {
            level.setBlock(at, state, FLAGS)
            refresh(level, at)
        }
        spot.cleared.clear()
        if (charging != null) LobbyCelebration.calm()
        LobbyAdvent.forget()
        drop()
        tried = null
    }

    private fun drop() {
        placed = null
        if (reserved.isNotEmpty()) reserved = emptyList()
        clear = false
        framed = false
        latch.reset()
        sparkle.reset()
        opened = null
        charging = null
        pointed = null
        gaze = null
        openedNanos = 0L
        if (isOpen) isOpen = false
        if (hovered != null) hovered = null
        if (anchor != null) anchor = null
    }

    internal fun crown(): Vec3? = placed?.tree?.let(::tip)

    private fun spawn(level: ClientLevel, model: Model, x: Double, y: Double, z: Double, yaw: Float): LobbyProp =
        LobbyProps.spawn(model.prop, level, model.texture, x, y, z, yaw, model.scale)

    //? if > 1.8.9 {
    private fun aspect(): Double = Minecraft.getInstance().window.let { it.width.toDouble() / it.height.coerceAtLeast(1) }

    private fun windowKey(): Long = Minecraft.getInstance().window.let { (it.width.toLong() shl Int.SIZE_BITS) or it.height.toLong() }

    private fun entity(state: BlockState): Boolean = state.hasBlockEntity()

    private fun light(level: ClientLevel, pos: BlockPos): Pair<BlockPos, BlockState>? {
        val rise = GiftGlow.rise(level.getBlockState(pos.above()).isAir, level.getBlockState(pos).isAir) ?: return null
        val at = pos.above(rise)
        val previous = level.getBlockState(at)
        level.setBlock(at, light(), FLAGS)
        refresh(level, at)
        return at to previous
    }

    private fun light(): BlockState = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, GLOW_LEVEL)

    private fun keepGlow(level: ClientLevel, at: BlockPos) {
        if (!level.getBlockState(at).isAir) return
        level.setBlock(at, light(), FLAGS)
        refresh(level, at)
    }

    private fun refresh(level: ClientLevel, at: BlockPos) {
        level.lightEngine.checkBlock(at)
        LobbyCompat.drainLight(level)
        level.setSectionDirtyWithNeighbors(SectionPos.blockToSectionCoord(at.x), SectionPos.blockToSectionCoord(at.y), SectionPos.blockToSectionCoord(at.z))
        LOBBY_LOGGER.debug("Gift glow at {} reads block light {}", at, level.getBrightness(LightLayer.BLOCK, at))
    }

    private fun spark(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.END_ROD, x, y, z, vx, vy, vz)

    private fun smoke(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.POOF, x, y, z, vx, vy, vz)

    internal fun sound(open: Boolean) {
        //~ if >= 26.4 'SoundEvents.BOOK_PUT' -> 'Holder.direct(SoundEvents.BOOK_PUT)'
        val event = if (open) SoundEvents.BOOK_PAGE_TURN else Holder.direct(SoundEvents.BOOK_PUT)
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(event, if (open) OPEN_PITCH else CLOSE_PITCH, VOLUME))
    }
    //?} else {
    /*private fun aspect(): Double = Minecraft.getInstance().let { it.width.toDouble() / it.height.coerceAtLeast(1) }

    private fun windowKey(): Long = Minecraft.getInstance().let { (it.width.toLong() shl Int.SIZE_BITS) or it.height.toLong() }

    private fun entity(state: BlockState): Boolean = state.block.hasBlockEntity()

    private fun light(level: ClientLevel, pos: BlockPos): Pair<BlockPos, BlockState>? = null

    private fun keepGlow(level: ClientLevel, at: BlockPos) = Unit

    private fun refresh(level: ClientLevel, at: BlockPos) = Unit

    private fun spark(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, true, x, y, z, vx, vy, vz)

    private fun smoke(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) {
        Minecraft.getInstance().particleEngine.addParticle(ParticleType.CLOUD.id, x, y, z, vx, vy, vz)
    }

    internal fun sound(open: Boolean) {
        val sound = SimpleSoundInstance.forUI(Identifier.fromNamespaceAndPath("dig.cloth"), if (open) OPEN_PITCH else CLOSE_PITCH, VOLUME)
        Minecraft.getInstance().soundManager.play(sound)
    }
    *///?}
}
