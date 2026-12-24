package org.polyfrost.polyplus.compat.replay

import com.google.gson.Gson
import com.google.gson.JsonObject
//? if >= 26.3
import com.mojang.blaze3d.Blaze3D
import net.fabricmc.loader.api.FabricLoader
//? if >= 1.21.11 && < 26.3
//import net.minecraft.util.Util
//? if > 1.8.9 && < 1.21.11
//import net.minecraft.Util
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.lobby.LobbyCompat
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.compat.ReflectiveHook
//? if = 1.8.9
//import java.awt.Desktop
import java.lang.reflect.Method
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.stream.Collectors

object KeyframeReplays : ReplayProvider {
    private const val PACKAGE = "org.polyfrost.keyframe.standalone"
    private const val EXTENSION = ".pbrm"
    private const val CLIPS_EXTENSION = ".clip.pbrm"
    private const val MILLIS_PER_TICK = 50L
    private const val INCOMPATIBLE = "Recorded on a different game version, can't be played on this one"

    private val logger = LogManager.getLogger("PolyPlus/KeyframeReplays")
    private val gson = Gson()
    private val failures = ReflectiveHook(logger)
    private val cache = ConcurrentHashMap<Path, ReplayEntry>()

    private class Hooks(
        val recorder: Any,
        val isRecording: Method,
        val isWriting: Method,
        val currentTick: Method,
        val directory: Method,
        val clipsDirectory: Method,
        val toggle: Method,
        val keyframe: Any,
        val isActive: Method,
        val start: Method,
        val scan: Method,
        val label: Method,
    )

    private val hooks: Hooks? by lazy {
        runCatching {
            val loader = KeyframeReplays::class.java.classLoader
            fun type(name: String) = Class.forName("$PACKAGE.$name", false, loader)
            val boot = Class.forName("org.polyfrost.keyframe.boot.KeyframeEntrypoint", false, loader)
            if (boot.getMethod("flashback").invoke(null) as Boolean) return@runCatching null
            val recorder = type("recording.Recorder")
            val keyframe = type("playback.Keyframe")
            val scan = type("recording.RecordingScanKt")
            Hooks(
                recorder = recorder.getField("INSTANCE").get(null),
                isRecording = recorder.getMethod("getRecording"),
                isWriting = recorder.getMethod("getWriting"),
                currentTick = recorder.getMethod("getCurrentTick"),
                directory = recorder.getMethod("getDirectory"),
                clipsDirectory = recorder.getMethod("getClipsDirectory"),
                toggle = recorder.getMethod("toggle"),
                keyframe = keyframe.getField("INSTANCE").get(null),
                isActive = keyframe.getMethod("getActive"),
                start = keyframe.methods.first { it.name == "start" && it.parameterCount == 4 },
                scan = scan.getMethod("scanRecording", Path::class.java, Int::class.javaPrimitiveType),
                label = scan.getMethod("recordingLabel", Path::class.java),
            )
        }.getOrNull()
    }

    private val editor: Pair<Any, Method>? by lazy {
        runCatching {
            val editor = Class.forName("$PACKAGE.editor.Editor", false, KeyframeReplays::class.java.classLoader)
            editor.getField("INSTANCE").get(null) to editor.getMethod("open")
        }.getOrNull()
    }

    override val id = "keyframe"
    override val name = "Keyframe"

    override val available: Boolean get() = Mods.keyframe && hooks != null

    override val inReplay: Boolean get() = call { it.isActive.invoke(it.keyframe) as Boolean } ?: false

    private fun folders(hooks: Hooks): List<Path> =
        listOf(hooks.directory, hooks.clipsDirectory).mapNotNull { runCatching { it.invoke(hooks.recorder) as Path }.getOrNull() }

    override fun list(): List<ReplayEntry> {
        val hooks = hooks ?: return emptyList()
        if (!Mods.keyframe) return emptyList()
        val files = folders(hooks).filter(Files::isDirectory).flatMap { dir ->
            runCatching {
                Files.list(dir).use { stream ->
                    stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(EXTENSION) }.collect(Collectors.toList())
                }
            }.getOrDefault(emptyList())
        }
        cache.keys.retainAll(files.toSet())
        val names = customNames()
        val protocol = runCatching { LobbyCompat.protocolVersion() }.getOrDefault(0)
        return files.mapNotNull { path ->
            runCatching {
                val modified = Files.getLastModifiedTime(path).toMillis()
                val size = Files.size(path)
                cache[path]?.takeIf { it.sameFile(modified, size) } ?: read(hooks, path, modified, size, protocol).also { cache[path] = it }
            }.onFailure { logFailure(it) }.getOrNull()
        }.map { entry ->
            names[entry.path.fileName.toString()]?.let { renamed -> entry.copyNamed(renamed) } ?: entry
        }.sortedByDescending { it.modified }
    }

    private fun read(hooks: Hooks, path: Path, modified: Long, size: Long, protocol: Int): ReplayEntry {
        val info = hooks.scan.invoke(null, path, protocol)
        fun <T> get(property: String): T {
            @Suppress("UNCHECKED_CAST")
            return info.javaClass.getMethod("get$property").invoke(info) as T
        }
        val playable = get<Boolean>("Playable")
        val ticks = get<Int>("LastTick") - get<Int>("FirstTick")
        val thumbnail = get<List<Any>>("Thumbnails").let { it.getOrNull(it.size / 2) }
        val jpeg = thumbnail?.let { it.javaClass.getMethod("getJpeg").invoke(it) as ByteArray }
        return ReplayEntry(
            provider = this,
            path = path,
            name = runCatching { hooks.label.invoke(null, path) as String }.getOrDefault(path.fileName.toString().removeSuffix(EXTENSION)),
            world = null,
            durationMillis = ticks.takeIf { it > 0 }?.let { it * MILLIS_PER_TICK },
            modified = modified,
            size = size,
            iconSource = { jpeg },
            playable = playable,
            warning = if (playable) null else INCOMPATIBLE,
        )
    }

    private fun ReplayEntry.copyNamed(name: String) = ReplayEntry(
        provider, path, name, world, durationMillis, modified, size, this::readIcon, playable, warning,
    )

    private fun customNames(): Map<String, String> = runCatching {
        val prefs = FabricLoader.getInstance().gameDir.resolve("keyframe/editor.json")
        if (!Files.isRegularFile(prefs)) return@runCatching emptyMap()
        val names = Files.newBufferedReader(prefs).use { gson.fromJson(it, JsonObject::class.java) }?.getAsJsonObject("names") ?: return@runCatching emptyMap()
        names.entrySet().filter { it.value.isJsonPrimitive }.associate { it.key to it.value.asString }
    }.getOrDefault(emptyMap())

    override fun watch(entry: ReplayEntry) {
        if (!entry.playable) return
        ClientPlatform.runOnMain { call { it.start.invoke(it.keyframe, entry.path, null, null, false) } }
    }

    override fun openFolder() {
        val folder = hooks?.let { runCatching { it.directory.invoke(it.recorder) as Path }.getOrNull() } ?: return
        runCatching { Files.createDirectories(folder) }
        ClientPlatform.runOnMain {
            runCatching {
                //? if >= 26.3 {
                Blaze3D.openPath(folder)
                //?} elif > 1.8.9 {
                /*Util.getPlatform().openPath(folder)
                *///?} else {
                /*Desktop.getDesktop().open(folder.toFile())
                *///?}
            }.onFailure { logFailure(it) }
        }
    }

    override fun openNativeBrowser() {
        val (instance, open) = editor ?: return
        ClientPlatform.runOnMain { runCatching { open.invoke(instance) }.onFailure { logFailure(it) } }
    }

    @Volatile
    private var startTick: Int? = null

    override val recording: RecordingState?
        get() {
            if (inReplay) return null
            return call { hooks ->
                if (!(hooks.isRecording.invoke(hooks.recorder) as Boolean)) {
                    startTick = null
                    return@call null
                }
                val tick = hooks.currentTick.invoke(hooks.recorder) as Int
                val start = startTick ?: tick.also { startTick = it }
                RecordingState(false, (tick - start).coerceAtLeast(0) * MILLIS_PER_TICK)
            }
        }

    override val canStart: Boolean
        get() = available && !inReplay && ClientPlatform.inWorld() && recording == null &&
            call { it.isWriting.invoke(it.recorder) as Boolean } == true

    override val canPause = false

    override val canDiscard = false

    override val finishLabel = "Stop recording (saves when you leave)"

    override val controlKeyPrefixes: List<String> = emptyList()

    override fun start() = ClientPlatform.runOnMain { if (canStart) call { it.toggle.invoke(it.recorder) } }

    override fun setPaused(paused: Boolean) = Unit

    override fun finish() = ClientPlatform.runOnMain { if (recording != null) call { it.toggle.invoke(it.recorder) } }

    override fun discard() = Unit

    private fun <T> call(action: (Hooks) -> T): T? {
        val hooks = hooks ?: return null
        return runCatching { action(hooks) }.onFailure { logFailure(it) }.getOrNull()
    }

    private fun logFailure(error: Throwable) = failures.fail("Keyframe call failed", error)

    // With `recordMainMenu` on, the recorder keeps its file open while the lobby is up. A failed call counts as writing
    internal var writing: () -> Boolean = { call { it.isWriting.invoke(it.recorder) as Boolean } != false }

    override fun canDelete(entry: ReplayEntry): Boolean = !entry.path.fileName.toString().endsWith(CLIPS_EXTENSION) && !writing()

    override val deleteWarning = "Clips on Keyframe's timeline that use it stop working."

    override fun sidecars(entry: ReplayEntry): List<Path> = listOf(entry.path.resolveSibling("${entry.path.fileName}.thumbs"))
}
