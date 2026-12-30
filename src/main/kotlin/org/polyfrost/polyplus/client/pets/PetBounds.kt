package org.polyfrost.polyplus.client.pets

import org.polyfrost.plusrenderer.CosmeticAsset
import org.polyfrost.plusrenderer.Renderer
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignalRecord
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal class PetBounds(private val radius: Float, private val top: Float) {
    fun halfWidth(body: Double, scale: Float): Double = max(body, min(radius.toDouble() * scale, MAX_HALF_WIDTH))

    fun height(body: Double, scale: Float): Double = max(body, min(top.toDouble() * scale, MAX_HEIGHT))

    companion object {
        val NONE = PetBounds(0f, 0f)
        private const val MAX_HALF_WIDTH = 0.45
        private const val MAX_HEIGHT = 1.8
        private const val SLOT = 0
        private const val WEARER = 1L
        private const val BLOCKS_PER_PIXEL = 1f / 16f

        fun measure(cosmetic: CosmeticAsset, archetype: PetArchetype): PetBounds {
            val renderer = Renderer()
            try {
                renderer.setRig(Renderer.RIG_ACTOR)
                renderer.loadAsset(SLOT, cosmetic)
                renderer.play(SLOT, 0.0)
                if (renderer.buildSkin() == 0) return NONE
                val ids = IntArray(PetVariables.NAMES.size) { renderer.hostVariableId(PetVariables.NAMES[it]) }
                val sections = IntArray(Renderer.SECTION_INTS)
                sections[Renderer.SECTION_ROOT] = 1
                sections[Renderer.SECTION_VARIABLES] = (ids.maxOrNull() ?: -1) + 1
                val layout = IntArray(Renderer.INPUT_LAYOUT_INTS)
                Renderer.inputLayout(sections, layout)
                val output = IntArray(Renderer.LAYOUT_INTS)
                renderer.outputLayout(sections, output)
                val row = FloatArray(layout[Renderer.INPUT_STRIDE])
                val signals = PlayerSignalRecord()
                signals.copyInto(row, layout[Renderer.INPUT_SIGNALS_AT])
                row[layout[Renderer.INPUT_DETAIL_AT]] = Renderer.DETAIL_FULL.toFloat()
                val root = layout[Renderer.INPUT_ROOT_AT]
                for (axis in 0 until 3) row[root + axis * 5] = BLOCKS_PER_PIXEL
                val variables = FloatArray(ids.size)
                PetPreviewVariables.fill(variables, archetype, signals)
                for (i in ids.indices) row[layout[Renderer.INPUT_VARIABLES_AT] + ids[i]] = variables[i]
                val posed = FloatArray(output[Renderer.LAYOUT_STRIDE])
                renderer.frameWearersShaped(0.0, longArrayOf(WEARER), 1, sections, row, Renderer.CORE_SPACE, posed)
                return of(renderer.skinPositions(), renderer.skinBones(), renderer.skinRuns(), posed)
            } finally {
                renderer.close()
            }
        }

        fun of(positions: FloatArray, bones: IntArray, runs: IntArray, posed: FloatArray): PetBounds {
            var radius = 0f
            var top = 0f
            for (run in 0 until runs.size / 4) {
                val start = runs[run * 4 + 1] * 4
                for (i in start until start + runs[run * 4 + 2] * 4) {
                    val b = bones[i] * 12
                    val px = positions[i * 3]
                    val py = positions[i * 3 + 1]
                    val pz = positions[i * 3 + 2]
                    val x = posed[b] * px + posed[b + 1] * py + posed[b + 2] * pz + posed[b + 3]
                    val y = posed[b + 4] * px + posed[b + 5] * py + posed[b + 6] * pz + posed[b + 7]
                    val z = posed[b + 8] * px + posed[b + 9] * py + posed[b + 10] * pz + posed[b + 11]
                    radius = max(radius, hypot(x, z))
                    top = max(top, y)
                }
            }
            return PetBounds(radius, top)
        }
    }
}
