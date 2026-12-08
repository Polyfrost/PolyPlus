package org.polyfrost.polyplus.compat.capes

import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeSource
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTarget
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTier

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
//?}

internal object WynntilsCapeSource : CapeSource {
    override val provider = CapeProvider.WYNNTILS
    override val tier = CapeTier.VIEW_ONLY

    override fun available(): Boolean = WynntilsCapes.available()

    override fun capeFor(target: CapeTarget): CapeLook {
        //? if > 1.8.9 {
        val player = Minecraft.getInstance().level?.getPlayerByUUID(target.id) ?: return CapeLook.None
        return if (WynntilsCapes.drawsCape(player)) CapeLook.Below else CapeLook.None
        //?} else {
        /*return CapeLook.None
        *///?}
    }
}
