package org.polyfrost.polyplus.compat.replay

//? if >= 26.3
import com.mojang.blaze3d.Blaze3D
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
    private const val EXTENSION = ".pbrm"
    private const val MILLIS_PER_TICK = 50L
    private const val RECORD_BUTTON = 0x4B47
    private const val PAUSE_BUTTON = 0x4B48
    private const val CANCEL_BUTTON = 0x4B49
    private const val INCOMPATIBLE = "Recorded on a different game version, can't be played on this one"

    private val logger = LogManager.getLogger("PolyPlus/KeyframeReplays")
    private val failures = ReflectiveHook(logger)
    private val cache = ConcurrentHashMap<Path, ReplayEntry>()

    private class Api(type: Class<*>) {
        val isRecording: Method = type.getMethod("isRecording")
        val isPaused: Method = type.getMethod("isPaused")
        val canRecord: Method = type.getMethod("canRecord")
        val recordedTicks: Method = type.getMethod("recordedTicks")
        val toggleRecording: Method = type.getMethod("toggleRecording")
        val togglePause: Method = type.getMethod("togglePause")
        val cancelRecording: Method = type.getMethod("cancelRecording")
        val recordingsDirectory: Method = type.getMethod("recordingsDirectory")
        val clipsDirectory: Method = type.getMethod("clipsDirectory")
        val isReplaying: Method = type.getMethod("isReplaying")
        val openEditorOn: Method = type.getMethod("openEditor", Path::class.java)
        val openEditor: Method = type.getMethod("openEditor")
        val scan: Method = type.getMethod("scan", Path::class.java, Int::class.javaPrimitiveType)
    }

    private val api: Api? by lazy {
        runCatching { Api(Class.forName("org.polyfrost.keyframe.v1.KeyframeApi", false, KeyframeReplays::class.java.classLoader)) }.getOrNull()
    }

    override val id = "keyframe"
    override val name = "Keyframe"

    override val available: Boolean get() = Mods.keyframe && api != null

    override val inReplay: Boolean get() = call { it.isReplaying.invoke(null) as Boolean } ?: false

    private fun folders(api: Api): List<Path> =
        listOf(api.recordingsDirectory, api.clipsDirectory).mapNotNull { runCatching { it.invoke(null) as Path }.getOrNull() }

    override fun list(): List<ReplayEntry> {
        val api = api ?: return emptyList()
        if (!Mods.keyframe) return emptyList()
        val files = folders(api).filter(Files::isDirectory).flatMap { dir ->
            runCatching {
                Files.list(dir).use { stream ->
                    stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(EXTENSION) }.collect(Collectors.toList())
                }
            }.getOrDefault(emptyList())
        }
        cache.keys.retainAll(files.toSet())
        val protocol = runCatching { LobbyCompat.protocolVersion() }.getOrDefault(0)
        return files.mapNotNull { path ->
            runCatching {
                val modified = Files.getLastModifiedTime(path).toMillis()
                val size = Files.size(path)
                cache[path]?.takeIf { it.sameFile(modified, size) } ?: read(api, path, modified, size, protocol).also { cache[path] = it }
            }.onFailure { logFailure(it) }.getOrNull()
        }.sortedByDescending { it.modified }
    }

    private fun read(api: Api, path: Path, modified: Long, size: Long, protocol: Int): ReplayEntry {
        val summary = api.scan.invoke(null, path, protocol)
        fun <T> get(getter: String): T {
            // each caller names the getter whose return type it asks for
            @Suppress("UNCHECKED_CAST")
            return summary.javaClass.getMethod(getter).invoke(summary) as T
        }
        val playable = get<Boolean>("isPlayable")
        val jpeg = get<ByteArray?>("getThumbnailJpeg")
        return ReplayEntry(
            provider = this,
            path = path,
            name = get("getName"),
            world = null,
            durationMillis = get<Int>("getDurationTicks").takeIf { it > 0 }?.let { it * MILLIS_PER_TICK },
            modified = modified,
            size = size,
            iconSource = { jpeg },
            playable = playable,
            warning = if (playable) null else INCOMPATIBLE,
        )
    }

    override fun watch(entry: ReplayEntry) {
        if (!entry.playable) return
        ClientPlatform.runOnMain { call { it.openEditorOn.invoke(null, entry.path) } }
    }

    override fun openFolder() {
        val folder = api?.let { runCatching { it.recordingsDirectory.invoke(null) as Path }.getOrNull() } ?: return
        val _ = runCatching { Files.createDirectories(folder) }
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
        ClientPlatform.runOnMain { call { it.openEditor.invoke(null) } }
    }

    override val recording: RecordingState?
        get() {
            if (inReplay) return null
            return call { api ->
                if (!(api.isRecording.invoke(null) as Boolean)) return@call null
                RecordingState(api.isPaused.invoke(null) as Boolean, (api.recordedTicks.invoke(null) as Int) * MILLIS_PER_TICK)
            }
        }

    override val canStart: Boolean
        get() = available && !inReplay && ClientPlatform.inWorld() && recording == null &&
            call { it.canRecord.invoke(null) as Boolean } == true

    override val canPause: Boolean get() = recording != null

    override val canDiscard: Boolean get() = recording != null

    override val finishLabel = "Stop recording (saves when you leave)"

    override val controlKeyPrefixes: List<String> = emptyList()

    override fun legacyControlTooltip(buttonId: Int): String? = when (buttonId) {
        RECORD_BUTTON -> if (inReplay || recording != null) "Stop Recording" else "Start Recording"
        PAUSE_BUTTON -> if (recording?.paused == true) "Resume Recording" else "Pause Recording"
        CANCEL_BUTTON -> "Cancel Recording"
        else -> null
    }

    override fun start() = ClientPlatform.runOnMain { if (canStart) call { it.toggleRecording.invoke(null) } }

    override fun setPaused(paused: Boolean) = ClientPlatform.runOnMain {
        call { if (it.isRecording.invoke(null) as Boolean && it.isPaused.invoke(null) as Boolean != paused) it.togglePause.invoke(null) }
    }

    override fun finish() = ClientPlatform.runOnMain { if (recording != null) call { it.toggleRecording.invoke(null) } }

    override fun discard() = ClientPlatform.runOnMain { if (recording != null) call { it.cancelRecording.invoke(null) } }

    private fun <T> call(action: (Api) -> T): T? {
        val api = api ?: return null
        return runCatching { action(api) }.onFailure { logFailure(it) }.getOrNull()
    }

    private fun logFailure(error: Throwable) = failures.fail("Keyframe call failed", error)
}
