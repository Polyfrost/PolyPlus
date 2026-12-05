package org.polyfrost.polyplus.client.cosmetics.capes

import net.minecraft.resources.Identifier
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.UUID

sealed interface CapeLook {
    data object None : CapeLook
    data object Below : CapeLook
    data object Vanilla : CapeLook
    data object Drawn : CapeLook
    data object Bare : CapeLook
    data class Texture(val id: Identifier, val raw: Boolean = false) : CapeLook
}

class CapeTarget {
    var id: UUID = NO_PLAYER
        internal set
    var name: String? = null
        internal set
    var local: Boolean = false
        internal set
    var below: CapeProvider? = null
        internal set
    var belowCape: Boolean = false
        internal set

    private companion object {
        val NO_PLAYER = UUID(0L, 0L)
    }
}

data class OwnedCape(
    val provider: CapeProvider,
    val id: String,
    val name: String,
    val equipped: Boolean,
    val texture: Identifier?,
)

interface CapeSource {
    val provider: CapeProvider
    val tier: CapeTier
    val id: String get() = provider.id
    val name: String get() = provider.displayName
    val editUrl: String? get() = null
    val editLabel: String? get() = null

    suspend fun openEditor(): String? {
        editUrl?.let { ClientPlatform.openUri(it) }
        return null
    }

    fun available(): Boolean

    fun capeFor(target: CapeTarget): CapeLook
}

interface ManagedCapeSource : CapeSource {
    fun owned(): List<OwnedCape>

    suspend fun equip(id: String): Result<Unit>

    suspend fun unequip(): Result<Unit>
}
