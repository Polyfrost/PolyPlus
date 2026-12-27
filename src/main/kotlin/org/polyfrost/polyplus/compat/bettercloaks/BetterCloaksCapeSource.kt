package org.polyfrost.polyplus.compat.bettercloaks

import org.polyfrost.polyplus.client.cosmetics.MojangCapeService
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeSource
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTarget
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTier
import org.polyfrost.polyplus.client.utils.ClientPlatform

/** Better Cloaks' own pick between OptiFine, MinecraftCapes and the other services it knows. */
internal object BetterCloaksCapeSource : CapeSource {
    override val provider = CapeProvider.BETTER_CLOAKS
    override val tier = CapeTier.SHOW_HIDE
    override val editLabel = "Settings"

    override suspend fun openEditor(): String? {
        ClientPlatform.runOnMain(BetterCloaksCompat::openSettings)
        return null
    }

    override fun available(): Boolean = BetterCloaksCompat.available()

    override fun capeFor(target: CapeTarget): CapeLook {
        val worn = target.below == provider
        val hasMojangCape = hasMojangCape(target)
        // In a world it has already put its cape on the skin, with the right animation frame and elytra. It can't see
        // a Minecraft cape you just equipped, though, and you may have ranked that one higher.
        if (worn && !hasMojangCape) return CapeLook.Below
        val name = target.name ?: return if (worn) CapeLook.Below else CapeLook.None
        val look = BetterCloaksCompat.capeFor(target.id, name, hasMojangCape)
        return if (worn && look is CapeLook.Texture) CapeLook.Below else look
    }

    private fun hasMojangCape(target: CapeTarget): Boolean = when {
        // It ranks a cape from a mod it doesn't know like a Minecraft one.
        target.belowCape && target.below == null -> true

        // Your skin can be out of date, and a cape Better Cloaks hides isn't on it at all.
        target.local && MojangCapeService.isLoaded() -> MojangCapeService.activeCape() != null

        else -> target.below == CapeProvider.MOJANG
    }
}
