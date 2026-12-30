package org.polyfrost.polyplus.client.pets

import org.polyfrost.plusrenderer.CosmeticAsset
import org.polyfrost.plusrenderer.Renderer
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignals
import kotlin.math.max
import kotlin.math.min

internal object PetBounds {
    private const val SLOT = 0
    private const val WEARER = 1L
    private const val BLOCKS_PER_PIXEL = 1f / 16f

    // also leaves a pet room to pass a carpet its owner isn't standing on
    private const val ROOM_SLACK = 0.2

    fun fit(room: Double, bodyHeight: Double, height: Double): Double = max(bodyHeight, min(height, room - ROOM_SLACK))

    fun top(cosmetic: CosmeticAsset, archetype: PetArchetype): Float {
        val renderer = Renderer()
        try {
            renderer.setRig(Renderer.RIG_ACTOR)
            renderer.loadAsset(SLOT, cosmetic)
            renderer.play(SLOT, 0.0)
            if (renderer.buildSkin() == 0) return 0f
            val ids = IntArray(PetVariables.NAMES.size) { renderer.hostVariableId(PetVariables.NAMES[it]) }
            val sections = IntArray(Renderer.SECTION_INTS)
            sections[Renderer.SECTION_ROOT] = 1
            sections[Renderer.SECTION_VARIABLES] = (ids.maxOrNull() ?: -1) + 1
            val layout = IntArray(Renderer.INPUT_LAYOUT_INTS)
            Renderer.inputLayout(sections, layout)
            val output = IntArray(Renderer.LAYOUT_INTS)
            renderer.outputLayout(sections, output)
            val row = FloatArray(layout[Renderer.INPUT_STRIDE])
            val signals = PlayerSignals.NEUTRAL
            signals.copyInto(row, layout[Renderer.INPUT_SIGNALS_AT])
            row[layout[Renderer.INPUT_DETAIL_AT]] = Renderer.DETAIL_FULL.toFloat()
            val root = layout[Renderer.INPUT_ROOT_AT]
            for (axis in 0 until 3) row[root + axis * 5] = BLOCKS_PER_PIXEL
            val variables = FloatArray(ids.size)
            PetPreviewVariables.fill(variables, archetype, signals)
            for (i in ids.indices) row[layout[Renderer.INPUT_VARIABLES_AT] + ids[i]] = variables[i]
            val posed = FloatArray(output[Renderer.LAYOUT_STRIDE])
            renderer.frameWearersShaped(0.0, longArrayOf(WEARER), 1, sections, row, Renderer.CORE_SPACE, posed)
            return PetExtent.of(renderer.skinPositions(), renderer.skinBones(), renderer.skinRuns(), posed)?.top ?: 0f
        } finally {
            renderer.close()
        }
    }
}
