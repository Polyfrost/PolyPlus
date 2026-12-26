package org.polyfrost.polyplus.client.cosmetics.capes

import org.polyfrost.polyplus.compat.bettercloaks.BetterCloaksCapeSource
import org.polyfrost.polyplus.compat.capes.WynntilsCapeSource

object CapeSources {
    private val sources: Array<CapeSource?> = arrayOfNulls<CapeSource>(CapeProvider.entries.size).also { table ->
        listOf(PolyPlusCapeSource, MojangCapeSource, BetterCloaksCapeSource, WynntilsCapeSource)
            .forEach { table[it.provider.ordinal] = it }
    }

    fun of(provider: CapeProvider): CapeSource? = sources[provider.ordinal]

    fun managed(provider: CapeProvider): ManagedCapeSource? = of(provider) as? ManagedCapeSource

    fun all(): List<CapeSource> = sources.filterNotNull()

    fun available(): List<CapeSource> = CapeOrder.order().mapNotNull { provider -> of(provider)?.takeIf { it.available() } }
}
