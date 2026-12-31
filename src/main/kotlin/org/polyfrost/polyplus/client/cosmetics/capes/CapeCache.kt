package org.polyfrost.polyplus.client.cosmetics.capes

import org.polyfrost.polyplus.client.cosmetics.CapeResolver
import org.polyfrost.polyplus.client.cosmetics.access.VanillaCapeLookup
import java.util.UUID

class CapeCache {
    private val target = CapeTarget()
    private var namespace: String? = null
    private var generation = -1

    @Volatile
    var look: CapeLook = CapeLook.Below
        private set

    @Volatile
    var winner: CapeProvider? = null
        private set

    @Volatile
    var resolved = false
        private set

    /** Whether the cape showing was put there by a mod PolyPlus doesn't know. */
    val fromAnotherMod: Boolean get() = winner == null && look === CapeLook.Below && namespace != null

    fun resolve(id: UUID, name: String?, belowNamespace: String?, vanilla: VanillaCapeLookup): CapeLook {
        if (resolved && !live() && generation == CapeResolver.generation && belowNamespace == namespace && id == target.id) return look
        target.id = id
        target.name = name
        target.local = CapeResolver.isLocal(id)
        target.below = CapeResolver.providerOf(belowNamespace)
        target.belowCape = belowNamespace != null
        namespace = belowNamespace
        generation = CapeResolver.generation
        CapeResolver.decide(target, vanilla, this)
        resolved = true
        return look
    }

    // Better Cloaks animates its capes by switching textures, and can release one at any time.
    private fun live(): Boolean = winner == CapeProvider.BETTER_CLOAKS && look is CapeLook.Texture

    internal fun settle(provider: CapeProvider?, result: CapeLook) {
        winner = provider
        look = result
    }
}
