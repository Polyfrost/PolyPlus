package org.polyfrost.polyplus.client.features

import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.apache.logging.log4j.LogManager

/** [ClientImport] in the running game: its folder, and OneConfig picking the new profiles up */
object ClientImportRuntime {
    private val LOGGER = LogManager.getLogger("PolyPlus/ClientImport")

    @Volatile
    private var cached: List<ClientImport.Handoff>? = null

    fun pending(): List<ClientImport.Handoff> = cached ?: runCatching {
        ClientImport.pending(FabricLoader.getInstance().gameDir)
    }.getOrDefault(emptyList()).also { cached = it }

    fun hasPending(): Boolean = pending().isNotEmpty()

    /**
     * Brings [chosen] in and opens the profile that comes first, so OneConfig reloads it and the
     * player's HUD shows from the next frame in game
     */
    fun bringIn(handoff: ClientImport.Handoff, chosen: Collection<String>): ClientImport.Result? {
        val result = runCatching { ClientImport.apply(FabricLoader.getInstance().gameDir, handoff, chosen) }
            .onFailure { LOGGER.error("Could not bring {}'s settings in", handoff.source, it) }
            .getOrNull()
        cached = null
        if (result != null) {
            runCatching {
                ConfigManager.openProfile(if (result.active == ClientImport.DEFAULT_PROFILE) "" else result.active)
            }.onFailure { LOGGER.warn("Could not open the imported profile {}", result.active, it) }
            LOGGER.info(
                "Brought {} settings profiles in from {}, {} opens first",
                result.profiles.size, handoff.source, result.active,
            )
        }
        return result
    }

    fun skip(handoff: ClientImport.Handoff) {
        runCatching { ClientImport.skip(handoff) }
        cached = null
    }
}
