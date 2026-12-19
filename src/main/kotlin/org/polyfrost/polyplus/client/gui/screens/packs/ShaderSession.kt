package org.polyfrost.polyplus.client.gui.screens.packs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.google.gson.JsonParser
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.polyplus.client.gui.screens.settings.SHADERS_OFF
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderConfigScreen
import org.polyfrost.polyplus.client.gui.screens.settings.Shaders
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

private val ShaderNameWordBreak = Regex("(?<=[a-z])(?=[A-Z])")

internal data class ShaderItem(val id: String, val title: String, val file: Path? = null) {
    val label: String get() = title.removeSuffix(".zip").replace('_', ' ').replace(ShaderNameWordBreak, " ")

    fun loadIcon(): ImageBitmap? {
        val path = file ?: return null
        val names = listOf("pack.png", "icon.png", "shaderpack.png")
        val limit = 2 * 1024 * 1024
        return runCatching {
            val bytes = if (Files.isDirectory(path)) {
                names.asSequence().map(path::resolve).firstOrNull(Files::isRegularFile)
                    ?.let { Files.newInputStream(it).use { input -> input.readNBytes(limit + 1) } }
            } else {
                ZipFile(path.toFile()).use { zip ->
                    names.firstNotNullOfOrNull(zip::getEntry)
                        ?.let { zip.getInputStream(it).use { input -> input.readNBytes(limit + 1) } }
                }
            }
            bytes?.takeIf { it.size <= limit }?.let { PolyBitmap.decode(it)?.asComposeImageBitmap() }
        }.getOrNull() ?: modrinthShaderArtwork(path)
    }
}

private val shaderArtwork = ConcurrentHashMap<Path, ImageBitmap>()

private fun modrinthShaderArtwork(path: Path): ImageBitmap? = runCatching {
    val real = path.toRealPath()
    shaderArtwork[real]?.let { return it }
    val id = launcherProjectId(real) ?: run {
        val sha1 = MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(real))
        modrinth("version_file/" + sha1.joinToString("") { "%02x".format(it) }).get("project_id").asString
    }
    val icon = modrinth("project/$id").get("icon_url")
        ?.takeUnless { it.isJsonNull }?.asString ?: return null
    val uri = URI(icon)
    if (uri.scheme != "https" || uri.host != "cdn.modrinth.com") return null
    PolyBitmap.decode(uri.toURL().readArtworkBytes())?.asComposeImageBitmap()?.also { shaderArtwork[real] = it }
}.getOrNull()

private fun launcherProjectId(real: Path): String? {
    val project = real.parent?.parent ?: return null
    if (project.parent?.fileName?.toString() != "modrinth" ||
        project.parent?.parent?.fileName?.toString() != "shaderpacks" ||
        project.parent?.parent?.parent?.fileName?.toString() != "packages"
    ) return null
    return project.fileName.toString().takeIf { it.matches(Regex("[A-Za-z0-9]{8}")) }
}

private fun modrinth(route: String) = JsonParser.parseString(
    URI("https://api.modrinth.com/v2/$route").toURL().readArtworkBytes().toString(Charsets.UTF_8),
).asJsonObject

private fun URL.readArtworkBytes(): ByteArray {
    val connection = openConnection().apply {
        connectTimeout = 2_000
        readTimeout = 2_000
        setRequestProperty("User-Agent", "Polyfrost/PolyPlus")
    } as HttpURLConnection
    connection.instanceFollowRedirects = false
    return try {
        connection.inputStream.use { stream ->
            val limit = 2 * 1024 * 1024
            stream.readNBytes(limit + 1).also { require(it.size <= limit) }
        }
    } finally {
        connection.disconnect()
    }
}

internal sealed interface ShaderDialog {
    class Notice(val title: String, val message: String) : ShaderDialog

    class Delete(val item: ShaderItem) : ShaderDialog

    class HardDelete(val paths: List<Path>) : ShaderDialog
}

internal class ShaderSession {
    private val dir = Shaders.guard(null) { it.shaderPacksDir() }
    private val watcher = dir?.let(::PackTreeWatcher)
    private var packNames by mutableStateOf<List<String>>(emptyList())
    private var optionsRoot by mutableStateOf<ShaderConfigScreen?>(null)
    private var previousOptionsRoot: ShaderConfigScreen? = null
    var closed = false
        private set

    var activeName by mutableStateOf(SHADERS_OFF)
        private set

    var dialog by mutableStateOf<ShaderDialog?>(null)

    var optionsScreen by mutableStateOf<ShaderConfigScreen?>(null)
        private set

    var optionsRevision by mutableIntStateOf(0)
        private set

    val hasPackOptions: Boolean get() = optionsRoot != null

    init {
        refresh()
        tick()
    }

    fun items(): List<ShaderItem> = listOf(ShaderItem(SHADERS_OFF, "Shaders off")) +
        packNames.map { name ->
            if (Shaders.guard(false) { it.isReferencePack(name) }) {
                ShaderItem(name, "Built-in")
            } else {
                val file = dir?.resolve(name)?.takeIf { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }
                ShaderItem(name, name, file)
            }
        }

    fun select(name: String) {
        ClientPlatform.runOnMain {
            if (closed || name == activeName) return@runOnMain
            closePackOptions()
            previousOptionsRoot = optionsRoot ?: previousOptionsRoot
            optionsRoot = null
            Shaders.guard(Unit) { it.setShaderPack(name) }
            activeName = Shaders.guard(activeName) { it.currentPackName() }
            if (Shaders.guard(false) { it.loadFailed() }) dialog = ShaderDialog.Notice("Couldn't load shader pack", name)
        }
    }

    fun drop(files: List<Path>) {
        ClientPlatform.runOnMain {
            if (closed || files.isEmpty()) return@runOnMain
            val failed = Shaders.guard(files) { it.install(files) }
            refresh()
            if (failed.isNotEmpty()) dialog = ShaderDialog.Notice("Couldn't add shader pack", PackSession.names(failed))
        }
    }

    fun openFolder() {
        dir?.let(PackFiles::openPath)
    }

    fun showInFolder(item: ShaderItem) {
        item.file?.let(PackFiles::reveal)
    }

    fun openPackOptions() {
        val root = optionsRoot ?: return
        optionsRevision++
        optionsScreen = root
    }

    fun closePackOptions() {
        val root = optionsScreen ?: return
        optionsScreen = null
        root.cancel()
    }

    fun notifyOptionsChanged() {
        optionsRevision++
    }

    fun askDelete(item: ShaderItem) {
        dialog = ShaderDialog.Delete(item)
    }

    fun deleteShader(item: ShaderItem, accepted: Boolean) {
        dialog = null
        val file = item.file ?: return
        if (!accepted || closed) return
        if (item.id == activeName) select(SHADERS_OFF)
        remove(listOf(file), PackFiles.trashSupported)
    }

    fun deleteHard(paths: List<Path>, accepted: Boolean) {
        dialog = null
        if (accepted && !closed) remove(paths, false)
    }

    fun tick() {
        ClientPlatform.runOnMain {
            if (closed) return@runOnMain
            if (watcher?.poll() == true) refresh()
            Shaders.guard(Unit) { bridge ->
                activeName = bridge.currentPackName()
                val root = if (activeName == SHADERS_OFF) null else bridge.rootOptionsScreen()
                if (previousOptionsRoot?.sameRoot(root) == true) return@guard
                previousOptionsRoot = null
                val current = optionsRoot
                if (current?.sameRoot(root) != true) {
                    closePackOptions()
                    optionsRoot = root
                }
            }
        }
    }

    fun close() {
        if (closed) return
        closed = true
        watcher?.close()
        closePackOptions()
    }

    private fun refresh() {
        Shaders.guard(Unit) { bridge ->
            bridge.refresh()
            packNames = bridge.packNames()
        }
    }

    private fun remove(paths: List<Path>, trash: Boolean) {
        PackFiles.remove(paths, trash) { failed ->
            if (!closed) {
                refresh()
                if (failed.isNotEmpty()) {
                    dialog = if (trash) ShaderDialog.HardDelete(failed)
                    else ShaderDialog.Notice("Couldn't delete", PackSession.names(failed))
                }
            }
        }
    }
}
