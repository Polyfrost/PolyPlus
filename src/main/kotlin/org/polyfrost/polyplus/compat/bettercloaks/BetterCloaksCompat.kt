package org.polyfrost.polyplus.compat.bettercloaks

import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.compat.ReflectiveHook
import java.util.UUID
//? if >= 1.21.11 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState
//?}

/** What PolyPlus can ask Better Cloaks. Names none of its classes, so it's safe to use when the mod is missing. */
internal object BetterCloaksCompat {
    interface Bridge {
        fun capeFor(playerId: UUID, name: String, hasMojangCape: Boolean): CapeLook

        fun openSettings()

        //? if >= 1.21.11 {
        fun dress(state: AvatarRenderState, playerId: UUID)
        //?}
    }

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/BetterCloaks"))

    @Volatile
    private var bridge: Bridge? = null

    fun connect(bridge: Bridge) {
        this.bridge = bridge
    }

    fun available(): Boolean = bridge != null && !hook.broken

    fun capeFor(playerId: UUID, name: String, hasMojangCape: Boolean): CapeLook =
        ask("Could not read a Better Cloaks cape", CapeLook.None) { it.capeFor(playerId, name, hasMojangCape) }

    fun openSettings() = ask("Could not open Better Cloaks' settings", Unit) { it.openSettings() }

    //? if >= 1.21.11 {

    /** Gives a player drawn from a hand-made [state] cloth. Call it once the skin and equipment are final. */
    fun dress(state: AvatarRenderState, playerId: UUID) =
        ask("Could not give a preview Better Cloaks' cloth", Unit) { it.dress(state, playerId) }
    //?}

    private inline fun <T> ask(failure: String, fallback: T, question: (Bridge) -> T): T {
        val bridge = bridge ?: return fallback
        if (hook.broken) return fallback
        return hook.attempt(failure, fallback) { question(bridge) }
    }
}
