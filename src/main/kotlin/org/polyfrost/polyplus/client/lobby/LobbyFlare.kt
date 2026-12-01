package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LightBlock
import net.minecraft.world.level.block.state.BlockState
//?}
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal data class FlareCell(val dx: Int, val dy: Int, val dz: Int)

internal object FlarePlan {
    const val PEAK = 15
    const val REDUCED_PEAK = 12
    const val CHARGE_PEAK = 6
    const val CELLS = 3
    const val RADIUS = 2

    private const val HOLD_TICKS = 5
    private const val REDUCED_HOLD_TICKS = 6
    private const val REDUCED_FLOOR = 3
    private const val REDUCED_STEP = 3
    private const val REDUCED_STEP_TICKS = 3
    private const val CHARGE_START = 10
    private const val CHARGE_BASE = 2
    private const val CHARGE_STEP_TICKS = 12
    private const val DIM_STEP = 2
    private const val SPREAD = 2

    private val FADE = listOf(13 to 3, 11 to 3, 9 to 4, 7 to 4, 5 to 5, 3 to 6, 1 to 6)

    private val CANDIDATES: List<FlareCell> = buildList {
        for (dx in -RADIUS..RADIUS) for (dy in -RADIUS..RADIUS) for (dz in -RADIUS..RADIUS) {
            if (dx * dx + dy * dy + dz * dz <= RADIUS * RADIUS) add(FlareCell(dx, dy, dz))
        }
    }.sortedWith(compareBy({ it.dx * it.dx + (it.dy - 1) * (it.dy - 1) + it.dz * it.dz }, { -it.dy }, { it.dx }, { it.dz }))

    fun levels(reduced: Boolean, from: Int = 0): IntArray {
        val out = ArrayList<Int>()
        val peak = if (reduced) REDUCED_PEAK else PEAK
        if (reduced) {
            var level = max(from + REDUCED_STEP, REDUCED_FLOOR)
            while (level < peak) {
                repeat(REDUCED_STEP_TICKS) { out += level }
                level += REDUCED_STEP
            }
        }
        repeat(if (reduced) REDUCED_HOLD_TICKS else HOLD_TICKS) { out += peak }
        for ((level, ticks) in FADE) if (level < peak) repeat(ticks) { out += level }
        return out.toIntArray()
    }

    fun charge(tick: Int): Int = if (tick < CHARGE_START) 0 else min(CHARGE_PEAK, CHARGE_BASE + (tick - CHARGE_START) / CHARGE_STEP_TICKS)

    fun dim(level: Int): Int = max(0, level - DIM_STEP)

    fun cells(air: (Int, Int, Int) -> Boolean): List<FlareCell> {
        val open = CANDIDATES.filter { air(it.dx, it.dy, it.dz) }
        val chosen = ArrayList<FlareCell>(CELLS)
        for (cell in open) {
            if (chosen.size == CELLS) break
            if (chosen.all { apart(it, cell) >= SPREAD }) chosen += cell
        }
        for (cell in open) {
            if (chosen.size == CELLS) break
            if (cell !in chosen) chosen += cell
        }
        return chosen
    }

    private fun apart(a: FlareCell, b: FlareCell): Int = abs(a.dx - b.dx) + abs(a.dy - b.dy) + abs(a.dz - b.dz)
}

object LobbyFlare {
    //? if > 1.8.9 {
    private const val FLAGS = 2 or 16

    private enum class Mode { IDLE, CHARGE, PULSE, DIM }

    private var mode = Mode.IDLE
    private var tick = 0
    private var plan = IntArray(0)
    private var target: Vec3? = null
    private var anchor: BlockPos? = null
    private var world: ClientLevel? = null
    private var placed: BlockState? = null
    private var shown = 0
    private val cells = ArrayList<Pair<BlockPos, BlockState>>()

    fun charge(origin: Vec3) {
        if (mode == Mode.PULSE) return
        if (mode != Mode.CHARGE) tick = 0
        mode = Mode.CHARGE
        target = origin
    }

    fun pulse(origin: Vec3, reduced: Boolean) {
        plan = FlarePlan.levels(reduced, shown)
        tick = 0
        mode = Mode.PULSE
        target = origin
    }

    fun dim() {
        if (mode == Mode.CHARGE) mode = Mode.DIM
    }

    fun forget() {
        clear()
        mode = Mode.IDLE
        tick = 0
        plan = IntArray(0)
        target = null
    }

    fun tick(level: ClientLevel) {
        if (world != null && world !== level) clear()
        val wanted = when (mode) {
            Mode.IDLE -> return
            Mode.CHARGE -> FlarePlan.charge(tick)
            Mode.PULSE -> plan.getOrElse(tick) { -1 }
            Mode.DIM -> FlarePlan.dim(shown)
        }
        tick++
        val point = target
        if (point == null || wanted < 0 || (wanted == 0 && mode == Mode.DIM)) {
            forget()
            return
        }
        show(level, BlockPos.containing(point), wanted)
    }

    private fun show(level: ClientLevel, at: BlockPos, wanted: Int) {
        if (anchor != at || world !== level) {
            clear()
            pick(level, at)
        }
        if (wanted == shown || cells.isEmpty()) return
        val state = if (wanted > 0) Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, wanted) else null
        val held = placed
        for ((pos, original) in cells) {
            val current = level.getBlockState(pos)
            if (!current.isAir && current !== held) continue
            level.setBlock(pos, state ?: original, FLAGS)
        }
        placed = state
        shown = wanted
        relight(level)
    }

    private fun pick(level: ClientLevel, at: BlockPos) {
        anchor = at
        world = level
        for (cell in FlarePlan.cells { dx, dy, dz -> level.getBlockState(at.offset(dx, dy, dz)).isAir }) {
            val pos = at.offset(cell.dx, cell.dy, cell.dz)
            cells += pos to level.getBlockState(pos)
        }
    }

    private fun clear() {
        val level = world
        val held = placed
        if (level != null && held != null) {
            for ((pos, original) in cells) if (level.getBlockState(pos) === held) level.setBlock(pos, original, FLAGS)
            relight(level)
        }
        cells.clear()
        anchor = null
        world = null
        placed = null
        shown = 0
    }

    private fun relight(level: ClientLevel) {
        if (cells.isEmpty()) return
        for ((pos, _) in cells) level.lightEngine.checkBlock(pos)
        LobbyCompat.drainLight(level)
        cells.map { (pos, _) ->
            Triple(SectionPos.blockToSectionCoord(pos.x), SectionPos.blockToSectionCoord(pos.y), SectionPos.blockToSectionCoord(pos.z))
        }.distinct().forEach { (x, y, z) -> level.setSectionDirtyWithNeighbors(x, y, z) }
    }
    //?} else {
    /*fun charge(origin: Vec3) = Unit

    fun pulse(origin: Vec3, reduced: Boolean) = Unit

    fun dim() = Unit

    fun forget() = Unit

    fun tick(level: ClientLevel) = Unit
    *///?}
}
