package org.polyfrost.polyplus.client.cosmetics.capes

import org.polyfrost.polyplus.client.cosmetics.CapeResolver
import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticService
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType

internal object PolyPlusCapeSource : ManagedCapeSource {
    override val provider = CapeProvider.POLYPLUS
    override val tier = CapeTier.MANAGE

    override fun available(): Boolean = true

    override fun capeFor(target: CapeTarget): CapeLook {
        val texture = CosmeticAssetCache.getCapeTexture(target.id)
        if (texture != null) return CapeLook.Texture(texture)
        return if (CosmeticAssetCache.hasEngineCape(target.id)) CapeLook.Drawn else CapeLook.None
    }

    override fun owned(): List<OwnedCape> {
        val equippedGroup = CosmeticCatalog.localEquipped().cape?.let { CosmeticCatalog.getCosmeticDefinition(it)?.groupId }
        return CosmeticCatalog.ownedCosmeticIds()
            .mapNotNull(CosmeticCatalog::getCosmeticDefinition)
            .filter { it.type == CosmeticType.Cape }
            .map { OwnedCape(provider, it.id.toString(), it.name, it.groupId == equippedGroup, CosmeticAssetCache.getCapeResource(it.id)) }
    }

    override suspend fun equip(id: String): Result<Unit> {
        val cosmeticId = id.toIntOrNull() ?: return Result.failure(IllegalArgumentException("Unknown PolyPlus cape $id"))
        return CosmeticService.equip(cosmeticId).also { CapeResolver.invalidate() }
    }

    override suspend fun unequip(): Result<Unit> = CosmeticService.clearSlot(BodySlot.Cape).also { CapeResolver.invalidate() }
}
