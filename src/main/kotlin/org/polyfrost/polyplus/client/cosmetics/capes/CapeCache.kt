package org.polyfrost.polyplus.client.cosmetics.capes

import org.polyfrost.polyplus.client.cosmetics.CapeResolver
import org.polyfrost.polyplus.client.cosmetics.access.VanillaCapeLookup
import java.util.UUID

class CapeCache {
    private val target = CapeTarget()
    private var namespace: String? = null
    private var generation = -1
    private var computedAt = 0L

    @Volatile
    var look: CapeLook = CapeLook.Below
        private set

    @Volatile
    var winner: CapeProvider? = null
        private set

    @Volatile
    var resolved = false
        private set

    fun resolve(id: UUID, name: String?, belowNamespace: String?, vanilla: VanillaCapeLookup): CapeLook {
        val now = System.nanoTime()
        if (resolved && generation == CapeResolver.generation && now - computedAt < REFRESH_NANOS &&
            belowNamespace == namespace && id == target.id
        ) {
            return look
        }
        target.id = id
        target.name = name
        target.local = CapeResolver.isLocal(id)
        target.below = CapeResolver.providerOf(belowNamespace)
        target.belowCape = belowNamespace != null
        namespace = belowNamespace
        generation = CapeResolver.generation
        computedAt = now
        CapeResolver.decide(target, vanilla, this)
        resolved = true
        return look
    }

    internal fun settle(provider: CapeProvider?, result: CapeLook) {
        winner = provider
        look = result
    }

    private companion object {
        const val REFRESH_NANOS = 100_000_000L
    }
}
