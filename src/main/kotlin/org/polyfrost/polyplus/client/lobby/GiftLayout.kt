package org.polyfrost.polyplus.client.lobby

import org.joml.Quaternionf
import org.joml.Vector3f
import org.polyfrost.polyplus.client.events.SlotKey
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal data class GiftDoor(val key: SlotKey, val ready: Boolean)

internal data class GiftHit(val key: SlotKey?, val gift: Boolean)

internal class GiftPoint(val x: Double, val y: Double, val z: Double)

internal class GiftShape(
    val halfX: Double,
    val halfZ: Double,
    val height: Double,
    val lid: GiftPoint,
    val tip: GiftPoint,
    val round: Double = hypot(halfX, halfZ),
    val skirt: Double = 0.0,
    val skirtTop: Double = 0.0,
) {
    val half: Double get() = max(halfX, halfZ)

    val spread: Double get() = (half + hypot(halfX, halfZ)) / 2.0
}

internal object GiftShapes {
    private const val PIXELS = 16.0
    private const val LID_SHARE = 0.8
    private const val MAX_DEPTH = 32
    private const val STILL = 1e-4f
    private const val SKIRT = "skirt"

    fun frames(pngWidth: Int, pngHeight: Int, textureWidth: Int, textureHeight: Int): Int {
        if (pngWidth <= 0 || pngHeight <= 0 || textureWidth <= 0 || textureHeight <= 0) return 1
        val frames = (pngHeight.toDouble() * textureWidth) / (pngWidth.toDouble() * textureHeight)
        return if (frames.isFinite()) frames.roundToInt().coerceAtLeast(1) else 1
    }

    fun of(geometry: PropGeometry, scale: Double = 1.0, lid: String = "lid", tip: String = "bow"): GiftShape? {
        val whole = Bounds()
        var round = 0.0
        val lidBox = Bounds()
        val tipBox = Bounds()
        val skirtBox = Bounds()
        var skirtRound = 0.0
        val point = Vector3f()
        for (bone in geometry.bones.values) {
            val inLid = bone.name.equals(lid, ignoreCase = true)
            val inTip = under(geometry, bone, tip)
            val inSkirt = under(geometry, bone, SKIRT)
            for (cube in bone.cubes) {
                val x0 = min(cube.origin.x, cube.origin.x + cube.size.x) - cube.inflate
                val y0 = min(cube.origin.y, cube.origin.y + cube.size.y) - cube.inflate
                val z0 = min(cube.origin.z, cube.origin.z + cube.size.z) - cube.inflate
                val x1 = max(cube.origin.x, cube.origin.x + cube.size.x) + cube.inflate
                val y1 = max(cube.origin.y, cube.origin.y + cube.size.y) + cube.inflate
                val z1 = max(cube.origin.z, cube.origin.z + cube.size.z) + cube.inflate
                val pivot = cube.pivot ?: Vector3f((x0 + x1) / 2f, (y0 + y1) / 2f, (z0 + z1) / 2f)
                for (corner in 0 until 8) {
                    point.set(if (corner and 1 == 0) x0 else x1, if (corner and 2 == 0) y0 else y1, if (corner and 4 == 0) z0 else z1)
                    turn(point, cube.rotation, pivot, cube = true)
                    var link: PropBone? = bone
                    var depth = 0
                    while (link != null && depth++ < MAX_DEPTH) {
                        turn(point, link.rotation, link.pivot)
                        link = geometry.bones[link.parent]?.takeIf { it !== link }
                    }
                    if (inSkirt) {
                        skirtBox.include(point)
                        skirtRound = max(skirtRound, max(abs(point.x.toDouble()), abs(point.z.toDouble())))
                        continue
                    }
                    whole.include(point)
                    round = max(round, hypot(point.x.toDouble(), point.z.toDouble()))
                    if (inLid) lidBox.include(point)
                    if (inTip) tipBox.include(point)
                }
            }
        }
        if (whole.empty) return null
        val unit = scale / PIXELS
        val height = whole.maxY * unit
        if (!(height > 0.0)) return null
        return GiftShape(
            halfX = max(abs(whole.minX), abs(whole.maxX)) * unit,
            halfZ = max(abs(whole.minZ), abs(whole.maxZ)) * unit,
            height = height,
            lid = if (lidBox.empty) GiftPoint(0.0, height * LID_SHARE, 0.0) else GiftPoint(lidBox.midX * unit, lidBox.midY * unit, lidBox.midZ * unit),
            tip = if (tipBox.empty) GiftPoint(0.0, height, 0.0) else GiftPoint(tipBox.midX * unit, tipBox.maxY * unit, tipBox.midZ * unit),
            round = round * unit,
            skirt = skirtRound * unit,
            skirtTop = if (skirtBox.empty) 0.0 else skirtBox.maxY * unit,
        )
    }

    private fun under(geometry: PropGeometry, bone: PropBone, name: String): Boolean {
        var link: PropBone? = bone
        var depth = 0
        while (link != null && depth++ < MAX_DEPTH) {
            if (link.name.equals(name, ignoreCase = true)) return true
            link = geometry.bones[link.parent]?.takeIf { it !== link }
        }
        return false
    }

    private fun turn(point: Vector3f, rotation: Vector3f, pivot: Vector3f, cube: Boolean = false) {
        if (abs(rotation.x) < STILL && abs(rotation.y) < STILL && abs(rotation.z) < STILL) return
        val spin = if (cube) {
            Quaternionf().rotationXYZ(-radians(rotation.x), radians(rotation.y), -radians(rotation.z))
        } else {
            Quaternionf().rotationZYX(-radians(rotation.z), radians(rotation.y), -radians(rotation.x))
        }
        point.sub(pivot)
        spin.transform(point)
        point.add(pivot)
    }

    private fun radians(degrees: Float): Float = Math.toRadians(degrees.toDouble()).toFloat()

    private class Bounds {
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var minZ = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        var maxZ = Double.NEGATIVE_INFINITY

        val empty: Boolean get() = minX > maxX
        val midX: Double get() = (minX + maxX) / 2.0
        val midY: Double get() = (minY + maxY) / 2.0
        val midZ: Double get() = (minZ + maxZ) / 2.0

        fun include(point: Vector3f) {
            minX = min(minX, point.x.toDouble())
            minY = min(minY, point.y.toDouble())
            minZ = min(minZ, point.z.toDouble())
            maxX = max(maxX, point.x.toDouble())
            maxY = max(maxY, point.y.toDouble())
            maxZ = max(maxZ, point.z.toDouble())
        }
    }
}

internal class GiftOffset(val toward: Double, val lateral: Double, val yaw: Double, val slot: Int = 0) {
    val reach: Double get() = hypot(toward, lateral)
}

internal class GiftDisc(val toward: Double, val lateral: Double, val radius: Double)

internal object GiftArc {
    const val SLOTS = 6
    private val TREE_ANGLES = doubleArrayOf(0.0, -46.0, 46.0, -84.0, 84.0, -66.0)
    private val PILE_ANGLES = doubleArrayOf(0.0, -62.0, 62.0, -125.0, 125.0, 180.0)
    private const val CLEAR = 0.04
    private const val STEP = 0.04
    private const val SPREAD = 2.4
    private const val GAP = 0.05
    private const val ANGLE_JITTER = 6.0
    private const val YAW_JITTER = 12.0

    fun plan(tree: Double?, radius: Double, seed: Long, slots: Int = SLOTS): List<GiftOffset> {
        val taken = ArrayList<GiftDisc>(slots)
        return (0 until slots.coerceIn(1, SLOTS)).map { slot ->
            seat(slot, radius, taken, tree, seed, null).also { taken += GiftDisc(it.toward, it.lateral, radius) }
        }
    }

    fun seat(slot: Int, radius: Double, taken: List<GiftDisc>, tree: Double?, seed: Long, cap: GiftOffset?): GiftOffset {
        val random = Random(seed * 31L + slot)
        val angles = if (tree != null) TREE_ANGLES else PILE_ANGLES
        val angle = Math.toRadians(angles[slot.coerceIn(0, SLOTS - 1)] + random.nextDouble(-ANGLE_JITTER, ANGLE_JITTER))
        val yaw = random.nextDouble(-YAW_JITTER, YAW_JITTER)
        val start = if (tree != null) tree + radius + CLEAR else 0.0
        val limit = cap?.reach?.coerceAtLeast(start) ?: (start + SPREAD)
        var reach = start
        while (reach < limit && blocked(cos(angle) * reach, sin(angle) * reach, radius, taken)) reach += STEP
        val at = min(reach, limit)
        return GiftOffset(cos(angle) * at, sin(angle) * at, yaw, slot)
    }

    private fun blocked(toward: Double, lateral: Double, radius: Double, taken: List<GiftDisc>): Boolean =
        taken.any { hypot(it.toward - toward, it.lateral - lateral) < it.radius + radius + GAP }
}

internal class GiftSeat(val slot: Int, val variant: Int, val key: SlotKey?) {
    var ready = false
    var pinned = false
}

internal class GiftChange(val added: List<GiftSeat>, val removed: List<GiftSeat>)

internal class GiftPile(private val variants: Int, private val seed: Long, private val slots: Int = GiftArc.SLOTS) {
    private val held = ArrayList<GiftSeat>(slots)
    private val claimed = HashSet<SlotKey>()
    private val vacated = HashSet<Int>()

    val seats: List<GiftSeat> get() = held

    fun of(key: SlotKey): GiftSeat? = held.firstOrNull { it.key == key }

    fun front(): GiftSeat? = held.filter { it.ready && it.key != null }.minByOrNull { it.slot }

    fun first(): GiftSeat? = held.minByOrNull { it.slot }

    fun sync(doors: List<GiftDoor>): GiftChange {
        val live = doors.filter { it.key !in claimed }.distinctBy { it.key }
        val chosen = (live.filter { it.ready } + live.filterNot { it.ready }).take(slots)
        val wanted = chosen.associateBy { it.key }
        val added = ArrayList<GiftSeat>()
        val removed = ArrayList<GiftSeat>()
        held.filter { seat -> seat.key != null && seat.key !in wanted && !seat.pinned }.forEach {
            held -= it
            removed += it
        }
        for (seat in held) seat.key?.let(wanted::get)?.let { seat.ready = it.ready }
        for (door in chosen) {
            if (held.any { it.key == door.key }) continue
            val free = free(avoid = false)
            val spares = held.filter { it.key == null && !it.pinned }
            val spare = if (door.ready) spares.minByOrNull { it.slot } else spares.maxByOrNull { it.slot }
            val slot = when {
                free != null && (spare == null || !door.ready || free < spare.slot) -> free

                spare != null -> {
                    held -= spare
                    removed += spare
                    spare.slot
                }

                else -> continue
            }
            val seat = GiftSeat(slot, variant(door.key.hashCode().toLong() * KEY_SALT), door.key).also { it.ready = door.ready }
            held += seat
            added += seat
        }
        val seated = held.count { it.key != null }
        val target = (seated + FILLERS).coerceIn(MIN.coerceAtMost(slots), slots).coerceAtLeast(seated)
        while (held.size > target) {
            val spare = held.filter { it.key == null && !it.pinned }.maxByOrNull { it.slot } ?: break
            held -= spare
            removed += spare
        }
        while (held.size < target) {
            val slot = free(avoid = true) ?: break
            val seat = GiftSeat(slot, variant(slot.toLong() * SLOT_SALT + 1L), null)
            held += seat
            added += seat
        }
        added.removeAll { it in removed }
        removed.removeAll { it in added }
        return GiftChange(added.filter { it in held }, removed)
    }

    fun claim(seat: GiftSeat) {
        if (!held.remove(seat)) return
        seat.key?.let(claimed::add)
        vacated += seat.slot
    }

    fun release(seat: GiftSeat) {
        if (held.remove(seat)) vacated += seat.slot
    }

    private fun free(avoid: Boolean): Int? {
        val open = (0 until slots).filter { slot -> held.none { it.slot == slot } }
        if (avoid) open.firstOrNull { it !in vacated }?.let { return it }
        return open.firstOrNull()
    }

    private fun variant(salt: Long): Int {
        if (variants <= 1) return 0
        val first = Random(seed xor salt).nextInt(variants)
        val used = held.mapTo(HashSet()) { it.variant }
        for (step in 0 until variants) {
            val pick = (first + step) % variants
            if (pick !in used) return pick
        }
        return first
    }

    private companion object {
        const val MIN = 4
        const val FILLERS = 2
        const val KEY_SALT = -0x61C8864680B583EBL
        const val SLOT_SALT = 0x2545F4914F6CDD1DL
    }
}

internal open class GiftTarget(val key: SlotKey?, val gift: Boolean) {
    val box = GiftBox()
    var depth = 0.0
    var live = true
}

internal object GiftTargets {
    fun pick(targets: List<GiftTarget>, x: Double, y: Double): GiftTarget? {
        var best: GiftTarget? = null
        for (target in targets) {
            if (!target.live || !target.gift || !target.box.touches(x, y)) continue
            if (best == null || target.depth < best.depth) best = target
        }
        return best ?: targets.firstOrNull { it.live && !it.gift && it.box.touches(x, y) }
    }
}

internal class GiftBoard(val lateral: Double, val toward: Double, val half: Double, val depth: Double, val height: Double, val scale: Double = 1.0) {
    fun blocks(offset: GiftOffset, radius: Double): Boolean {
        val across = offset.lateral - lateral
        val along = offset.toward - toward
        return TURNS.any { turn ->
            val angle = Math.toRadians(turn)
            val x = across * cos(angle) - along * sin(angle)
            val z = across * sin(angle) + along * cos(angle)
            abs(x) < half + radius && abs(z) < depth + radius
        }
    }

    private companion object {
        val TURNS = doubleArrayOf(-20.0, 0.0, 20.0)
    }
}

internal class GiftPiece(
    val tree: GiftShape?,
    val offsets: List<GiftOffset>,
    val radius: Double,
    val height: Double,
    least: Int = LEAST,
    val board: GiftBoard? = null,
) {
    val least: Int = if (offsets.isEmpty()) 0 else least.coerceIn(1, offsets.size)

    val treeHalf: Double get() = tree?.round ?: 0.0

    val span: Double get() = max(max(treeHalf, board?.let { abs(it.lateral) + it.half } ?: 0.0), offsets.maxOfOrNull { abs(it.lateral) + radius } ?: radius)

    fun keep(survivors: List<GiftOffset>): GiftPiece = if (survivors.size == offsets.size) this else GiftPiece(tree, survivors, radius, height, least, board)

    private companion object {
        const val LEAST = 2
    }
}

internal class GiftScene(val cell: GiftCell, val piece: GiftPiece)

internal enum class GiftMiss { FLAT, FRAME, PANELS, FIGURES, SIGHT }

internal class GiftReasons {
    private val counts = IntArray(GiftMiss.entries.size)

    operator fun get(miss: GiftMiss): Int = counts[miss.ordinal]

    fun count(miss: GiftMiss) {
        counts[miss.ordinal]++
    }

    override fun toString(): String = GiftMiss.entries.joinToString { "${it.name.lowercase()} ${counts[it.ordinal]}" }
}

internal class GiftFit(val piece: GiftPiece?, val miss: GiftMiss?)

internal class GiftSlotSpot(val x: Double, val z: Double)

internal class GiftSlotScene(val slot: Int, val scene: GiftScene)

internal object GiftStage {
    const val EDGE = 0.92
    const val TOP = 0.55
    const val PLAY_HALF = 0.35
    const val PLAY_TOP = -0.55
    private const val FLAT = 0.2
    private const val FLUSH = 0.3
    private const val MIN_CAMERA = 3.0
    private const val LOCAL_GAP = 1.0
    private const val MIN_LATERAL = 0.8
    private const val LATERAL_ROOM = 3.0
    private const val TREE_TOWARD = -0.6
    private const val PILE_TOWARD = 0.0
    private const val MIN_TOWARD = -3.5
    private const val MAX_TOWARD = 2.2
    private const val TOWARD_WEIGHT = 0.6
    private const val SIDE_COST = 1.2
    private const val RISE_COST = 1.5
    private const val SIGHT_LIFT = 1.0
    private const val TREE_FOOT = 0.7
    private const val SLOT_CLEAR = 0.6
    private const val SLOT_FAR = 100.0
    private const val LOOSE_ROOM = 1.5
    private const val BOARD_SIGHT_LIFT = 0.35
    private const val FOOT_STEP = 0.25
    private const val BOARD_SIGHT_MIDDLE = 0.55
    private val BOARD_TURNS = doubleArrayOf(-20.0, 0.0, 20.0)
    private val BOARD_SIGHT_SPREAD = doubleArrayOf(-0.8, 0.0, 0.8)
    private const val BOARD_TOWARD = -1.5
    private const val BOARD_MIN_TOWARD = -5.0
    private const val SIGNATURE_GRAIN = 400f

    val PLAY = GiftBox().apply {
        include(-PLAY_HALF, -1.0)
        include(PLAY_HALF, PLAY_TOP)
    }

    fun choose(
        view: GiftView,
        local: GiftFigure,
        cells: List<GiftCell>,
        figures: List<GiftFigure>,
        side: Double,
        pieces: List<GiftPiece>,
        reserved: Set<Long> = emptySet(),
        panels: List<GiftBox> = listOf(PLAY),
        reasons: GiftReasons = GiftReasons(),
        single: Boolean = true,
        loose: Boolean = false,
        sees: (Double, Double, Double) -> Boolean = { _, _, _ -> true },
    ): GiftScene? {
        val grid = HashMap<Long, GiftCell>(cells.size * 2)
        for (cell in cells) grid.putIfAbsent(key(cell.x, cell.z), cell)
        val flush = cells.filter { !it.sunk && abs(it.floor - local.y) < FLUSH }
        for (piece in pieces) {
            for (strict in booleanArrayOf(true, false)) {
                val blocked = if (strict) reserved else emptySet()
                pick(view, local, flush, grid, figures, side, piece, blocked, panels, reasons, loose, sees)?.let { return it }
                pick(view, local, cells, grid, figures, side, piece, blocked, panels, reasons, loose, sees)?.let { return it }
            }
        }
        if (!single) return null
        val last = pieces.lastOrNull() ?: return null
        val free = cells.filter { key(it.x, it.z) !in reserved }
        val cell = GiftSpot.choose(view, local, free, figures, side, panels, last.radius, last.height, sees)
            ?: GiftSpot.choose(view, local, cells, figures, side, panels, last.radius, last.height, sees)
            ?: return null
        return GiftScene(cell, GiftPiece(null, listOf(GiftOffset(0.0, 0.0, 0.0)), last.radius, last.height, 1))
    }

    fun signature(panels: List<LobbyGlass.Panel>): Set<List<Int>> =
        panels.mapTo(HashSet()) { panel -> listOf(panel.centerX, panel.centerY, panel.halfWidth, panel.halfHeight).map { (it * SIGNATURE_GRAIN).roundToInt() } }

    fun improves(current: GiftPiece, next: GiftPiece, board: Boolean): Boolean = board || current.tree == null && next.tree != null

    fun key(x: Int, z: Int): Long = (x.toLong() shl 32) or (z.toLong() and 0xFFFFFFFFL)

    fun slot(
        view: GiftView,
        local: GiftFigure,
        cells: List<GiftCell>,
        figures: List<GiftFigure>,
        side: Double,
        pieces: List<GiftPiece>,
        slots: List<GiftSlotSpot>,
        panels: List<GiftBox> = listOf(PLAY),
        reasons: GiftReasons = GiftReasons(),
        sees: (Double, Double, Double) -> Boolean = { _, _, _ -> true },
        props: List<GiftFigure> = emptyList(),
    ): GiftSlotScene? {
        val grid = HashMap<Long, GiftCell>(cells.size * 2)
        for (cell in cells) grid.putIfAbsent(key(cell.x, cell.z), cell)
        for (piece in pieces) {
            val board = piece.board ?: continue
            var best: GiftSlotScene? = null
            var bestCost = Double.POSITIVE_INFINITY
            for ((index, slot) in slots.withIndex()) {
                val cx = slot.x + view.forwardX * board.toward - view.rightX * board.lateral
                val cz = slot.z + view.forwardZ * board.toward - view.rightZ * board.lateral
                val cell = grid[key(floor(cx).toInt(), floor(cz).toInt())] ?: continue
                val crowd = figures.filter { hypot(it.x - slot.x, it.z - slot.z) > SLOT_CLEAR } + props
                val fit = fit(view, cell, piece, grid, crowd, emptySet(), panels, sees = sees)
                val kept = fit.piece
                if (kept == null) {
                    fit.miss?.let(reasons::count)
                    continue
                }
                if (!seen(view, cell, kept, sees)) {
                    reasons.count(GiftMiss.SIGHT)
                    continue
                }
                val rank = cost(view, local, cell, side, piece) ?: (SLOT_FAR + hypot(cell.x + 0.5 - local.x, cell.z + 0.5 - local.z))
                if (rank < bestCost) {
                    bestCost = rank
                    best = GiftSlotScene(index, GiftScene(cell, kept))
                }
            }
            if (best != null) return best
        }
        return null
    }

    fun spot(view: GiftView, centerX: Double, centerZ: Double, offset: GiftOffset): Pair<Double, Double> =
        Pair(centerX - view.forwardX * offset.toward + view.rightX * offset.lateral, centerZ - view.forwardZ * offset.toward + view.rightZ * offset.lateral)

    private fun pick(
        view: GiftView,
        local: GiftFigure,
        cells: List<GiftCell>,
        grid: Map<Long, GiftCell>,
        figures: List<GiftFigure>,
        side: Double,
        piece: GiftPiece,
        reserved: Set<Long>,
        panels: List<GiftBox>,
        reasons: GiftReasons,
        loose: Boolean,
        sees: (Double, Double, Double) -> Boolean,
    ): GiftScene? {
        val ranked = cells.mapNotNull { cell -> cost(view, local, cell, side, piece, loose)?.let { cell to it } }.sortedBy { it.second }
        for ((cell, _) in ranked) {
            val fit = fit(view, cell, piece, grid, figures, reserved, panels, loose, sees)
            val kept = fit.piece
            if (kept == null) {
                fit.miss?.let(reasons::count)
                continue
            }
            if (!seen(view, cell, kept, sees)) {
                reasons.count(GiftMiss.SIGHT)
                continue
            }
            return GiftScene(cell, kept)
        }
        return null
    }

    private fun cost(view: GiftView, local: GiftFigure, cell: GiftCell, side: Double, piece: GiftPiece, loose: Boolean = false): Double? {
        val dx = cell.x + 0.5 - local.x
        val dz = cell.z + 0.5 - local.z
        val lateral = dx * view.rightX + dz * view.rightZ
        val toward = -(dx * view.forwardX + dz * view.forwardZ)
        val reach = abs(lateral)
        val ideal = piece.span + local.half + LOCAL_GAP
        val room = if (loose) LOOSE_ROOM else 1.0
        val deepest = if (piece.board != null) BOARD_MIN_TOWARD else MIN_TOWARD
        if (reach < MIN_LATERAL || reach > ideal + LATERAL_ROOM * room || toward < deepest * room || toward > MAX_TOWARD) return null
        val away = if (side != 0.0 && lateral * side < 0.0) SIDE_COST else 0.0
        val aim = when {
            piece.board != null -> BOARD_TOWARD
            piece.tree != null -> TREE_TOWARD
            else -> PILE_TOWARD
        }
        return abs(reach - ideal) + abs(toward - aim) * TOWARD_WEIGHT + away + abs(cell.floor - local.y) * RISE_COST
    }

    fun fits(view: GiftView, cell: GiftCell, piece: GiftPiece, grid: Map<Long, GiftCell>, figures: List<GiftFigure>, reserved: Set<Long> = emptySet(), panels: List<GiftBox> = listOf(PLAY)): Boolean =
        fit(view, cell, piece, grid, figures, reserved, panels).piece != null

    fun fit(
        view: GiftView,
        cell: GiftCell,
        piece: GiftPiece,
        grid: Map<Long, GiftCell>,
        figures: List<GiftFigure>,
        reserved: Set<Long> = emptySet(),
        panels: List<GiftBox> = listOf(PLAY),
        loose: Boolean = false,
        sees: (Double, Double, Double) -> Boolean = { _, _, _ -> true },
    ): GiftFit {
        val floor = cell.floor
        val cx = cell.x + 0.5
        val cz = cell.z + 0.5
        if (view.depth(cx, floor + SIGHT_LIFT, cz) < MIN_CAMERA) return GiftFit(null, GiftMiss.FRAME)
        fun ground(x: Double, z: Double, need: Double): Boolean {
            val bx = floor(x).toInt()
            val bz = floor(z).toInt()
            if (key(bx, bz) in reserved) return false
            val under = grid[key(bx, bz)] ?: return false
            return !under.sunk && abs(under.floor - floor) < FLAT && under.room >= need
        }
        val bodies = ArrayList<GiftBox>(figures.size)
        for (figure in figures) {
            val body = GiftBox()
            if (view.frame(body, figure.x - figure.half, figure.y, figure.z - figure.half, figure.x + figure.half, figure.y + figure.height, figure.z + figure.half)) bodies += body
        }
        fun judge(box: GiftBox): GiftMiss? = when {
            !box.within(EDGE) || box.top > TOP -> GiftMiss.FRAME
            panels.any(box::overlaps) -> GiftMiss.PANELS
            bodies.any(box::overlaps) -> GiftMiss.FIGURES
            else -> null
        }
        val tree = piece.tree
        if (tree != null) {
            if (!covered(cx, cz, tree.round * TREE_FOOT) { gx, gz -> ground(gx, gz, tree.height) }) return GiftFit(null, GiftMiss.FLAT)
            val box = GiftBox()
            if (!view.frame(box, cx - tree.round, floor, cz - tree.round, cx + tree.round, floor + tree.height, cz + tree.round)) return GiftFit(null, GiftMiss.FRAME)
            judge(box)?.let { return GiftFit(null, it) }
        }
        val board = piece.board
        if (board != null) {
            val (bx, bz) = spot(view, cx, cz, GiftOffset(board.toward, board.lateral, 0.0))
            if (!footprint(view, bx, bz, board) { x, z -> ground(x, z, board.height) }) return GiftFit(null, GiftMiss.FLAT)
            val box = GiftBox()
            if (!frameBoard(view, box, bx, floor, bz, board)) return GiftFit(null, GiftMiss.FRAME)
            val miss = if (loose) {
                when {
                    !box.within(EDGE) -> GiftMiss.FRAME
                    panels.any(box::overlaps) -> GiftMiss.PANELS
                    bodies.any(box::overlaps) -> GiftMiss.FIGURES
                    else -> null
                }
            } else {
                judge(box)
            }
            miss?.let { return GiftFit(null, it) }
        }
        val survivors = ArrayList<GiftOffset>(piece.offsets.size)
        val misses = IntArray(GiftMiss.entries.size)
        for (offset in piece.offsets) {
            if (board != null && board.blocks(offset, piece.radius)) {
                misses[GiftMiss.FRAME.ordinal]++
                continue
            }
            val (x, z) = spot(view, cx, cz, offset)
            if (!covered(x, z, piece.radius) { gx, gz -> ground(gx, gz, piece.height) }) {
                misses[GiftMiss.FLAT.ordinal]++
                continue
            }
            val box = GiftBox()
            val miss = when {
                !view.frame(box, x - piece.radius, floor, z - piece.radius, x + piece.radius, floor + piece.height, z + piece.radius) -> GiftMiss.FRAME
                else -> judge(box) ?: GiftMiss.SIGHT.takeUnless { sees(x, floor + piece.height / 2.0, z) }
            }
            if (miss != null) {
                misses[miss.ordinal]++
                continue
            }
            survivors += offset
        }
        if (survivors.size < piece.least) return GiftFit(null, GiftMiss.entries.maxBy { misses[it.ordinal] })
        return GiftFit(piece.keep(survivors), null)
    }

    private fun seen(view: GiftView, cell: GiftCell, piece: GiftPiece, sees: (Double, Double, Double) -> Boolean): Boolean {
        val board = piece.board
        if (board == null || piece.tree != null) {
            if (!sees(cell.x + 0.5, cell.floor + SIGHT_LIFT, cell.z + 0.5)) return false
        }
        return board == null || boardSeen(view, cell, board, sees)
    }

    private fun boardSeen(view: GiftView, cell: GiftCell, board: GiftBoard, sees: (Double, Double, Double) -> Boolean): Boolean {
        for (share in BOARD_SIGHT_SPREAD) {
            val (x, z) = spot(view, cell.x + 0.5, cell.z + 0.5, GiftOffset(board.toward + board.depth, board.lateral + board.half * share, 0.0))
            if (!sees(x, cell.floor + BOARD_SIGHT_LIFT, z)) return false
        }
        val (mx, mz) = spot(view, cell.x + 0.5, cell.z + 0.5, GiftOffset(board.toward, board.lateral, 0.0))
        return sees(mx, cell.floor + board.height * BOARD_SIGHT_MIDDLE, mz)
    }

    fun boxes(view: GiftView, scene: GiftScene): List<GiftBox> {
        val cx = scene.cell.x + 0.5
        val cz = scene.cell.z + 0.5
        val floor = scene.cell.floor
        val piece = scene.piece
        val out = ArrayList<GiftBox>(piece.offsets.size + 2)
        piece.tree?.let { tree ->
            val box = GiftBox()
            if (view.frame(box, cx - tree.round, floor, cz - tree.round, cx + tree.round, floor + tree.height, cz + tree.round)) out += box
        }
        piece.board?.let { board ->
            val (bx, bz) = spot(view, cx, cz, GiftOffset(board.toward, board.lateral, 0.0))
            val box = GiftBox()
            if (frameBoard(view, box, bx, floor, bz, board)) out += box
        }
        for (offset in piece.offsets) {
            val (x, z) = spot(view, cx, cz, offset)
            val box = GiftBox()
            if (view.frame(box, x - piece.radius, floor, z - piece.radius, x + piece.radius, floor + piece.height, z + piece.radius)) out += box
        }
        return out
    }

    private fun samples(half: Double): DoubleArray {
        val steps = ceil(half * 2.0 / FOOT_STEP).toInt().coerceAtLeast(1)
        return DoubleArray(steps + 1) { -half + half * 2.0 * it / steps }
    }

    private fun covered(x: Double, z: Double, radius: Double, ground: (Double, Double) -> Boolean): Boolean {
        for (bx in floor(x - radius).toInt()..floor(x + radius).toInt()) {
            for (bz in floor(z - radius).toInt()..floor(z + radius).toInt()) {
                if (!ground(bx + 0.5, bz + 0.5)) return false
            }
        }
        return true
    }

    private fun footprint(view: GiftView, x: Double, z: Double, board: GiftBoard, ground: (Double, Double) -> Boolean): Boolean {
        val toX = view.x - x
        val toZ = view.z - z
        val length = hypot(toX, toZ).takeIf { it > 0.0 } ?: return false
        for (turn in BOARD_TURNS) {
            val angle = Math.toRadians(turn)
            val faceX = (toX * cos(angle) - toZ * sin(angle)) / length
            val faceZ = (toX * sin(angle) + toZ * cos(angle)) / length
            for (across in samples(board.half)) {
                for (along in samples(board.depth)) {
                    if (!ground(x - faceZ * across + faceX * along, z + faceX * across + faceZ * along)) return false
                }
            }
        }
        return true
    }

    private fun frameBoard(view: GiftView, box: GiftBox, x: Double, floor: Double, z: Double, board: GiftBoard): Boolean {
        val edge = GiftBox()
        val toX = view.x - x
        val toZ = view.z - z
        val length = hypot(toX, toZ).takeIf { it > 0.0 } ?: return false
        for (turn in BOARD_TURNS) {
            val angle = Math.toRadians(turn)
            val faceX = (toX * cos(angle) - toZ * sin(angle)) / length
            val faceZ = (toX * sin(angle) + toZ * cos(angle)) / length
            for (across in doubleArrayOf(-board.half, board.half)) {
                for (along in doubleArrayOf(-board.depth, board.depth)) {
                    val px = x - faceZ * across + faceX * along
                    val pz = z + faceX * across + faceZ * along
                    edge.clear()
                    if (!view.frame(edge, px, floor, pz, px, floor + board.height, pz)) return false
                    box.include(edge)
                }
            }
        }
        return true
    }
}
