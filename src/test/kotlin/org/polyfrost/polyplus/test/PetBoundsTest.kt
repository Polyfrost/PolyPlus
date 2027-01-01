package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.cosmetics.CosmeticRevision
import org.polyfrost.polyplus.client.pets.PetAsset
import org.polyfrost.polyplus.client.pets.PetAssets
import org.polyfrost.polyplus.client.pets.PetSimulation
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.writeText

class PetBoundsTest {
    @TempDir
    lateinit var dir: Path

    private fun pet(archetype: String, height: Int, roll: Int = 0, scale: Float = 1f, width: Int = 4): PetAsset {
        dir.resolve("pet.json").writeText("""{"archetype": "$archetype", "scale": $scale}""")
        dir.resolve("model.geo.json").writeText(
            """
            {"format_version": "1.12.0", "minecraft:geometry": [{
              "description": {"identifier": "geometry.test", "texture_width": 64, "texture_height": 64},
              "bones": [{"name": "body", "pivot": [0, 0, 0], "rotation": [0, 0, $roll],
                "cubes": [{"origin": [${-width / 2}, 0, -2], "size": [$width, $height, 4], "uv": [0, 0]}]}]
            }]}
            """.trimIndent(),
        )
        ImageIO.write(BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "png", dir.resolve("texture.png").toFile())
        return checkNotNull(PetAssets.parse(7, CosmeticRevision.of("test", null), dir))
    }

    @Test
    fun `a tall flying pet collides with its whole height`() {
        val asset = pet("flying", 20)
        assertEquals(1.25, PetSimulation.height(asset), 0.01)
    }

    @Test
    fun `walking pets use their model too`() {
        assertEquals(1.25, PetSimulation.height(pet("walking", 20)), 0.01)
    }

    @Test
    fun `a tilted bone counts as it is posed`() {
        assertEquals(0.6, PetSimulation.height(pet("flying", 20, roll = 90)), 0.01)
    }

    @Test
    fun `a wide pet fits past an open door`() {
        for (archetype in listOf("flying", "walking")) {
            val asset = pet(archetype, 20, width = 40)
            assertEquals(0.25, PetSimulation.halfWidth(asset), 1.0e-6)
            assertTrue(0.5 - PetSimulation.halfWidth(asset) >= 3.0 / 16.0)
        }
    }

    @Test
    fun `the width follows the pet scale`() {
        assertEquals(0.125, PetSimulation.halfWidth(pet("flying", 20, scale = 0.5f)), 1.0e-6)
        assertEquals(0.5, PetSimulation.halfWidth(pet("flying", 20, scale = 2f)), 1.0e-6)
    }

    @Test
    fun `big pets still fit where their owner does`() {
        assertEquals(1.8, PetSimulation.height(pet("flying", 40)), 0.01)
    }

    @Test
    fun `small pets keep the default box and shoulder pets are not measured`() {
        assertEquals(0.6, PetSimulation.height(pet("flying", 4)), 0.01)
        assertEquals(0.6, PetSimulation.height(pet("shoulder", 20)), 0.01)
    }
}
