package org.polyfrost.polyplus.client.features

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.internal.MinecraftKeybindCodec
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

    /** For "Redo setup": every client's setup again, including ones already brought in or turned down */
    fun offeredAgain(): List<ClientImport.Handoff> = runCatching {
        ClientImport.offeredAgain(FabricLoader.getInstance().gameDir)
    }.getOrDefault(emptyList())

    @Volatile
    private var importedOptions: Set<String>? = null

    /**
     * Whether an import brought [key] into `options.txt`; PolyPlus's own defaults leave such an
     * option as the player had it in their old client
     */
    fun importedOption(key: String): Boolean = key in (
        importedOptions ?: runCatching { ClientImport.importedOptionKeys(FabricLoader.getInstance().gameDir) }
            .getOrDefault(emptySet())
            .also { importedOptions = it }
        )

    /**
     * Brings [chosen] in and opens the profile that comes first, so OneConfig reloads it and the
     * player's HUD shows from the next frame in game
     */
    fun bringIn(handoff: ClientImport.Handoff, chosen: Collection<String>): ClientImport.Result? {
        val result = runCatching { ClientImport.apply(FabricLoader.getInstance().gameDir, handoff, chosen, ::keyCode) }
            .onFailure { LOGGER.error("Could not bring {}'s settings in", handoff.source, it) }
            .getOrNull()
        cached = null
        importedOptions = null
        if (result != null) {
            // The game read options.txt at startup; take the imported values in before anything saves over them
            if (ClientImport.optionKeys(handoff).isNotEmpty()) {
                runCatching { Minecraft.getInstance().options.load() }
                    .onFailure { LOGGER.warn("Could not reload the imported game options", it) }
            }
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

    /** The running game's code for a key named the way OneConfig saves it */
    private fun keyCode(name: String): Int? = runCatching { MinecraftKeybindCodec().keyCode(name) }.getOrNull()

    fun skip(handoff: ClientImport.Handoff) {
        runCatching { ClientImport.skip(handoff) }
        cached = null
    }
}
