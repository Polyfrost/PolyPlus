package org.polyfrost.polyplus.client.features

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.backend.Backend
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import kotlin.math.roundToInt
import org.polyfrost.oneconfig.api.ui.v1.keybind.internal.MinecraftKeybindCodec
import org.apache.logging.log4j.LogManager
import kotlin.io.path.exists
import kotlin.io.path.readText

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
        // Anything changed in game but not saved yet goes to disk first, so the import merges over it
        runCatching { ConfigManager.active().saveAll() }
            .onFailure { LOGGER.warn("Could not save the open profile before bringing {} in", handoff.source, it) }
        val hudsBefore = savedHudIds()
        val result = runCatching { ClientImport.apply(FabricLoader.getInstance().gameDir, handoff, chosen, ::keyCode) }
            .onFailure { LOGGER.error("Could not bring {}'s settings in", handoff.source, it) }
            .getOrNull()
        cached = null
        importedOptions = null
        if (result != null) {
            // The game read options.txt at startup; take the imported values in before anything saves over them
            if (ClientImport.optionKeys(handoff, result.profiles).isNotEmpty()) {
                runCatching { Minecraft.getInstance().options.load() }
                    .onFailure { LOGGER.warn("Could not reload the imported game options", it) }
            }
            takeInWrittenFiles(hudsBefore)
            // Before the profile opens, which saves the mod's look over its file; afterwards the opened profile's
            // stored look would win over it
            importedBlockHighlight(handoff, result.profiles)?.let(::takeInBlockHighlight)
            runCatching {
                ConfigManager.openProfile(if (result.active == ClientImport.DEFAULT_PROFILE) "" else result.active)
            }.onFailure { LOGGER.warn("Could not open the imported profile {}", result.active, it) }
            runCatching { takeInModSettings(handoff, result) }
                .onFailure { LOGGER.warn("Could not take {}'s mod settings in", handoff.source, it) }
            LOGGER.info(
                "Brought {} settings profiles in from {}, {} opens first",
                result.profiles.size, handoff.source, result.active,
            )
        }
        return result
    }

    /**
     * OneConfig saves the open profile from memory before opening a profile, even the same one, which would put
     * the old values back over what the import just wrote. The open profile's configs take the files in first,
     * and HUDs the import removed stop being saved
     */
    private fun takeInWrittenFiles(hudsBefore: Set<String>) {
        val manager = runCatching { ConfigManager.active() }.getOrNull() ?: return
        for (tree in manager.trees().toList()) {
            val id = tree.id ?: continue
            if (tree.getMetadata<Any>("custom_save") != null || tree.getMetadata<Any>(Backend.UI_ONLY_METADATA) == true) continue
            runCatching {
                val loaded = manager.load(id)
                if (loaded != null) {
                    loaded.get("reserved:overwritten")?.let(tree::put)
                    tree.overwrite(loaded, true)
                } else if (id in hudsBefore && !manager.folder.resolve(id).exists()) {
                    manager.unregister(id)
                }
            }.onFailure { LOGGER.warn("Could not take the imported {} in", id, it) }
        }
    }

    /** The open profile's HUDs that have a file, so only ones the import removes are let go of */
    private fun savedHudIds(): Set<String> = runCatching {
        val manager = ConfigManager.active()
        manager.trees().mapNotNullTo(HashSet()) { tree ->
            tree.id?.takeIf { it.startsWith("huds/") && manager.folder.resolve(it).exists() }
        }
    }.getOrDefault(emptySet())

    private fun JsonObject.text(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString

    /**
     * OneConfig keeps mods outside it per profile, and puts the open profile's values back over their files whenever
     * it opens. What the import wrote into such a mod's file goes through the mod's settings instead, as if changed
     * in its menu, so the mod takes it in now and the profile keeps it
     */
    private fun takeInModSettings(handoff: ClientImport.Handoff, result: ClientImport.Result) {
        val manager = runCatching { ConfigManager.active() }.getOrNull() ?: return
        val profile = handoff.profiles.firstOrNull { it.name == result.active }
        val dirs = setOfNotNull("config", profile?.dir)
        for (op in handoff.sharedOps(result.profiles) + profile?.ops.orEmpty() + profile?.openingOps.orEmpty()) {
            if (op.text("op") == "editLineSet" && op.text("path") == "${profile?.dir ?: "config"}/disabled-mods") {
                // OneConfig keeps which mods are off in memory and writes that list back when the profile opens
                fun ids(key: String) = op.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { it.isJsonPrimitive }?.asString }.orEmpty()
                ids("add").forEach { OnboardingFeatures.setModToggle(it, false) }
                ids("remove").forEach { OnboardingFeatures.setModToggle(it, true) }
                continue
            }
            if (op.text("op") != "mergeJson") continue
            val path = op.text("path") ?: continue
            if (path.substringBeforeLast('/', "") !in dirs) continue
            val id = path.substringAfterLast('/').substringBefore('.')
            val tree = manager.trees().firstOrNull { it.id == id && it.getMetadata<Any>(Backend.UI_ONLY_METADATA) == true } ?: continue
            val settings = LinkedHashMap<String, Property<*>>().also { collectSettings(tree, "", it) }
            val values = op.get("value")?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            for ((key, value) in values.entrySet()) {
                if (!value.isJsonPrimitive) continue
                // Only a switch may go to a setting whose name merely starts with the key
                val setting = ClientImport.settingFor(key, settings.keys, value.asJsonPrimitive.isBoolean)?.let(settings::get)
                if (setting == null) {
                    LOGGER.warn("{} has no setting for the imported {}; it may not keep it", id, key)
                    continue
                }
                runCatching { setTo(setting, value.asJsonPrimitive) }
                    .onFailure { LOGGER.warn("Could not set {}'s {} from the import", id, key, it) }
            }
        }
    }

    private fun collectSettings(tree: Tree, prefix: String, into: MutableMap<String, Property<*>>) {
        tree.onAll { key, node ->
            when (node) {
                is Property<*> -> into["$prefix$key"] = node
                is Tree -> collectSettings(node, "$prefix$key/", into)
            }
        }
    }

    /** Sets [setting] to [value] in the type it already holds; one of another kind is left as it is */
    private fun setTo(setting: Property<*>, value: JsonPrimitive) {
        when (setting.get()) {
            is Boolean -> if (value.isBoolean) setting.setAs(value.asBoolean)
            is Int -> if (value.isNumber) setting.setAs(value.asDouble.roundToInt())
            is Long -> if (value.isNumber) setting.setAs(value.asLong)
            is Float -> if (value.isNumber) setting.setAs(value.asFloat)
            is Double -> if (value.isNumber) setting.setAs(value.asDouble)
            is String -> if (value.isString) setting.setAs(value.asString)
        }
    }

    /** The block highlight look the import wrote, if it wrote one */
    private fun importedBlockHighlight(handoff: ClientImport.Handoff, chosen: Collection<String>): String? {
        if (!BlockHighlightPresets.available || !ClientImport.writes(handoff, chosen, "config/$BLOCK_HIGHLIGHT_FILE")) return null
        return runCatching { FabricLoader.getInstance().configDir.resolve(BLOCK_HIGHLIGHT_FILE).readText() }.getOrNull()
    }

    /** Custom Block Highlight keeps its look in memory and saves it over its file, so it takes an imported look in now */
    private fun takeInBlockHighlight(json: String) {
        runCatching { BlockHighlightPresets.applyJson(json) }
            .onFailure { LOGGER.warn("Could not take the imported block highlight in", it) }
    }

    private const val BLOCK_HIGHLIGHT_FILE = "custom-block-highlight.json"

    /** The running game's code for a key named the way OneConfig saves it */
    private fun keyCode(name: String): Int? = runCatching { MinecraftKeybindCodec().keyCode(name) }.getOrNull()

    fun skip(handoff: ClientImport.Handoff) {
        runCatching { ClientImport.skip(handoff) }
        cached = null
    }
}
