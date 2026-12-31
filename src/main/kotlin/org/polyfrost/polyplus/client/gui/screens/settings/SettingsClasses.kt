package org.polyfrost.polyplus.client.gui.screens.settings

import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.PolyPlusConstants
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

internal object SettingsClasses {
    private const val SUFFIX = ".class"
    private val packages = listOf("settings", "packs").map { "org/polyfrost/polyplus/client/gui/screens/$it" }
    private val started = AtomicBoolean()

    fun loadOnce() {
        if (!started.compareAndSet(false, true)) return
        thread(isDaemon = true, name = "PolyPlus Settings Classes", priority = Thread.MIN_PRIORITY) { packages.forEach(::load) }
    }

    private fun load(directory: String) {
        val path = FabricLoader.getInstance().getModContainer(PolyPlusConstants.ID).flatMap { it.findPath(directory) }.orElse(null) ?: return
        val files = Files.newDirectoryStream(path, "*$SUFFIX").use { stream -> stream.map { it.fileName.toString() } }
        val loader = SettingsClasses::class.java.classLoader
        files.forEach { file ->
            val _ = runCatching { Class.forName(directory.replace('/', '.') + "." + file.removeSuffix(SUFFIX), false, loader).declaredMethods }
        }
    }
}
