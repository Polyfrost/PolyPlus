package org.polyfrost.polyplus.client.features

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.TreeSet
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * Settings another client's players had, handed over by the OneClient launcher when it
 * imported their profiles: `<game dir>/oneclient/client-import/<source>.json`.
 *
 * The launcher reads and converts the client's HUD and mod settings but leaves them to the
 * game, so the player sees them come in. Each file names the client's settings profiles, a
 * picture of each profile's HUD, and every file change bringing it in makes. Carrying those
 * out turns each profile into a OneConfig profile of the same name; the file is then renamed
 * to `<source>.applied.json`, or `<source>.skipped.json` when the player says no, so it is
 * offered once.
 */
object ClientImport {
    const val FORMAT = 2
    // AutoText's MacroCodec rejects the entire payload above either limit
    private const val MAX_AUTO_TEXT_MACROS = 100
    private const val MAX_AUTO_TEXT_LENGTH = 1024
    const val DIR = "oneclient/client-import"
    const val DEFAULT_PROFILE = "Default"
    const val OPTIONS_FILE = "options.txt"
    private const val KEPT_OPTIONS_FILE = "kept-options.txt"
    private const val KEY_OPTION = "key_"
    private const val CONTROLS_FILE = "minecraft-keybinds.json"
    private const val SETUP_FILE = "polyplus.json"
    /** What setup asks outside [SETUP_FILE]; the rest of these files is the player's own */
    private val SCREEN_ANSWERS = mapOf(
        "polyplus-screens.json" to setOf("customSettings", "customWorlds", "customConnecting", "customRealms", "onboardingAsked"),
        "polyplus-pause.json" to setOf("pauseScreenStyle"),
        "polyplus-mainmenu.json" to setOf("mainMenu"),
        "polyplus-lobby.json" to setOf("lobbyMusic", "lobbyMusicMuted", "lobbyMusicVolume", "lobbyMusicVolumeInherited"),
        "themes.json" to setOf("activeTheme", "uiScale", "polyfrostedRenameApplied"),
        "oneconfig.json" to setOf(
            "hudFirst", "enableUISounds", "enableUIMenuSounds", "enableUIClickSounds", "enableUISliderSounds",
            "enableHudEditorSounds", "uiSoundVolume", "enableUIAmbience", "enableUIMusicDucking", "uiAmbienceVolume",
        ),
    )
    private val SETUP_FLAG = Regex("onboarding\\w*(Completed|Applied|Settled)")

    /**
     * One HUD element as a box on the screen, every number a fraction of it. [hud] is the
     * OneClient HUD it becomes; one of another size grows away from the point [ax], [ay] (as
     * fractions of the box) that its position holds to. [scale] is its size against the HUD's own
     */
    data class HudBox(
        val kind: String,
        val label: String,
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val hud: String? = null,
        val ax: Float = 0f,
        val ay: Float = 0f,
        val scale: Float = 1f,
    )

    class Profile(
        /** The OneConfig profile name; [DEFAULT_PROFILE] is `config/` */
        val name: String,
        /** What the player called it in the other client */
        val sourceName: String,
        val dir: String,
        val isDefault: Boolean,
        val preview: List<HudBox>,
        val ops: List<JsonObject>,
        val openingOps: List<JsonObject>,
    ) {
        /** The settings the profile gives the HUD of class [hudClass], as its file holds them */
        fun hudSettings(hudClass: String): JsonObject? = ops.firstOrNull { op ->
            (op.string("op") == "writeJson" || op.string("op") == "mergeJson") &&
                op.obj("value")?.string("hudClass") == hudClass
        }?.obj("value")

        /** The crosshair the profile draws in place of the game's, as an image with a pixel for each GUI pixel */
        val crosshair: ByteArray? by lazy {
            val values = ops.filter { it.string("op") == "mergeJson" && it.string("path") == "$dir/polycrosshair.json" }.mapNotNull { it.obj("value") }
            val image = values.firstNotNullOfOrNull { it.string("normal_image") }
            image?.takeIf { values.any { it.bool("enabled") } }?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
        }
    }

    class Handoff(
        val file: Path,
        val source: String,
        val sourceId: String,
        /** The profile that opened first in the other client */
        val active: String,
        val profiles: List<Profile>,
        val global: List<JsonObject>,
        val unmatched: List<String>,
        /** The last selection saved in an applied handoff. Older ones have no record of it. */
        val appliedProfiles: List<String>?,
    ) {
        /** The profile that opens first when only [chosen] come in */
        fun opensFirst(chosen: Collection<String>): String? =
            active.takeIf { it in chosen } ?: profiles.firstOrNull { it.name in chosen }?.name

        internal fun sharedOps(chosen: Collection<String>): List<JsonObject> {
            val skippedDirs = profiles.filter { it.name !in chosen }.map { "${it.dir}/" }
            // Older handoffs can put profile files in the shared list.
            return global.filter { op ->
                val path = op.string("path") ?: op.string("dir") ?: ""
                skippedDirs.none { path.startsWith(it) }
            }
        }

        internal fun opsFor(chosen: Collection<String>): List<JsonObject> {
            val opened = opensFirst(chosen) ?: return emptyList()
            val picked = profiles.filter { it.name in chosen }
            return sharedOps(chosen) + picked.flatMap { it.ops } + picked.firstOrNull { it.name == opened }?.openingOps.orEmpty()
        }
    }

    class Result(val profiles: List<String>, val active: String, val backup: Path?)

    /** Only explicit Redo can replay history. First run and new questions need a live launcher request. */
    internal fun forSetup(gameDir: Path, redo: Boolean): List<Handoff> =
        if (redo) offeredAgain(gameDir) else pending(gameDir)

    /** Handoffs still waiting in [gameDir], oldest first */
    fun pending(gameDir: Path): List<Handoff> {
        val dir = gameDir.resolve(DIR)
        if (!dir.isDirectory()) return emptyList()
        return runCatching { dir.listDirectoryEntries("*.json") }.getOrDefault(emptyList())
            .filter { it.name.count { c -> c == '.' } == 1 }
            .sortedBy { runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrDefault(0L) }
            .mapNotNull(::read)
    }

    /** A handoff, or `null` for a file this version cannot read */
    fun read(file: Path): Handoff? = runCatching {
        val root = JsonParser.parseString(file.readText()).asJsonObject
        if (root.int("format") !in 1..FORMAT) return null
        val profiles = root.array("profiles").mapNotNull { element ->
            val p = element.asJsonObject
            Profile(
                name = p.string("name") ?: return@mapNotNull null,
                sourceName = p.string("sourceName") ?: p.string("name")!!,
                dir = p.string("dir") ?: return@mapNotNull null,
                isDefault = p.bool("isDefault"),
                preview = p.array("preview").mapNotNull { box ->
                    val b = box.asJsonObject
                    HudBox(
                        b.string("kind") ?: "",
                        b.string("label") ?: "",
                        b.float("x"), b.float("y"), b.float("w"), b.float("h"),
                        hud = b.string("hud"),
                        ax = b.float("ax"),
                        ay = b.float("ay"),
                        scale = b.float("scale").takeIf { it > 0f } ?: 1f,
                    )
                },
                ops = p.array("ops").filter { it.isJsonObject }.map { it.asJsonObject },
                openingOps = p.array("openingOps").filter { it.isJsonObject }.map { it.asJsonObject },
            )
        }
        if (profiles.isEmpty() || profiles.distinctBy { it.name.lowercase() }.size != profiles.size) return null
        Handoff(
            file = file,
            source = root.string("source") ?: "your client",
            sourceId = root.string("sourceId") ?: file.name.removeSuffix(".json"),
            active = root.string("active") ?: profiles.first().name,
            profiles = profiles,
            global = root.array(if (root.has("sharedGlobal")) "sharedGlobal" else "global").filter { it.isJsonObject }.map { it.asJsonObject },
            unmatched = root.array("unmatched").mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString },
            appliedProfiles = root.strings("appliedProfiles").takeIf { root.get("appliedProfiles")?.isJsonArray == true },
        )
    }.getOrNull()

    /**
     * Writes the [chosen] profiles of [handoff] into [gameDir], copying every file it changes
     * to `oneconfig/backup/client-import-<time>/` first, and marks the handoff done. Changes
     * outside OneConfig come along with the profile that opens first. [keyCode] turns a key's
     * name (`key.keyboard.l`) into the running game's code for it
     */
    fun apply(gameDir: Path, handoff: Handoff, chosen: Collection<String>, keyCode: (String) -> Int? = { null }): Result =
        applyAfterSave(gameDir, handoff, chosen, keyCode, save = {}, open = {})

    /** [apply], with [open] taking the written files into the game; if it fails, the import is undone as a whole */
    internal fun applyAfterSave(
        gameDir: Path,
        handoff: Handoff,
        chosen: Collection<String>,
        keyCode: (String) -> Int?,
        save: () -> Unit,
        open: (Result) -> Unit,
    ): Result {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val files = FileOps(gameDir, gameDir.resolve("oneconfig/backup/client-import-$stamp-${java.util.UUID.randomUUID()}"), keyCode)
        val picked = handoff.profiles.filter { it.name in chosen }
        val active = handoff.opensFirst(chosen)
        val ops = handoff.opsFor(chosen) + picked.filter { it.name != active }.mapNotNull { controlsOp(handoff, it) }
        requireInside(gameDir, handoff.file)
        require(picked.isNotEmpty()) { "No matching profile selected" }
        marker(handoff, "applied")
        files.validate(ops)
        save()
        val pickedNames = picked.map { it.name }
        var unmark = {}
        try {
            // Files the running game rewrites once the profile opens: its own controls, the shared ones,
            // and the settings mods keep themselves
            picked.firstOrNull { it.name == active }?.let { opening ->
                listOf(CONTROLS_FILE, "compat-snapshots.json", "bettergamma.json").forEach { files.keep("${opening.dir}/$it") }
            }
            files.keep("config/$CONTROLS_FILE")
            ops.forEach(files::run)
            unmark = mark(handoff, "applied", pickedNames)
            return Result(pickedNames, active ?: DEFAULT_PROFILE, files.backup.takeIf { files.backedUp }).also(open)
        } catch (failure: Exception) {
            files.rollback(failure)
            runCatching(unmark).onFailure(failure::addSuppressed)
            throw failure
        }
    }

    /** The controls [handoff] gives [profile], by the game's name for each */
    fun controls(handoff: Handoff, profile: Profile): Map<String, String> =
        optionOps(handoff, listOf(profile.name)).flatMap { it.pairs() }
            .filter { it.first.startsWith(KEY_OPTION) }.associate { it.first.removePrefix(KEY_OPTION) to it.second }

    /** The `options.txt` keys [handoff] sets, which the game's own defaults then leave alone */
    fun optionKeys(
        handoff: Handoff,
        chosen: Collection<String> = handoff.appliedProfiles ?: handoff.profiles.map { it.name },
    ): Set<String> = optionOps(handoff, chosen).flatMapTo(TreeSet()) { op -> op.pairs().map { it.first } }

    private fun optionOps(handoff: Handoff, chosen: Collection<String>): List<JsonObject> =
        handoff.opsFor(chosen).filter { it.string("op") == "setLines" && it.string("path") == OPTIONS_FILE }

    /** Puts the imported lines of `options.txt` in again, over anything the game has saved since; false without any */
    fun writeOptions(gameDir: Path, handoff: Handoff, chosen: Collection<String>, keysOnly: Boolean = false): Boolean {
        val lines = optionOps(handoff, chosen).map { op ->
            (op.string("sep") ?: ":") to op.pairs().filter { !keysOnly || it.first.startsWith(KEY_OPTION) }
        }.filter { it.second.isNotEmpty() }
        if (lines.isEmpty()) return false
        val path = gameDir.resolve(OPTIONS_FILE)
        val text = if (path.exists()) path.readText() else ""
        val updated = lines.fold(text) { done, (sep, pairs) -> setLines(done, sep, pairs) }
        if (updated != text) replaceText(path, updated)
        return true
    }

    /**
     * Gives [profile] the controls it had in the other client, where OneConfig keeps each profile's own;
     * `options.txt` holds only the open one's
     */
    private fun controlsOp(handoff: Handoff, profile: Profile): JsonObject? {
        val keys = controls(handoff, profile).ifEmpty { return null }
        val controls = JsonObject().apply { keys.forEach(::addProperty) }
        return JsonObject().apply {
            addProperty("op", "mergeJson")
            addProperty("path", "${profile.dir}/$CONTROLS_FILE")
            add("value", JsonObject().apply { add("controls", controls) })
        }
    }

    private fun JsonObject.pairs(): List<Pair<String, String>> = array("pairs").mapNotNull { pair ->
        val list = pair.takeIf { it.isJsonArray }?.asJsonArray ?: return@mapNotNull null
        if (list.size() < 2) null else list[0].asString to list[1].asString
    }

    /** What a handoff says the setup cards should start on; null leaves a card on OneClient's own */
    class CardHints(
        val toggleSprint: Boolean? = null,
        val fullbright: Boolean? = null,
        val wavingCapes: Boolean? = null,
        val skinLayers: Boolean? = null,
        /** Whether it brought a main menu of its own */
        val mainMenu: Boolean = false,
    )

    /** The setup cards' starting answers from [handoff], for the profile [opened] that comes up first */
    fun cardHints(handoff: Handoff, opened: String): CardHints {
        val profile = handoff.profiles.firstOrNull { it.name == opened } ?: return CardHints()
        val ops = handoff.global + profile.ops + profile.openingOps
        fun merged(file: String, key: String): Boolean? = ops.lastOrNull { key in it.mergedKeys("${profile.dir}/$file") }
            ?.obj("value")?.get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean
        return CardHints(
            merged("polyplus.json", "onboardingToggleSprint"),
            merged("fullbright.json", "enable"),
            merged("polyplus.json", "onboardingWaveyCapes"),
            merged("polyplus.json", "onboardingSkinLayers"),
            ops.any { "mainMenu" in it.mergedKeys("${profile.dir}/polyplus-mainmenu.json") },
        )
    }

    /** The settings this change puts into the file at [path] */
    private fun JsonObject.mergedKeys(path: String): Set<String> =
        if (string("op") == "mergeJson" && string("path") == path) obj("value")?.keySet().orEmpty() else emptySet()

    /** [cardHints] of the import brought in last, when [open] is the profile it opened */
    fun appliedHints(gameDir: Path, open: String?): CardHints? {
        val dir = gameDir.resolve(DIR)
        if (!dir.isDirectory()) return null
        val handoff = dir.listDirectoryEntries("*.applied.json")
            .maxByOrNull { Files.getLastModifiedTime(it).toMillis() }?.let(::read) ?: return null
        val opened = handoff.opensFirst(handoff.appliedProfiles ?: return null)
        return if (opened != null && opened.equals(open, ignoreCase = true)) cardHints(handoff, opened) else null
    }

    /** Whether a handoff brought in to [gameDir] chose 1.8.9's item physics, which every profile there shares */
    fun importedItemPhysics(gameDir: Path): Boolean = runCatching {
        gameDir.resolve(DIR).listDirectoryEntries("*.applied.json").mapNotNull(::read)
            .any { itemPhysics(it, it.appliedProfiles.orEmpty()) != null }
    }.getOrDefault(false)

    /** 1.8.9's ItemPhysicLite switch, which it keeps in memory and saves over what an import wrote */
    fun itemPhysics(handoff: Handoff, chosen: Collection<String>): Boolean? =
        handoff.opsFor(chosen).lastOrNull { it.string("op") == "mergeJson" && it.string("path") == "config/oitemphysic.json" }
            ?.obj("value")?.obj("options")?.obj("ItemPhysicConfig")?.get("Toggle mod")
            ?.takeIf { it.isJsonPrimitive }?.asBoolean

    /**
     * Which of a mod's settings, by their paths in its OneConfig settings tree, stands for [fileKey] in the mod's own
     * file: the one named the same, or else, for a switch ([prefixOk]), the only one whose name starts with it
     */
    fun settingFor(fileKey: String, settingPaths: Collection<String>, prefixOk: Boolean = true): String? {
        val wanted = fileKey.lowercase().filter(Char::isLetterOrDigit)
        if (wanted.isEmpty()) return null
        val named = settingPaths.associateWith(::settingName)
        named.entries.singleOrNull { it.value == wanted }?.let { return it.key }
        if (!prefixOk || wanted.length < MIN_PREFIX_MATCH) return null
        return named.entries.singleOrNull { it.value.startsWith(wanted) }?.key
    }

    /** `general/text.autoconfig.mod.option.showThing` and `path:showthing` both name `showthing` */
    private fun settingName(path: String): String =
        path.substringAfterLast('/').removePrefix("path:").split('.').lastOrNull { it != "name" && it.isNotEmpty() }
            .orEmpty().lowercase().filter(Char::isLetterOrDigit)

    private const val MIN_PREFIX_MATCH = 8

    /** Whether bringing in [chosen] changes the file at [path], relative to the game folder */
    fun writes(handoff: Handoff, chosen: Collection<String>, path: String): Boolean =
        handoff.opsFor(chosen).any { it.string("path") == path }

    /** The `options.txt` keys every handoff already brought in to [gameDir] set, or that came with a copied file */
    fun importedOptionKeys(gameDir: Path): Set<String> {
        val dir = gameDir.resolve(DIR)
        if (!dir.isDirectory()) return emptySet()
        val keys = runCatching { dir.listDirectoryEntries("*.applied.json") }.getOrDefault(emptyList())
            .mapNotNull(::read)
            .flatMapTo(TreeSet()) { optionKeys(it) }
        runCatching { dir.resolve(KEPT_OPTIONS_FILE).readText().lines().filterTo(keys) { it.isNotBlank() } }
        return keys
    }

    /**
     * OneConfig keeps PolyPlus's setup answers per profile. Once [active]'s setup is done, the other profiles that
     * came in take its answers, and [redone], where the redo began, is only marked as done again. What an import
     * wrote for a profile, its screens or the mods themselves, stays, so every mod question counts as settled
     */
    fun shareSetup(gameDir: Path, active: Path, redone: Path?) {
        val from = active.toAbsolutePath().normalize()
        fun other(dir: Path) = dir.toAbsolutePath().normalize().takeIf { it != from && it.isDirectory() }
        val answers = JsonParser.parseString(from.resolve(SETUP_FILE).readText()).asJsonObject
        if (!answers.bool("onboardingCompleted")) return
        redone?.let(::other)?.let { finishSetup(gameDir, it, answers, emptySet()) }
        for ((profileDir, ops) in appliedOps(gameDir)) {
            val dir = other(gameDir.resolve(profileDir))?.takeUnless(::setUp) ?: continue
            for ((name, asked) in SCREEN_ANSWERS) {
                val screens = from.resolve(name).takeIf { it.isRegularFile() } ?: continue
                val shared = JsonParser.parseString(screens.readText()).asJsonObject
                val brought = ops.flatMapTo(HashSet()) { it.mergedKeys("$profileDir/$name") }
                shared.keySet().filter { it !in asked || it in brought }.forEach(shared::remove)
                patch(gameDir, dir.resolve(name)) { merge(it, shared) }
            }
            // Last, so a profile whose screens failed to copy is still asked
            finishSetup(gameDir, dir, answers, setOf("watermarkAsked", "watermarkEnabled", "hudFirstAsked", "adaptiveBlurApplied", "brandedStartup"))
        }
    }

    /** Whether the profile in [dir] has finished setup */
    fun setUp(dir: Path): Boolean =
        runCatching { readObject(dir.resolve(SETUP_FILE))?.bool("onboardingCompleted") }.getOrNull() == true

    private fun finishSetup(gameDir: Path, dir: Path, answers: JsonObject, shared: Set<String>) {
        patch(gameDir, dir.resolve(SETUP_FILE)) { setup ->
            answers.keySet().filter(SETUP_FLAG::matches).forEach { setup.addProperty(it, true) }
            (shared + listOf("onboardingModSettingsVersion", "onboardingAnsweredCards"))
                .forEach { key -> answers.get(key)?.let { setup.add(key, it.deepCopy()) } }
            if (setup.get("onboardingMotionBlurMode")?.asInt ?: OnboardingFeatures.MOTION_BLUR_UNSET == OnboardingFeatures.MOTION_BLUR_UNSET) {
                setup.addProperty("onboardingMotionBlurMode", OnboardingFeatures.MOTION_BLUR_KEEP)
            }
        }
    }

    /** Every profile folder that came in, with the changes that went into it */
    private fun appliedOps(gameDir: Path): Map<String, List<JsonObject>> {
        val dir = gameDir.resolve(DIR)
        if (!dir.isDirectory()) return emptyMap()
        return dir.listDirectoryEntries("*.applied.json").mapNotNull(::read).flatMap { handoff ->
            val applied = handoff.appliedProfiles ?: emptyList()
            val ops = handoff.opsFor(applied)
            handoff.profiles.filter { it.name in applied }.map { it.dir to ops }
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.flatten() }
    }

    private fun readObject(path: Path): JsonObject? =
        if (Files.notExists(path)) null else path.readText().ifBlank { null }?.let { JsonParser.parseString(it).asJsonObject }

    private fun patch(gameDir: Path, path: Path, change: (JsonObject) -> Unit) {
        requireInside(gameDir.toAbsolutePath(), path)
        replaceText(path, PRETTY.toJson((readObject(path) ?: JsonObject()).also(change)))
    }

    /**
     * Every client's newest handoff in [gameDir], brought in or not, for "Redo setup" to offer again: the one
     * still waiting when there is one, otherwise the last one used or turned down
     */
    fun offeredAgain(gameDir: Path): List<Handoff> {
        val dir = gameDir.resolve(DIR)
        if (!dir.isDirectory()) return emptyList()
        return runCatching { dir.listDirectoryEntries("*.json") }.getOrDefault(emptyList())
            .groupBy { it.name.substringBefore('.') }
            .values
            .mapNotNull { files ->
                files.firstOrNull { isWaiting(it) }
                    ?: files.maxByOrNull { runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrDefault(0L) }
            }
            .sortedBy { runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrDefault(0L) }
            .mapNotNull(::read)
    }

    private fun isWaiting(file: Path) = file.name.count { it == '.' } == 1

    /** Leaves the handoff unused and stops offering it; one already used or turned down stays as it was */
    fun skip(handoff: Handoff) {
        if (isWaiting(handoff.file)) mark(handoff, "skipped")
    }

    // A relative path can still cross into a different profile through a link or Windows junction.
    // Resolve the nearest existing ancestor, including a dangling link so it fails closed.
    private fun requireInside(gameDir: Path, path: Path) {
        require(path.normalize().startsWith(gameDir.normalize()))
        var existing = path
        while (Files.notExists(existing, LinkOption.NOFOLLOW_LINKS)) existing = requireNotNull(existing.parent)
        require(existing.toRealPath().startsWith(gameDir.toRealPath())) { "Import path leaves the game directory" }
    }

    private fun marker(handoff: Handoff, state: String): Path {
        val target = handoff.file.resolveSibling("${handoff.file.name.substringBefore('.')}.$state.json")
        val game = handoff.file.toAbsolutePath().parent.parent.parent
        requireInside(game, handoff.file.toAbsolutePath())
        requireInside(game, target.toAbsolutePath())
        require(Files.notExists(target) || target.isRegularFile()) { "Import marker is not a file" }
        return target
    }

    /** Returns what puts the handoff back as it was */
    private fun mark(handoff: Handoff, state: String, appliedProfiles: List<String>? = null): () -> Unit {
        val target = marker(handoff, state)
        val replaced = target.takeIf { it != handoff.file && it.exists() }?.readText()
        val original = if (appliedProfiles != null) handoff.file.readText() else null
        if (appliedProfiles != null && original != null) {
            // Keep every profile for Redo setup, and remember which options actually came in.
            val root = JsonParser.parseString(original).asJsonObject
            root.add("appliedProfiles", JsonArray().apply { appliedProfiles.forEach(::add) })
            replaceText(handoff.file, PRETTY.toJson(root))
        }
        val undo: () -> Unit = {
            if (original != null) replaceText(handoff.file, original)
            if (replaced != null) replaceText(target, replaced)
            else if (target != handoff.file) Files.deleteIfExists(target)
        }
        if (target == handoff.file) return undo
        try {
            Files.move(handoff.file, target, StandardCopyOption.REPLACE_EXISTING)
        } catch (failure: Exception) {
            if (original != null) runCatching { replaceText(handoff.file, original) }.onFailure(failure::addSuppressed)
            throw failure
        }
        return undo
    }

    private fun replaceText(path: Path, text: String) {
        val staged = Files.createTempFile(path.parent, "client-import-", ".tmp")
        try {
            staged.writeText(text)
            try {
                Files.move(staged, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(staged, path, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(staged)
        }
    }

    /**
     * Carries out the launcher's file changes the way it describes them. Paths are relative to
     * the game folder; one that would leave it is ignored
     */
    class FileOps(private val gameDir: Path, val backup: Path, private val keyCode: (String) -> Int? = { null }) {
        var backedUp = false
            private set
        private val written = linkedMapOf<Path, Path?>()
        /** Backed up but not changed (yet), so a rollback leaves them alone */
        private val kept = mutableMapOf<Path, Path>()
        private val createdDirectories = mutableListOf<Path>()

        // Only undo completed mutations. A failed first write must never delete a pre-existing path.
        internal fun rollback(failure: Exception) {
            for ((path, saved) in written.entries.toList().asReversed()) {
                runCatching {
                    requireInside(gameDir, path)
                    if (saved == null) {
                        Files.deleteIfExists(path)
                    } else {
                        requireInside(gameDir, saved)
                        Files.copy(saved, path, StandardCopyOption.REPLACE_EXISTING)
                    }
                }.onFailure(failure::addSuppressed)
            }
            for (dir in createdDirectories.asReversed()) {
                runCatching {
                    requireInside(gameDir, dir)
                    if (Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) Files.delete(dir)
                }.onFailure(failure::addSuppressed)
            }
        }

        internal fun validate(ops: List<JsonObject>) {
            requireInside(gameDir, backup)
            for (op in ops) resolve(op.string("path") ?: op.string("dir") ?: continue)
        }

        /** Copies an existing file to the backup without changing it, for one the game rewrites after the import */
        internal fun keep(relative: String) {
            val path = resolve(relative) ?: return
            if (path in written || path in kept || !path.isRegularFile() || Files.isSymbolicLink(path)) return
            val target = backup.resolve(gameDir.relativize(path))
            requireInside(gameDir, target)
            Files.createDirectories(target.parent)
            Files.copy(path, target)
            backedUp = true
            kept[path] = target
        }

        fun run(op: JsonObject) {
            val path = resolve(op.string("path") ?: op.string("dir") ?: return) ?: return
            when (op.string("op")) {
                "removeHuds" -> removeHuds(path, op.strings("classes").toSet(), op.strings("keep").toSet())
                "writeJson" -> writeJson(path, op.obj("value") ?: return)
                "mergeJson" -> {
                    val value = op.obj("value") ?: return
                    val base = readObject(path) ?: JsonObject()
                    val before = base.deepCopy()
                    merge(base, value)
                    if (base != before || !path.isRegularFile()) writeJson(path, base)
                }
                "setLines" -> {
                    val text = readText(path)
                    val updated = setLines(text, op.string("sep") ?: return, op.pairs())
                    if (updated != text) writeText(path, updated)
                }
                "editLineSet" -> {
                    val text = readText(path)
                    val updated = editLineSet(text, op.strings("add"), op.strings("remove"))
                    if (updated != text) writeText(path, updated)
                }
                "addToJsonArray" -> {
                    val key = op.string("key") ?: return
                    val target = readObject(path) ?: JsonObject()
                    val known = TreeSet<String>()
                    target.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { if (it.isJsonPrimitive) known += it.asString }
                    val before = known.size
                    known += op.strings("values")
                    if (known.size != before || !path.isRegularFile()) {
                        target.add(key, JsonArray().apply { known.forEach(::add) })
                        op.obj("defaults")?.entrySet()?.forEach { (k, v) -> if (!target.has(k)) target.add(k, v.deepCopy()) }
                        writeJson(path, target)
                    }
                }
                "createFile" -> if (!path.exists()) writeText(path, op.string("text") ?: "")
                "autoText" -> {
                    val base = readObject(path) ?: JsonObject()
                    val before = base.deepCopy()
                    addAutoText(base, op.array("macros").filter { it.isJsonObject }.map { it.asJsonObject }, keyCode)
                    if (base != before || !path.isRegularFile()) writeJson(path, base)
                }
            }
        }

        private fun resolve(relative: String): Path? {
            var path = gameDir
            for (part in relative.split('/')) {
                if (part.isEmpty() || part == "." || part == ".." || part.contains('\\') || part.contains(':')) return null
                path = path.resolve(part)
            }
            requireInside(gameDir, path)
            return path
        }

        private inline fun mutate(path: Path, change: () -> Unit) {
            if (path in written) return change()
            val saved = kept.remove(path) ?: if (Files.notExists(path)) null else {
                require(path.isRegularFile() && !Files.isSymbolicLink(path)) { "Cannot replace linked or non-file import destination" }
                val target = backup.resolve(gameDir.relativize(path))
                requireInside(gameDir, target)
                Files.createDirectories(target.parent)
                Files.copy(path, target).also { backedUp = true }
            }
            change()
            written[path] = saved
        }

        private fun readText(path: Path): String = if (Files.notExists(path)) "" else path.readText()

        private fun writeText(path: Path, text: String) {
            mutate(path) {
                val missing = generateSequence(path.parent) { it.parent }
                    .takeWhile { Files.notExists(it, LinkOption.NOFOLLOW_LINKS) }.toList()
                for (dir in missing.asReversed()) {
                    Files.createDirectory(dir)
                    createdDirectories.add(dir)
                }
                replaceText(path, text)
            }
        }

        private fun writeJson(path: Path, value: JsonObject) = writeText(path, PRETTY.toJson(value))

        private fun removeHuds(dir: Path, classes: Set<String>, keep: Set<String>) {
            if (!dir.isDirectory()) return
            dir.listDirectoryEntries().filter { it.isRegularFile() && it.name !in keep }.forEach { file ->
                requireInside(gameDir, file)
                val hudClass = runCatching { readObject(file)?.string("hudClass") }.getOrNull()
                if (hudClass != null && hudClass in classes) {
                    mutate(file) { Files.delete(file) }
                }
            }
        }
    }

    /** Merges [patch] over [base], objects key by key unless the incoming one is a whole value */
    fun merge(base: JsonObject, patch: JsonObject) {
        for ((key, value) in patch.entrySet()) {
            val existing = base.get(key)
            if (existing != null && existing.isJsonObject && value.isJsonObject && !value.asJsonObject.has("class")) {
                merge(existing.asJsonObject, value.asJsonObject)
            } else {
                base.add(key, value.deepCopy())
            }
        }
    }

    /** Replaces each `key<sep>...` line, appending keys not there yet */
    fun setLines(text: String, sep: String, pairs: List<Pair<String, String>>): String {
        val keySep = sep.trim()
        val lines = text.lines().toMutableList()
        if (lines.lastOrNull() == "") lines.removeAt(lines.lastIndex)
        for ((key, value) in pairs) {
            val line = "$key$sep$value"
            val index = lines.indexOfFirst { l -> l.indexOf(keySep).let { at -> at >= 0 && l.substring(0, at).trim() == key } }
            if (index >= 0) lines[index] = line else lines += line
        }
        return if (lines.isEmpty()) "" else lines.joinToString("\n") + "\n"
    }

    /**
     * AutoText's settings with [macros] (`text`, `key` name, `modifiers`) added after the ones
     * there, skipping any whose text it already sends or can't hold, and AutoText turned on. One whose
     * shortcut is taken comes in without it: AutoText sends neither of two that share one
     */
    fun addAutoText(config: JsonObject, macros: List<JsonObject>, keyCode: (String) -> Int?) {
        val raw = config.get("macrosJson")?.let {
            require(it.isJsonPrimitive && it.asJsonPrimitive.isString) { "Invalid AutoText data" }
            it.asString
        }
        val payload = if (raw.isNullOrBlank()) {
            JsonObject().apply {
                addProperty("version", 1)
                add("macros", JsonArray())
            }
        } else {
            JsonParser.parseString(raw).asJsonObject.also {
                require(it.string("version") == "1" && it.get("macros")?.isJsonArray == true) { "Unsupported AutoText data" }
            }
        }
        val list = payload.getAsJsonArray("macros")
        val texts = list.mapNotNullTo(HashSet()) { it.asJsonObject.string("text") }
        val ids = list.mapNotNullTo(HashSet()) { it.asJsonObject.string("id") }
        val shortcuts = list.map { it.asJsonObject }.filter { it.bool("enabled") }
            .mapNotNullTo(HashSet()) { it.obj("binding")?.let(::singleKeyShortcut) }
        var nextId = 1
        for (macro in macros) {
            val text = macro.string("text") ?: continue
            if (text.length > MAX_AUTO_TEXT_LENGTH || !texts.add(text)) continue
            // A full list keeps what it has; the rest of the import still comes in
            if (list.size() >= MAX_AUTO_TEXT_MACROS) break
            while ("imported-$nextId" in ids) nextId++
            list.add(JsonObject().apply {
                addProperty("id", "imported-${nextId++}")
                addProperty("text", text)
                addProperty("enabled", true)
                addProperty("delivery", "SEND")
                add("binding", JsonObject().apply {
                    val key = macro.string("key")?.let(keyCode)?.takeIf { shortcuts.add(it to macro.int("modifiers")) }
                    add("keys", JsonArray().apply { key?.let(::add) })
                    add("mouseButtons", JsonArray())
                    addProperty("modifiers", if (key != null || macro.string("key") == null) macro.int("modifiers") else 0)
                })
            })
        }
        config.addProperty("enabled", true)
        config.addProperty("macrosJson", payload.toString())
    }

    /** The key and modifiers of an AutoText shortcut made of one key, the only kind an import adds */
    private fun singleKeyShortcut(binding: JsonObject): Pair<Int, Int>? =
        binding.array("keys").distinct().singleOrNull()
            ?.takeIf { it.isJsonPrimitive && binding.array("mouseButtons").isEmpty() }
            ?.let { it.asInt to binding.int("modifiers") }

    /** One entry per line, sorted, with [add] in and [remove] out */
    fun editLineSet(text: String, add: List<String>, remove: List<String>): String {
        val entries = TreeSet(text.lines().map(String::trim).filter(String::isNotEmpty))
        entries += add
        entries -= remove.toSet()
        return if (entries.isEmpty()) "" else entries.joinToString("\n") + "\n"
    }

    private val PRETTY = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    private fun JsonObject.string(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString
    private fun JsonObject.int(key: String): Int = get(key)?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
    private fun JsonObject.float(key: String): Float = get(key)?.takeIf { it.isJsonPrimitive }?.asFloat ?: 0f
    private fun JsonObject.bool(key: String): Boolean = get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false
    private fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
    private fun JsonObject.array(key: String): List<JsonElement> = get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.toList() ?: emptyList()
    private fun JsonObject.strings(key: String): List<String> = array(key).filter { it.isJsonPrimitive }.map { it.asString }
}
