package org.polyfrost.polyplus.client.gui.preview

import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.utils.runSuspendCatching

internal class LocalPreviewEquipment {
    private class Fit(
        val equipped: Map<BodySlot, Int>,
        val slim: Boolean,
        val version: Int,
        val installs: Int,
        val equipment: CosmeticEquipment,
    )

    private val requested = HashSet<Int>()
    private var requestedGeneration = 0
    private var fit: Fit? = null

    fun get(slim: Boolean): CosmeticEquipment {
        val equipped = CosmeticCatalog.localEquipped().equipped
        val version = CosmeticCatalog.version
        val installs = CosmeticAssetCache.installs
        fit?.let {
            if (it.equipped === equipped && it.slim == slim && it.version == version && it.installs == installs) return it.equipment
        }
        return build(equipped, slim).also { fit = Fit(equipped, slim, version, installs, it) }
    }

    fun clear() {
        requested.clear()
        fit = null
    }

    private fun build(equipped: Map<BodySlot, Int>, slim: Boolean): CosmeticEquipment {
        if (requestedGeneration != CosmeticAssetCache.generation) {
            requested.clear()
            requestedGeneration = CosmeticAssetCache.generation
        }
        val worn = CosmeticEquipment()
        for ((slot, id) in equipped) {
            val variant = CosmeticCatalog.wornVariant(id, slim)
            val cosmetic = CosmeticAssetCache.getWornCosmetic(id, variant)
            if (cosmetic == null && requested.add(variant)) {
                PolyPlusClient.SCOPE.launch {
                    runSuspendCatching { CosmeticAssetCache.ensureCosmeticLoaded(variant) }
                }
            }
            (cosmetic ?: CosmeticAssetCache.getAttachedCosmetic(id))?.let { worn.equip(it.copy(slot = slot)) }
        }
        return worn
    }
}
