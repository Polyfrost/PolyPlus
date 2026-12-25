package org.polyfrost.polyplus.client.launcher

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import java.io.File
import java.io.RandomAccessFile
import java.net.ProtocolFamily
import java.net.SocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Keeps the in-game look (UI style + light/dark) and the OneClient launcher's theme in step.
 *
 * Launcher -> game: the launcher saves its theme in `settings.json`, which we re-read when it changes.
 * Game -> launcher: we send the theme over the launcher's IPC pipe so a running launcher repaints
 * straight away, and only write `settings.json` ourselves when nothing is listening.
 *
 * The launcher retains the original `dark`/`light` ids for Polyfrost. PolyGlass and Minecraft have
 * their own pairs. System mode follows the OS for the selected style.
 */
object LauncherAppearance {
    class Look(val style: Int, val light: Boolean)

    private val LOGGER = LogManager.getLogger("PolyPlus/LauncherAppearance")
    private val json = Json { prettyPrint = true }
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "PolyPlus launcher theme").apply { isDaemon = true } }

    @Volatile
    private var lastTheme: String? = null

    @Volatile
    private var pushedAt = 0L
    private var lastModified = 0L

    private val settingsFile: File?
        get() = if (LauncherEnvironment.isOneClient) LauncherEnvironment.launcherDir?.let { File(it, SETTINGS) }?.takeIf { it.isFile } else null

    /** Whether the two can be kept in step; an older launcher only gives the look to start from */
    val syncs: Boolean get() = settingsFile != null && LauncherEnvironment.takesThemes

    /** The launcher's current look, or null when there's no launcher or it uses a custom theme */
    fun read(): Look? {
        val file = settingsFile ?: return null
        lastModified = file.lastModified()
        val id = readTheme(file) ?: return null
        lastTheme = id
        return lookOf(id)
    }

    /** A look picked in the launcher since the last [read] or [poll], or null if nothing changed */
    fun poll(): Look? {
        val file = settingsFile ?: return null
        val modified = file.lastModified()
        if (modified == lastModified) return null
        // the launcher saves each of our pushes a moment later; reading one back mid-burst would undo a newer pick
        if (System.currentTimeMillis() - pushedAt < PUSH_SETTLE_MS) return null
        val id = readTheme(file) ?: return null
        lastModified = modified
        if (id == lastTheme) return null
        lastTheme = id
        return lookOf(id)
    }

    /**
     * Hands an in-game pick to the launcher; repeats of what the launcher already has are dropped.
     * With [keepSystem], for a pick of the style alone, a launcher following the OS goes on doing so
     */
    fun push(style: Int, light: Boolean, keepSystem: Boolean = false) {
        val file = settingsFile ?: return
        val id = if (keepSystem) restyled(lastTheme, style, light) else themeId(style, light)
        if (id == lastTheme) return
        lastTheme = id
        pushedAt = System.currentTimeMillis()
        worker.execute {
            if (id != lastTheme) return@execute
            if (sendTheme(file.parentFile, id)) return@execute
            runCatching { writeTheme(file, id) }.onFailure { LOGGER.warn("Could not save the launcher theme", it) }
        }
    }

    internal fun lookOf(id: String, systemLight: () -> Boolean = ::systemPrefersLight): Look? {
        val system = isSystem(id)
        val family = when {
            id == SYSTEM -> DARK
            system -> id.removePrefix(SYSTEM_PREFIX)
            else -> id
        }.let { LEGACY_IDS[it] ?: it }
        val style = when (family) {
            DARK, LIGHT -> OnboardingFeatures.UI_STYLE_POLYFROSTED
            POLYGLASS_DARK, POLYGLASS_LIGHT -> OnboardingFeatures.UI_STYLE_POLYGLASS
            MINECRAFT_DARK, MINECRAFT_LIGHT -> OnboardingFeatures.UI_STYLE_MINECRAFT
            else -> return null
        }
        return Look(style, if (system) systemLight() else family.endsWith(LIGHT))
    }

    internal fun themeId(style: Int, light: Boolean): String = when (style) {
        OnboardingFeatures.UI_STYLE_POLYGLASS -> if (light) POLYGLASS_LIGHT else POLYGLASS_DARK
        OnboardingFeatures.UI_STYLE_MINECRAFT -> if (light) MINECRAFT_LIGHT else MINECRAFT_DARK
        else -> if (light) LIGHT else DARK
    }

    internal fun restyled(current: String?, style: Int, light: Boolean): String =
        if (current != null && isSystem(current)) SYSTEM_PREFIX + themeId(style, light = false) else themeId(style, light)

    private fun isSystem(id: String) = id == SYSTEM || id.startsWith(SYSTEM_PREFIX)

    private fun readTheme(file: File): String? = runCatching {
        Json.parseToJsonElement(file.readText()).jsonObject[THEME]?.jsonPrimitive?.contentOrNull
    }.getOrNull()

    internal fun writeTheme(file: File, id: String) {
        val original = file.readText()
        val settings = Json.parseToJsonElement(original).jsonObject
        val updated = JsonObject(settings + (THEME to JsonPrimitive(id)))
        val staged = Files.createTempFile(file.parentFile.toPath(), "$SETTINGS.polyplus-", ".tmp")
        try {
            staged.toFile().writeText(json.encodeToString(JsonObject.serializer(), updated))
            // The launcher may have saved unrelated settings while the IPC request was in flight.
            check(file.readText() == original) { "Launcher settings changed during theme update" }
            Files.move(staged, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(staged)
        }
    }

    /** The launcher's `Request::Window(IpcCommand::Theme)`, one JSON line */
    internal fun themeRequest(id: String): String = "{\"Window\":{\"Theme\":\"$id\"}}\n"

    private fun sendTheme(dir: File, id: String): Boolean {
        val line = themeRequest(id)
        val reply = runCatching { if (isWindows) windowsPipe(dir, line) else unixSocket(dir, line) }.getOrNull()
        return reply?.trim() == REPLY_OK
    }

    // the launcher names its pipe after its data folder (OneClient, or OneClient-dev for debug builds) and the Windows user
    private fun windowsPipe(dir: File, line: String): String? =
        RandomAccessFile("\\\\.\\pipe\\org.polyfrost.${appName(dir)}.ipc-${windowsUser()}", "rw").use { pipe ->
            pipe.write(line.toByteArray(Charsets.UTF_8))
            pipe.readLine()
        }

    /** Older Windows installs keep their settings in a `data` folder inside the launcher's own */
    internal fun appName(dir: File): String = if (dir.name == "data") dir.absoluteFile.parentFile?.name ?: dir.name else dir.name

    // Windows only, so it's looked up reflectively to build elsewhere
    private fun windowsUser(): String {
        val system = Class.forName("com.sun.security.auth.module.NTSystem")
        return system.getMethod("getUserSID").invoke(system.getDeclaredConstructor().newInstance()) as String
    }

    // UnixDomainSocketAddress is Java 16+, so it's looked up reflectively to keep older targets building
    private fun unixSocket(dir: File, line: String): String? {
        val socket = File(dir, "ipc.sock").takeIf { it.exists() } ?: return null
        val address = Class.forName("java.net.UnixDomainSocketAddress").getMethod("of", String::class.java).invoke(null, socket.path) as SocketAddress
        val unix = Class.forName("java.net.StandardProtocolFamily").getField("UNIX").get(null) as ProtocolFamily
        val channel = SocketChannel::class.java.getMethod("open", ProtocolFamily::class.java).invoke(null, unix) as SocketChannel
        return channel.use {
            it.connect(address)
            it.write(ByteBuffer.wrap(line.toByteArray(Charsets.UTF_8)))
            val reply = ByteBuffer.allocate(REPLY_LIMIT)
            while (reply.hasRemaining() && it.read(reply) > 0) {
                if (reply.array().take(reply.position()).contains('\n'.code.toByte())) break
            }
            String(reply.array(), 0, reply.position(), Charsets.UTF_8)
        }
    }

    private fun systemPrefersLight(): Boolean = runCatching {
        when {
            isWindows -> {
                val out = run("reg", "query", WINDOWS_THEME_KEY, "/v", "AppsUseLightTheme") ?: return@runCatching false
                out.contains("0x1")
            }
            isMac -> run("defaults", "read", "-g", "AppleInterfaceStyle")?.contains("Dark") != true
            else -> portalPrefersLight(run(*LINUX_THEME_COMMAND))
        }
    }.getOrDefault(false)

    /** The desktop's settings portal, which the launcher asks too, answers `(<<uint32 2>>,)` for light */
    internal fun portalPrefersLight(reply: String?): Boolean = reply?.contains("uint32 2>") == true

    private fun run(vararg command: String): String? {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        if (!process.waitFor(PROCESS_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly()
            return null
        }
        return process.inputStream.bufferedReader().readText().takeIf { process.exitValue() == 0 }
    }

    private val osName = System.getProperty("os.name").orEmpty().lowercase()
    private val isWindows = osName.contains("win")
    private val isMac = osName.contains("mac")

    private const val SETTINGS = "settings.json"
    private const val THEME = "theme"
    private const val SYSTEM = "system"
    private const val SYSTEM_PREFIX = "system:"
    private const val DARK = "dark"
    private const val LIGHT = "light"
    private const val POLYGLASS_DARK = "polyglass-dark"
    private const val POLYGLASS_LIGHT = "polyglass-light"
    private const val MINECRAFT_DARK = "minecraft-dark"
    private const val MINECRAFT_LIGHT = "minecraft-light"
    private val LEGACY_IDS = mapOf("amoled" to DARK, "grey" to DARK, "white" to LIGHT)
    private const val REPLY_OK = "{\"Exit\":0}"
    private const val PUSH_SETTLE_MS = 1500L
    private const val REPLY_LIMIT = 256
    private const val PROCESS_TIMEOUT_MS = 1500L
    private val LINUX_THEME_COMMAND = arrayOf(
        "gdbus", "call", "--session",
        "--dest", "org.freedesktop.portal.Desktop",
        "--object-path", "/org/freedesktop/portal/desktop",
        "--method", "org.freedesktop.portal.Settings.Read",
        "org.freedesktop.appearance", "color-scheme",
    )
    private const val WINDOWS_THEME_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"
}
