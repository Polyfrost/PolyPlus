package org.polyfrost.polyplus.client.gui.preview

import net.minecraft.resources.Identifier
import org.joml.Vector3fc
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment
import org.polyfrost.polyplus.client.pets.PetAsset

sealed interface PlayerPreviewSource {
    data object LocalLive : PlayerPreviewSource

    data class Override(
        val equipment: CosmeticEquipment,
        val pet: PetAsset? = null,
        val capeCosmeticId: Int? = null,
        val mojangCape: Identifier? = null,
        val skin: PreviewSkin? = null,
        val tint: PreviewTint? = null,
        val emote: PreviewEmote? = null,
        val rawCape: Boolean = false,
    ) : PlayerPreviewSource
}

data class PreviewEmote(val id: Int, val play: Int = 0, val still: Boolean = false, val channel: String = "")

/** [texture] is the full id the texture is registered under, such as `minecraft:textures/entity/player/wide/steve.png` */
data class PreviewSkin(val texture: Identifier, val slim: Boolean)

data class PreviewTint(val particleColor: Int?)

class PreviewLights(val key: Vector3fc, val fill: Vector3fc)
