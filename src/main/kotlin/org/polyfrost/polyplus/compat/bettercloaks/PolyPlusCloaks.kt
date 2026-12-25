package org.polyfrost.polyplus.compat.bettercloaks

import dev.deftu.bettercloaks.api.BetterCloaksApi
import dev.deftu.bettercloaks.api.BetterCloaksIntegration
import dev.deftu.bettercloaks.api.CapeAnswer
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import java.util.UUID
//? if > 1.8.9 {
import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache
import org.polyfrost.polyplus.client.cosmetics.render.CapeLayers
//?}
//? if >= 1.21.11 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState
//?}

/** Loaded only by Better Cloaks, through its entrypoint. Nothing else may refer to this class. */
class PolyPlusCloaks : BetterCloaksIntegration {
    override fun onReady(api: BetterCloaksApi) {
        //? if > 1.8.9
        api.registerGlow { cape -> CapeLayers.glowType(CosmeticAssetCache.capeForTexture(cape)) }
        BetterCloaksCompat.connect(Connection(api))
    }

    private class Connection(private val api: BetterCloaksApi) : BetterCloaksCompat.Bridge {
        override fun capeFor(playerId: UUID, name: String, hasMojangCape: Boolean): CapeLook =
            when (val answer = api.capeFor(playerId, name, hasMojangCape)) {
                is CapeAnswer.Cape -> CapeLook.Texture(answer.texture, raw = true, elytra = answer.hasElytra)
                CapeAnswer.None -> CapeLook.None
                CapeAnswer.Hidden -> CapeLook.Bare
            }

        override fun openSettings() = api.openSettings()

        //? if >= 1.21.11 {
        override fun dress(state: AvatarRenderState, playerId: UUID) = api.dress(state, playerId)
        //?}
    }
}
