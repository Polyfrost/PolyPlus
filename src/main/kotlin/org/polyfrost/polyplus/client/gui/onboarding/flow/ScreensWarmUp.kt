package org.polyfrost.polyplus.client.gui.onboarding.flow

import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.ModIntegrationButtons
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Loads the code behind the "Your screens" pictures while the earlier setup pages are open. Each picture is the real
 * screen, and loading all of them for the first time when the card opened froze the game for over half a second.
 * Classes are only loaded, not initialized, so none of the screens' own code runs on this thread.
 */
internal object ScreensWarmUp {
    private val started = AtomicBoolean()

    fun start() {
        if (!started.compareAndSet(false, true)) return
        Thread(::load, "PolyPlus setup warm-up").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }.start()
    }

    private fun load() {
        val began = System.nanoTime()
        val loader = ScreensWarmUp::class.java.classLoader
        var loaded = 0
        runCatching {
            val mod = FabricLoader.getInstance().getModContainer(PolyPlusConstants.ID).orElse(null) ?: return
            val shared = mod.findPath(GUI).orElse(null)?.let { classNames(it, GUI, depth = 1) }.orEmpty()
            val screens = FOLDERS.flatMap { folder ->
                mod.findPath("$GUI/$folder").orElse(null)?.let { classNames(it, "$GUI/$folder") }.orEmpty()
            }
            for (name in shared + screens) {
                // Some only load with an optional mod installed
                if (runCatching { Class.forName(name, false, loader) }.isSuccess) loaded++
            }
            // The lobby's Mod Menu icon is cut out of that mod's own picture
            ModIntegrationButtons.available().forEach { it.logo }
        }.onFailure { LOG.warn("[setup] could not load the screens ahead of time", it) }
        LOG.info("[setup] loaded {} screen classes ahead of time in {} ms", loaded, (System.nanoTime() - began) / NANOS_PER_MILLI)
    }

    internal fun classNames(root: Path, folder: String, depth: Int = Int.MAX_VALUE): List<String> = Files.walk(root, depth).use { files ->
        files.map { root.relativize(it).toString().replace('\\', '/') }
            .filter { it.endsWith(CLASS) }
            .map { "$folder/${it.removeSuffix(CLASS)}".replace('/', '.') }
            .sorted()
            .toList()
    }

    private val LOG = LoggerFactory.getLogger("polyplus/setup")
    private val FOLDERS = listOf("onboarding", "screens", "lobbyshell", "pausescreen", "widgets")
    private const val GUI = "org/polyfrost/polyplus/client/gui"
    private const val CLASS = ".class"
    private const val NANOS_PER_MILLI = 1_000_000L
}
