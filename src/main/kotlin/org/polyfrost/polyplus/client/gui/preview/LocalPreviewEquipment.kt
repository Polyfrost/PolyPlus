package org.polyfrost.polyplus.client.gui.preview

import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment
import org.polyfrost.polyplus.client.cosmetics.runtime.AttachedCosmetic
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.utils.runSuspendCatching

internal class LocalPreviewEquipment {
    private class Fit(val equipped: Map<BodySlot, Int>, val slim: Boolean, val version: Int) {
        val variants = equipped.mapValues { (_, id) -> CosmeticCatalog.wornVariant(id, slim) }
    }

    private val requested = HashSet<Int>()
    private var fit: Fit? = null
    private var loaded: List<AttachedCosmetic?> = emptyList()
    private var equipment: CosmeticEquipment? = null

    fun get(slim: Boolean): CosmeticEquipment {
        val fit = fitTo(slim)
        val attached = fit.variants.values.map(CosmeticAssetCache::getAttachedCosmetic)
        equipment?.let { if (attached == loaded) return it }

        val worn = CosmeticEquipment()
        for ((slot, variant) in fit.variants) {
            val cosmetic = CosmeticAssetCache.getWornCosmetic(fit.equipped.getValue(slot), variant)
            if (cosmetic != null) {
                worn.equip(cosmetic.copy(slot = slot))
            } else if (requested.add(variant)) {
                PolyPlusClient.SCOPE.launch {
                    runSuspendCatching { CosmeticAssetCache.ensureCosmeticLoaded(variant) }
                }
            }
        }
        loaded = attached
        equipment = worn
        return worn
    }

    fun clear() {
        requested.clear()
        fit = null
        loaded = emptyList()
        equipment = null
    }

    private fun fitTo(slim: Boolean): Fit {
        val equipped = CosmeticCatalog.localEquipped().equipped
        val version = CosmeticCatalog.version
        fit?.let { if (it.equipped == equipped && it.slim == slim && it.version == version) return it }
        equipment = null
        return Fit(equipped, slim, version).also { fit = it }
    }
}
