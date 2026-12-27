package org.polyfrost.polyplus.client.cosmetics.capes

import org.polyfrost.polyplus.client.cosmetics.CapeResolver
import org.polyfrost.polyplus.client.cosmetics.MojangCapeService
import org.polyfrost.polyplus.client.cosmetics.MojangCapeState

internal object MojangCapeSource : ManagedCapeSource {
    override val provider = CapeProvider.MOJANG
    override val tier = CapeTier.MANAGE

    override fun available(): Boolean = true

    override fun capeFor(target: CapeTarget): CapeLook {
        // A cape mod PolyPlus doesn't know put this one on, and your Minecraft cape would only cover it.
        if (target.below == null && target.belowCape) return CapeLook.None
        if (target.local && MojangCapeService.isLoaded()) {
            val active = MojangCapeService.activeCape() ?: return CapeLook.None
            MojangCapeService.texture(active)?.let { return CapeLook.Texture(it) }
        }
        return if (target.below == provider) CapeLook.Below else CapeLook.Vanilla
    }

    override fun owned(): List<OwnedCape> {
        if (!MojangCapeService.isLoaded()) return emptyList()
        val capes = (MojangCapeService.state as? MojangCapeState.Loaded)?.capes ?: return emptyList()
        return capes.map { OwnedCape(provider, it.id, it.name, it.active, MojangCapeService.texture(it)) }
    }

    override suspend fun equip(id: String): Result<Unit> = MojangCapeService.select(id).map { CapeResolver.invalidate() }

    override suspend fun unequip(): Result<Unit> = MojangCapeService.clear().map { CapeResolver.invalidate() }
}
