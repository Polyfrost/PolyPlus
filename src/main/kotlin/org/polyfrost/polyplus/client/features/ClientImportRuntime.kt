package org.polyfrost.polyplus.client.features

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
//? if <= 1.8.9
//import org.lwjgl.opengl.Display
import org.polyfrost.oneconfig.api.config.v1.CompatSnapshotStore
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.backend.Backend
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.privacy.PrivacyEnforcement
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.roundToInt
import org.polyfrost.oneconfig.api.ui.v1.keybind.internal.MinecraftKeybindCodec
import org.polyfrost.oneconfig.internal.ui.keybind.MinecraftKeybindProfiles
import org.apache.logging.log4j.LogManager
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** [ClientImport] in the running game: its folder, and OneConfig picking the new profiles up */
object ClientImportRuntime {
    private val LOGGER = LogManager.getLogger("PolyPlus/ClientImport")

    // A read-only marker must not trap the player in setup when the title screen reopens.
    private val deferredSkips = mutableSetOf<Path>()
    private var skipWarningPending = false

    fun pending(): List<ClientImport.Handoff> = forSetup(redo = false)

    fun hasPending(): Boolean = pending().isNotEmpty()

    // Recheck when setup opens. A previous title-screen probe may predate a skip or a new handoff.
    fun forSetup(redo: Boolean): List<ClientImport.Handoff> = runCatching {
        val requests = ClientImport.forSetup(FabricLoader.getInstance().gameDir, redo)
        if (redo) requests else requests.filterNot { it.file in deferredSkips }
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
        var hudsBefore = emptySet<String>()
        var opening = false
        var optionsBefore: String? = null
        val redoneFrom = if (OnboardingFeatures.redoing) openFolder() else null
        val result = runCatching {
            ClientImport.applyAfterSave(
                FabricLoader.getInstance().gameDir, handoff, chosen, ::keyCode,
                save = {
                    ConfigManager.active().saveAll()
                    // Opening a profile fails when the one being left can't be saved, so that is tried before anything changes
                    PrivacyEnforcement.keepingConsent { ConfigManager.openProfile(ConfigManager.activeProfile()) }
                    hudsBefore = savedHudIds()
                    optionsBefore = optionsFile().takeIf { it.exists() }?.readText()
                },
                open = {
                    opening = true
                    PrivacyEnforcement.keepingConsent { open(handoff, it, hudsBefore) }
                },
            )
        }.onFailure {
            LOGGER.error("Could not bring {}'s settings in", handoff.source, it)
            // The files are back as they were, and the game takes them in again
            if (opening) PrivacyEnforcement.keepingConsent {
                takeInWrittenFiles(emptySet())
                optionsBefore?.let(::putOptionsBack)
            }
        }.getOrNull()
        importedOptions = null
        if (result != null) PrivacyEnforcement.keepingConsent {
            if (redoneFrom != null && redoneFrom != openFolder()) OnboardingFeatures.resetForSetup(redoneFrom)
            keepOtherProfilesControls(handoff, result)
            takeInOptions(handoff, result)
            runCatching { takeInModSettings(handoff, result) }
                .onFailure { LOGGER.warn("Could not take {}'s mod settings in", handoff.source, it) }
            val hints = ClientImport.cardHints(handoff, result.active)
            hints.wavingCapes?.let(OnboardingFeatures::applyWaveyCapes)
            hints.skinLayers?.let(OnboardingFeatures::applySkinLayers)
            // Written now: setup can be closed, or its card not offered, before anything else would
            hints.fullbright?.let { on ->
                OnboardingFeatures.currentFullbright()?.let { OnboardingFeatures.applyFullbright(it.copy(enabled = on)) }
            }
            ClientImport.itemPhysics(handoff, result.profiles)?.let(OnboardingFeatures::applyItemPhysics)
            LOGGER.info(
                "Brought {} settings profiles in from {}, {} opens first",
                result.profiles.size, handoff.source, result.active,
            )
        }
        return result
    }

    private fun open(handoff: ClientImport.Handoff, result: ClientImport.Result, hudsBefore: Set<String>) {
        takeInWrittenFiles(hudsBefore)
        // Before the profile opens, which saves the mod's look over its file; afterwards the opened profile's
        // stored look would win over it
        importedBlockHighlight(handoff, result.profiles)?.let(::takeInBlockHighlight)
        // Opening a profile saves the one being left, its list of switched-off mods from memory too
        val left = handoff.profiles.firstOrNull { it.name in result.profiles && isOpen(it) }
        left?.let(::takeInModToggles)
        if (left != null && left.name != result.active) keepLeftProfilesControls(handoff, left.name)
        val before = ConfigManager.active()
        try {
            ConfigManager.openProfile(handoff.profiles.first { it.name == result.active }.let(::profileId))
        } catch (failure: Exception) {
            // Something listening can fail after the profile did open, which always makes a new manager
            if (ConfigManager.active() === before) throw failure
            LOGGER.warn("Opening the imported profile {} went wrong", result.active, failure)
        }
    }

    private fun optionsFile(): Path = FabricLoader.getInstance().gameDir.resolve(ClientImport.OPTIONS_FILE)

    /** The game may already use imported controls when an import is undone; saving also tells OneConfig the old ones */
    private fun putOptionsBack(text: String) {
        runCatching {
            optionsFile().writeText(text)
            Minecraft.getInstance().options.run {
                load()
                save()
            }
        }.onFailure { LOGGER.warn("Could not put the game options back", it) }
    }

    /** OneConfig's name for [profile]: on Windows an imported "PvP" goes into the "pvp" already there */
    private fun profileId(profile: ClientImport.Profile): String =
        if (profile.name == ClientImport.DEFAULT_PROFILE) ""
        else FabricLoader.getInstance().gameDir.resolve(profile.dir).toRealPath().fileName.toString()

    /**
     * The game read options.txt at startup, and OneConfig keeps controls per profile: the one left saves the keys in
     * use, the one opened puts its own back. So the imported values go in once it is open, and are kept as its own
     */
    private fun takeInOptions(handoff: ClientImport.Handoff, result: ClientImport.Result) {
        runCatching {
            if (!ClientImport.writeOptions(FabricLoader.getInstance().gameDir, handoff, result.profiles)) return
            val options = Minecraft.getInstance().options
            options.load()
            // 1.8.9 only reads the value; DefaultSettings turned the display's own off
            //? if <= 1.8.9
            //Display.setVSyncEnabled(options.vsync)
            options.save()
        }.onFailure { LOGGER.warn("Could not reload the imported game options", it) }
    }

    /** The open profile saves the keys in use when it is left, over its own that just came in, so those go into the game first */
    private fun keepLeftProfilesControls(handoff: ClientImport.Handoff, left: String) {
        runCatching {
            if (ClientImport.writeOptions(FabricLoader.getInstance().gameDir, handoff, listOf(left), keysOnly = true)) {
                Minecraft.getInstance().options.load()
            }
        }.onFailure { LOGGER.warn("Could not give {} its imported controls", left, it) }
    }

    /**
     * OneConfig remembers the controls of every profile opened since the game started, and puts those back over
     * the file when it opens again, so it is told the imported ones too
     */
    private fun keepOtherProfilesControls(handoff: ClientImport.Handoff, result: ClientImport.Result) {
        runCatching {
            val store = MinecraftKeybindProfiles::class.java.getDeclaredField("store").apply { isAccessible = true }
                .get(null) as CompatSnapshotStore
            for (profile in handoff.profiles) {
                if (profile.name !in result.profiles || profile.name == result.active) continue
                val id = profileId(profile)
                ClientImport.controls(handoff, profile).forEach { (key, value) ->
                    store.putValue(id, "controls", key, value)
                }
            }
        }.onFailure { LOGGER.warn("Could not give the other imported profiles their controls", it) }
    }

    /** By folder too: on Windows "pvp" and an imported "PvP" are the same profile */
    private fun isOpen(profile: ClientImport.Profile): Boolean = profile.name == openProfileName() || runCatching {
        Files.isSameFile(FabricLoader.getInstance().gameDir.resolve(profile.dir), ConfigManager.active().folder)
    }.getOrDefault(false)

    /** Whether an import chose 1.8.9's item physics, so its default leaves the switch alone in every profile */
    fun importedItemPhysics(): Boolean = ClientImport.importedItemPhysics(FabricLoader.getInstance().gameDir)

    /** The open profile's folder, from the game folder */
    private fun openFolder(): String? = runCatching {
        val gameDir = FabricLoader.getInstance().gameDir.toAbsolutePath().normalize()
        gameDir.relativize(ConfigManager.active().folder.toAbsolutePath().normalize()).toString()
    }.getOrNull()

    /** A setup that was closed between its import and its end, which a vanilla title screen would otherwise never reopen */
    fun leftHalfway(): Boolean =
        !PolyPlusConfig.onboardingCompleted && (PolyPlusConfig.onboardingRedo || interruptedHints() != null)

    /** What the cards start on when the setup that brought the settings in was closed before its end */
    fun interruptedHints(): ClientImport.CardHints? =
        if (PolyPlusConfig.onboardingCompleted) null
        else runCatching { ClientImport.appliedHints(FabricLoader.getInstance().gameDir, openProfileName()) }.getOrNull()

    /** The finished setup also counts for the other profiles that came in, so opening one doesn't ask it all again */
    fun shareSetup() {
        runCatching {
            val gameDir = FabricLoader.getInstance().gameDir
            // The answers are read from the files
            ConfigManager.active().saveAll()
            val redoneFrom = PolyPlusConfig.onboardingRedoneFrom.ifEmpty { null }?.let(gameDir::resolve)
            ClientImport.shareSetup(gameDir, ConfigManager.active().folder, redoneFrom)
        }.onFailure { LOGGER.warn("Could not mark the other imported profiles as set up", it) }
        if (PolyPlusConfig.onboardingRedoneFrom.isNotEmpty()) {
            PolyPlusConfig.onboardingRedoneFrom = ""
            PolyPlusConfig.save()
        }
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
        profile?.let(::takeInModToggles)
        val dirs = setOfNotNull("config", profile?.dir)
        for (op in handoff.sharedOps(result.profiles) + profile?.ops.orEmpty() + profile?.openingOps.orEmpty()) {
            if (op.text("op") != "mergeJson") continue
            val path = op.text("path") ?: continue
            if (path.substringBeforeLast('/', "") !in dirs) continue
            val id = path.substringAfterLast('/').substringBefore('.')
            // A mod that saves its own file also keeps its settings in memory, and saves them over what was written
            val tree = manager.trees().firstOrNull {
                it.id == id && it.getMetadata<Any>(Backend.UI_ONLY_METADATA) == true ||
                    it.id?.substringBefore('.') == id && it.getMetadata<Any>("custom_save") != null
            } ?: continue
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
            tree.getMetadata<Any>("custom_save")?.let { save ->
                runCatching { (save as Runnable).run() }.onFailure { LOGGER.warn("Could not save the imported {}", id, it) }
            }
        }
    }

    private fun openProfileName(): String? =
        runCatching { ConfigManager.activeProfile().ifEmpty { ClientImport.DEFAULT_PROFILE } }.getOrNull()

    /** OneConfig keeps which mods are off in memory, and writes that list back over what the import wrote */
    private fun takeInModToggles(profile: ClientImport.Profile) {
        for (op in profile.ops + profile.openingOps) {
            if (op.text("op") != "editLineSet" || op.text("path") != "${profile.dir}/disabled-mods") continue
            fun ids(key: String) = op.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { it.takeIf { it.isJsonPrimitive }?.asString }.orEmpty()
            ids("add").forEach { OnboardingFeatures.setImportedToggle(it, false) }
            ids("remove").forEach { OnboardingFeatures.setImportedToggle(it, true) }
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
        when (val held = setting.get()) {
            is Boolean -> if (value.isBoolean) setting.setAs(value.asBoolean)
            is Int -> if (value.isNumber) setting.setAs(value.asDouble.roundToInt())
            is Long -> if (value.isNumber) setting.setAs(value.asLong)
            is Float -> if (value.isNumber) setting.setAs(value.asFloat)
            is Double -> if (value.isNumber) setting.setAs(value.asDouble)
            is String -> if (value.isString) setting.setAs(value.asString)
            is Enum<*> -> held.javaClass.let { if (it.isEnum) it else it.superclass }.enumConstants
                .firstOrNull { (it as Enum<*>).name == value.asString }?.let(setting::setAs)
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
        runCatching { ClientImport.skip(handoff) }.onFailure {
            deferredSkips.add(handoff.file)
            LOGGER.warn("Could not save the decision to skip {}", handoff.source, it)
            skipWarningPending = true
        }
    }

    // A notification during setup covers the navigation buttons in small windows.
    fun reportDeferredSkips() {
        if (!skipWarningPending) return
        skipWarningPending = false
        runCatching { Notifications.error("Import", "Could not save a skipped import. Use Redo setup in the lobby to try again.") }
    }
}
