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
    private const val MAX_AUTO_TEXT_MACROS = 100 // AutoText MacroCodec rejects the entire payload above this limit.
    const val DIR = "oneclient/client-import"
    const val DEFAULT_PROFILE = "Default"
    const val OPTIONS_FILE = "options.txt"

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
        val active: Boolean,
        val huds: Int,
        val preview: List<HudBox>,
        val ops: List<JsonObject>,
        val openingOps: List<JsonObject>,
    ) {
        /** The settings the profile gives the HUD of class [hudClass], as its file holds them */
        fun hudSettings(hudClass: String): JsonObject? = ops.firstOrNull { op ->
            (op.string("op") == "writeJson" || op.string("op") == "mergeJson") &&
                op.obj("value")?.string("hudClass") == hudClass
        }?.obj("value")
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
                active = p.bool("active"),
                huds = p.int("huds"),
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
        applyAfterSave(gameDir, handoff, chosen, keyCode) {}

    internal fun applyAfterSave(
        gameDir: Path,
        handoff: Handoff,
        chosen: Collection<String>,
        keyCode: (String) -> Int?,
        save: () -> Unit,
    ): Result {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val files = FileOps(gameDir, gameDir.resolve("oneconfig/backup/client-import-$stamp-${java.util.UUID.randomUUID()}"), keyCode)
        val picked = handoff.profiles.filter { it.name in chosen }
        val active = handoff.opensFirst(chosen)
        val ops = handoff.opsFor(chosen)
        requireInside(gameDir, handoff.file)
        files.validate(ops)
        save()
        ops.forEach(files::run)
        val pickedNames = picked.map { it.name }
        mark(handoff, "applied", pickedNames)
        return Result(pickedNames, active ?: DEFAULT_PROFILE, files.backup.takeIf { files.backedUp })
    }

    /** The `options.txt` keys [handoff] sets, which the game's own defaults then leave alone */
    fun optionKeys(
        handoff: Handoff,
        chosen: Collection<String> = handoff.appliedProfiles ?: handoff.profiles.map { it.name },
    ): Set<String> = handoff.opsFor(chosen)
            .filter { it.string("op") == "setLines" && it.string("path") == OPTIONS_FILE }
            .flatMapTo(TreeSet()) { op ->
                op.array("pairs").mapNotNull { pair ->
                    pair.takeIf { it.isJsonArray }?.asJsonArray?.takeIf { it.size() > 0 }?.get(0)?.asString
                }
            }

    /** What a handoff says the setup cards should start on; null leaves a card on OneClient's own */
    class CardHints(val toggleSprint: Boolean?, val fullbright: Boolean?)

    /** The setup cards' starting answers from [handoff], for the profile [opened] that comes up first */
    fun cardHints(handoff: Handoff, opened: String): CardHints {
        val profile = handoff.profiles.firstOrNull { it.name == opened } ?: return CardHints(null, null)
        val ops = handoff.global + profile.ops + profile.openingOps
        fun merged(file: String, key: String): Boolean? = ops
            .lastOrNull { it.string("op") == "mergeJson" && it.string("path") == "${profile.dir}/$file" && it.obj("value")?.has(key) == true }
            ?.obj("value")?.get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean
        return CardHints(merged("polyplus.json", "onboardingToggleSprint"), merged("fullbright.json", "enable"))
    }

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

    /** The `options.txt` keys every handoff already brought in to [gameDir] set */
    fun importedOptionKeys(gameDir: Path): Set<String> {
        val dir = gameDir.resolve(DIR)
        if (!dir.isDirectory()) return emptySet()
        return runCatching { dir.listDirectoryEntries("*.applied.json") }.getOrDefault(emptyList())
            .mapNotNull(::read)
            .flatMapTo(TreeSet()) { optionKeys(it) }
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

    private fun mark(handoff: Handoff, state: String, appliedProfiles: List<String>? = null) {
        val target = handoff.file.resolveSibling("${handoff.file.name.substringBefore('.')}.$state.json")
        val game = handoff.file.toAbsolutePath().parent.parent.parent
        requireInside(game, handoff.file.toAbsolutePath())
        requireInside(game, target.toAbsolutePath())
        run {
            if (appliedProfiles != null) {
                // Keep every profile for Redo setup, and remember which options actually came in.
                val root = JsonParser.parseString(handoff.file.readText()).asJsonObject
                root.add("appliedProfiles", JsonArray().apply { appliedProfiles.forEach(::add) })
                replaceText(handoff.file, PRETTY.toJson(root))
            }
            if (target != handoff.file) Files.move(handoff.file, target, StandardCopyOption.REPLACE_EXISTING)
        }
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
        private val written = HashSet<Path>()

        internal fun validate(ops: List<JsonObject>) {
            requireInside(gameDir, backup)
            for (op in ops) resolve(op.string("path") ?: op.string("dir") ?: continue)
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
                    val pairs = op.array("pairs").mapNotNull { pair ->
                        val list = pair.takeIf { it.isJsonArray }?.asJsonArray ?: return@mapNotNull null
                        if (list.size() < 2) null else list[0].asString to list[1].asString
                    }
                    val updated = setLines(text, op.string("sep") ?: return, pairs)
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

        private fun keep(path: Path) {
            if (!written.add(path) || !path.isRegularFile()) return
            val target = backup.resolve(gameDir.relativize(path))
            requireInside(gameDir, target)
            if (target.exists()) return
            Files.createDirectories(target.parent)
            Files.copy(path, target)
            backedUp = true
        }

        private fun readText(path: Path): String = if (Files.notExists(path)) "" else path.readText()

        private fun readObject(path: Path): JsonObject? =
            if (Files.notExists(path)) null else JsonParser.parseString(path.readText()).asJsonObject

        private fun writeText(path: Path, text: String) {
            keep(path)
            path.parent?.let(Files::createDirectories)
            replaceText(path, text)
        }

        private fun writeJson(path: Path, value: JsonObject) = writeText(path, PRETTY.toJson(value))

        private fun removeHuds(dir: Path, classes: Set<String>, keep: Set<String>) {
            if (!dir.isDirectory()) return
            dir.listDirectoryEntries().filter { it.isRegularFile() && it.name !in keep }.forEach { file ->
                requireInside(gameDir, file)
                val hudClass = runCatching { readObject(file)?.string("hudClass") }.getOrNull()
                if (hudClass != null && hudClass in classes) {
                    keep(file)
                    Files.delete(file)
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
     * there, skipping any whose text it already sends, and AutoText turned on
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
        var nextId = 1
        for (macro in macros) {
            val text = macro.string("text") ?: continue
            if (!texts.add(text)) continue
            require(list.size() < MAX_AUTO_TEXT_MACROS) { "Too many AutoText macros" }
            while ("imported-$nextId" in ids) nextId++
            list.add(JsonObject().apply {
                addProperty("id", "imported-${nextId++}")
                addProperty("text", text)
                addProperty("enabled", true)
                addProperty("delivery", "SEND")
                add("binding", JsonObject().apply {
                    add("keys", JsonArray().apply { macro.string("key")?.let(keyCode)?.let(::add) })
                    add("mouseButtons", JsonArray())
                    addProperty("modifiers", macro.int("modifiers"))
                })
            })
        }
        config.addProperty("enabled", true)
        config.addProperty("macrosJson", payload.toString())
    }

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
