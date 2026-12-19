package org.polyfrost.polyplus.client.gui.screens.packs

//? if = 1.8.9 {
/*import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.google.gson.JsonParser
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.polyplus.client.gui.screens.settings.CeraShaderBridge
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderConfigScreen
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

internal data class ShaderItem(val id: String, val title: String, val file: Path? = null) {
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
        }.getOrNull() ?: launcherShaderArtwork(path)
    }
}

private val shaderArtwork = ConcurrentHashMap<String, ImageBitmap>()

private fun launcherShaderArtwork(path: Path): ImageBitmap? = runCatching {
    val real = path.toRealPath()
    val project = real.parent?.parent ?: return null
    if (project.parent?.fileName?.toString() != "modrinth" ||
        project.parent?.parent?.fileName?.toString() != "shaderpacks" ||
        project.parent?.parent?.parent?.fileName?.toString() != "packages"
    ) return null
    val id = project.fileName.toString()
    if (!id.matches(Regex("[A-Za-z0-9]{8}"))) return null
    shaderArtwork[id]?.let { return it }
    val metadata = URI("https://api.modrinth.com/v2/project/$id").toURL().readArtworkBytes()
    val icon = JsonParser.parseString(metadata.toString(Charsets.UTF_8)).asJsonObject.get("icon_url")
        ?.takeUnless { it.isJsonNull }?.asString ?: return null
    val uri = URI(icon)
    if (uri.scheme != "https" || uri.host != "cdn.modrinth.com") return null
    PolyBitmap.decode(uri.toURL().readArtworkBytes())?.asComposeImageBitmap()?.also { shaderArtwork[id] = it }
}.getOrNull()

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
    private val dir = CeraShaderBridge.guard(null) { it.shaderPacksDir() }
    private val watcher = dir?.let(::PackTreeWatcher)
    private var packNames by mutableStateOf<List<String>>(emptyList())
    private var optionsRoot by mutableStateOf<ShaderConfigScreen?>(null)
    private var previousOptionsRoot: ShaderConfigScreen? = null
    private var closed = false

    var activeName by mutableStateOf(CeraShaderBridge.DISABLED_NAME)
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

    fun items(): List<ShaderItem> = listOf(ShaderItem(CeraShaderBridge.DISABLED_NAME, "Shaders off")) +
        packNames.map { name ->
            if (CeraShaderBridge.guard(false) { it.isReferencePack(name) }) {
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
            CeraShaderBridge.guard(Unit) { it.setShaderPack(name) }
            activeName = CeraShaderBridge.guard(activeName) { it.currentPackName() }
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
        if (item.id == activeName) select(CeraShaderBridge.DISABLED_NAME)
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
            CeraShaderBridge.guard(Unit) { bridge ->
                activeName = bridge.currentPackName()
                val root = if (activeName == CeraShaderBridge.DISABLED_NAME) null else bridge.rootOptionsScreen()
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
        CeraShaderBridge.guard(Unit) { bridge ->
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
*///?}
