package org.polyfrost.polyplus.compat

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.createParentDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeText

object ModConfigDefaults {

    private val logger = LogManager.getLogger("PolyPlus/ModConfigDefaults")

    private const val APPLIED_FILE = "polyplus-mod-defaults.txt"

    private val EARLY_MODS = setOf("modernfix", "ferritecore")

    internal class Default(
        val modId: String,
        val file: String,
        val key: String,
        val value: Any,
        val newInstallsOnly: Boolean = false,
        val alwaysReapply: Boolean = false,
        /** Set for OneConfig mods, whose config is stored once per profile. */
        val perProfile: Boolean = false,
    ) {
        val id get() = "$file $key = ${render(value)}"
        val profilesId get() = "profiles/*/$id"
    }

    internal val DEFAULTS = listOf(
        Default("modernfix", "modernfix-mixins.properties", "mixin.perf.dynamic_entity_renderers", false, alwaysReapply = true),
        Default("modernfix", "modernfix-mixins.properties", "mixin.perf.dynamic_resources", false, alwaysReapply = true),
        Default("modernfix", "modernfix-mixins.properties", "mixin.perf.faster_item_rendering", true),
        Default("modernfix", "modernfix-mixins.properties", "mixin.feature.spam_thread_dump", false, alwaysReapply = true),
        Default("ferritecore", "ferritecore.mixin.properties", "useSmallThreadingDetector", true),
        Default("vmp", "vmp.properties", "show_async_loading_messages", false),
        Default("fastquit", "fastquit.toml", "showToasts", false),
        Default("dynamic_fps", "dynamic_fps.json", "states.unfocused.frame_rate_target", 10),
        Default("dynamic_fps", "dynamic_fps.json", "states.unfocused.volume_multipliers.master", 1.0),
        Default("dynamic_fps", "dynamic_fps.json", "states.invisible.run_garbage_collector", true),
        Default("dynamic_fps", "dynamic_fps.json", "states.invisible.volume_multipliers.master", 1.0),
        Default("citresewn", "citresewn.json", "broken_paths", true),
        Default("detailabreconst", "detailarmorbar.json", "toggleDurabilityNotifications", false),
        Default("simpleblockoverlay", "simpleblockoverlay.json", "disableOverlay", true, newInstallsOnly = true),
        Default("vignettetweaks", "vignettetweaks.json", "enabled", false, newInstallsOnly = true),
        Default("streamhider", "streamhider.json", "hideAddresses", false, perProfile = true),
        Default("streamhider", "streamhider.json", "maskAddressFields", false, perProfile = true),
        Default("streamhider", "streamhider.json", "hideIps", false, perProfile = true),
        Default("streamhider", "streamhider.json", "hideLobbyIds", false, perProfile = true),
        Default("streamhider", "streamhider.json", "hideDebugLocation", false, perProfile = true),
        Default("streamhider", "streamhider.json", "hideCoordinates", false, perProfile = true),
        Default("streamhider", "streamhider.json", "hidePaths", false, perProfile = true),
        Default("streamhider", "streamhider.json", "hidePasswords", false, perProfile = true),
    )

    internal const val STREAM_HIDER_DEFAULTS = """
        {"enabled":true,"activation":0,"notifyToggles":true,"hiddenText":"[hidden]","nameMode":0,"customName":"You",
        "toggleKey":{"class":"org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen","keyCodes":["key.keyboard.f10"]},
        "nicknames":"","detectNicknames":true,"ownSkin":0,"alts":"","altName":"Alt","hideOthers":false,
        "otherPrefix":"Player","hideOtherSkins":false,"hideAddresses":true,"maskAddressFields":true,"hideIps":true,
        "hideLobbyIds":true,"hideDebugLocation":true,"hideCoordinates":true,"hidePaths":true,
        "hidePrivateMessages":false,"hidePasswords":true,"hideGroupChat":false,"customRules":""}
    """

    private const val NOTICE_PREFIX = "notice pending: "

    fun applyEarly() = applyMatching { it.modId in EARLY_MODS }

    fun apply() {
        applyMatching { it.modId !in EARLY_MODS }
        val loader = FabricLoader.getInstance()
        applyToProfiles(loader.configDir, loader.gameDir.resolve("profiles"), loader::isModLoaded)
    }

    /** Runs [notify] with the profiles the player has not been told about yet, and forgets them if it succeeds. */
    fun announceChangedProfiles(notify: (List<String>) -> Unit) =
        announceChangedProfiles(FabricLoader.getInstance().configDir, notify)

    internal fun announceChangedProfiles(configDir: Path, notify: (List<String>) -> Unit) {
        val marker = configDir.resolve(APPLIED_FILE)
        val (notices, applied) = readApplied(marker).partition { it.startsWith(NOTICE_PREFIX) }
        if (notices.isEmpty()) return
        runCatching { notify(notices.map { it.removePrefix(NOTICE_PREFIX) }) }
            .onSuccess { writeApplied(marker, applied) }
            .onFailure { logger.warn("Could not announce the changed profiles", it) }
    }

    internal fun everyEarlyDefaultIsFlat() = DEFAULTS.none { it.modId in EARLY_MODS && it.file.endsWith(".json") }

    private fun applyMatching(select: (Default) -> Boolean) {
        val loader = FabricLoader.getInstance()
        val applied = readApplied(loader.configDir.resolve(APPLIED_FILE))
        val pending = DEFAULTS.filter {
            select(it) && unapplied(it, applied) && loader.isModLoaded(it.modId) && wanted(it, loader.configDir)
        }
        if (pending.isEmpty()) return

        val done = mutableListOf<String>()
        pending.groupBy(Default::file).forEach { (file, defaults) ->
            runCatching { merge(loader.configDir.resolve(file), defaults) }
                .onSuccess { changed ->
                    done += defaults.map(Default::id)
                    if (changed) logger.info("Applied {} default {} settings", defaults.size, file)
                }
                .onFailure { logger.warn("Could not apply the default {} settings", file, it) }
        }
        val fresh = done.filterNot { it in applied }
        if (fresh.isNotEmpty()) writeApplied(loader.configDir.resolve(APPLIED_FILE), applied + fresh)
    }

    internal fun applyToProfiles(configDir: Path, profilesDir: Path, isLoaded: (String) -> Boolean) {
        val marker = configDir.resolve(APPLIED_FILE)
        val applied = readApplied(marker)
        val pending = DEFAULTS.filter { it.perProfile && it.profilesId !in applied && isLoaded(it.modId) }
        if (pending.isEmpty()) return

        val announced = applied.toMutableSet()
        val changed =
            if (pending.any { playerTurnedBackOn(configDir.resolve(it.file), it) }) emptyList()
            else runCatching {
                mergeIntoProfiles(profilesDir, pending) {
                    // Saved before the profile is, so the player is told even if the game dies in between.
                    announced += NOTICE_PREFIX + it
                    saveApplied(marker, announced)
                }
            }.getOrElse { return logger.warn("Could not list the OneConfig profiles", it) }
        // Recorded even if a profile failed: running again would undo what the player has since changed in the others.
        writeApplied(marker, applied + pending.map(Default::profilesId) + changed.map { NOTICE_PREFIX + it })
    }

    internal fun mergeIntoProfiles(profilesDir: Path, defaults: List<Default>, beforeChange: (String) -> Unit = {}): List<String> {
        if (!profilesDir.isDirectory()) return emptyList()
        return profilesDir.listDirectoryEntries().filter { it.isDirectory() && !it.name.startsWith(".") }.filter { profile ->
            defaults.groupBy(Default::file).map { (file, group) ->
                val path = profile.resolve(file)
                runCatching {
                    val saved = path.exists()
                    if (saved && !isUntouched(path)) return@runCatching false
                    if (saved) beforeChange(profile.name)
                    merge(path, group) && saved
                }.onFailure { logger.warn("Could not apply the default {} settings to profile {}", file, profile.fileName, it) }
                    .getOrDefault(false)
            }.any { it }
        }.map { it.fileName.toString() }
    }

    private fun isUntouched(path: Path): Boolean {
        val saved = JsonParser.parseString(path.readText()).asJsonObject
        return JsonParser.parseString(STREAM_HIDER_DEFAULTS).asJsonObject.entrySet().all { (key, value) -> saved.get(key)?.equals(value) ?: true }
    }

    /** An unreadable file counts as turned back on, so hiding is never switched off by mistake. */
    internal fun playerTurnedBackOn(path: Path, default: Default): Boolean = runCatching {
        path.exists() && JsonParser.parseString(path.readText()).asJsonObject.get(default.key)?.equals(primitive(default.value)) == false
    }.getOrDefault(true)

    internal fun unapplied(default: Default, applied: Set<String>): Boolean =
        default.alwaysReapply || default.id !in applied

    internal fun wanted(default: Default, configDir: Path): Boolean =
        !default.newInstallsOnly || !configDir.resolve(default.file).exists()

    private fun merge(path: Path, defaults: List<Default>): Boolean {
        val text = if (path.exists()) path.readText() else ""
        val merged =
            if (path.fileName.toString().endsWith(".json")) mergeJson(text, defaults)
            else mergeFlat(text, defaults, toml = path.fileName.toString().endsWith(".toml"))
        if (merged == text) return false

        path.createParentDirectories()
        writeAtomically(path, merged)
        return true
    }

    private fun writeAtomically(path: Path, text: String) {
        val temp = path.resolveSibling("${path.fileName}.polyplus-tmp")
        try {
            temp.writeText(text)
            val _ = runCatching { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE) }
                .recoverCatching { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING) }
                .getOrThrow()
        } finally {
            val _ = runCatching { temp.deleteIfExists() }
        }
    }

    internal fun mergeFlat(text: String, defaults: List<Default>, toml: Boolean): String {
        val lines = text.lines().dropLastWhile(String::isBlank).toMutableList()
        defaults.forEach { default ->
            val pattern = Regex("""^(\s*)${Regex.escape(default.key)}\s*=.*$""")
            val index = lines.indexOfFirst(pattern::matches)
            val assignment = "${default.key} = ${render(default.value)}"
            if (index >= 0) lines[index] = pattern.matchEntire(lines[index])!!.groupValues[1] + assignment
            else lines.add(if (toml) firstTableHeader(lines) else lines.size, assignment)
        }
        return lines.joinToString("\n", postfix = "\n")
    }

    private val TABLE_HEADER = Regex("""^\[{1,2}[^\[\]]+]{1,2}\s*(#.*)?$""")

    private fun firstTableHeader(lines: List<String>): Int =
        lines.indexOfFirst { TABLE_HEADER.matches(it.trim()) }.takeIf { it >= 0 } ?: lines.size

    internal fun mergeJson(text: String, defaults: List<Default>): String {
        val root = if (text.isBlank()) JsonObject() else JsonParser.parseString(text).asJsonObject
        defaults.forEach { default ->
            val path = default.key.split('.')
            var node = root
            path.dropLast(1).forEach { name ->
                val existing = node.get(name)
                node = if (existing != null && existing.isJsonObject) existing.asJsonObject
                else JsonObject().also { node.add(name, it) }
            }
            node.add(path.last(), primitive(default.value))
        }
        return GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n"
    }

    internal fun render(value: Any): String = when (value) {
        is Boolean, is Number -> value.toString()
        else -> error("Cannot write a ${value.javaClass.simpleName} into a flat config")
    }

    private fun primitive(value: Any): JsonPrimitive = when (value) {
        is Boolean -> JsonPrimitive(value)
        is Number -> JsonPrimitive(value)
        else -> error("Cannot write a ${value.javaClass.simpleName} into a json config")
    }

    private fun readApplied(path: Path): Set<String> =
        if (!path.exists()) emptySet()
        else runCatching { path.readLines().filter(String::isNotBlank).toSet() }
            .onFailure { logger.warn("Could not read {}, the defaults may be reapplied", APPLIED_FILE, it) }
            .getOrDefault(emptySet())

    private fun writeApplied(path: Path, applied: Collection<String>) {
        runCatching { saveApplied(path, applied) }
            .onFailure { logger.warn("Could not write {}, the defaults may be reapplied", APPLIED_FILE, it) }
    }

    private fun saveApplied(path: Path, applied: Collection<String>) {
        path.createParentDirectories()
        writeAtomically(path, applied.joinToString("\n", postfix = "\n"))
    }

}
