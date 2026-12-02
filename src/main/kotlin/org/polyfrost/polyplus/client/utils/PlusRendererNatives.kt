package org.polyfrost.polyplus.client.utils

import org.polyfrost.plusrenderer.Renderer
import org.polyfrost.polyplus.PolyPlusConstants
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.File

object PlusRendererNatives {
    private val LOGGER: Logger = LoggerFactory.getLogger("${PolyPlusConstants.ID}/plusrenderer")
    private const val DIR_PROPERTY = "plusrenderer.natives.dir"

    @Volatile
    private var loaded: Boolean? = null

    @JvmStatic
    val available: Boolean
        get() = loaded ?: probe()

    @Synchronized
    private fun probe(): Boolean {
        loaded?.let { return it }
        if (System.getProperty(DIR_PROPERTY) == null) {
            System.setProperty(DIR_PROPERTY, File("${PolyPlusConstants.NAME}/natives").absolutePath)
        }
        val result = try {
            Class.forName(Renderer::class.java.name, true, Renderer::class.java.classLoader)
            true
        } catch (e: LinkageError) {
            LOGGER.warn(
                "PolyPlus cosmetics, emotes, pets and nameplates are off because the plusrenderer native library did not load: {}. " +
                    "Classic capes still work. On Windows this is usually Smart App Control or an App Control policy blocking the DLL.",
                rootMessage(e),
            )
            LOGGER.debug("plusrenderer load failure", e)
            false
        }
        loaded = result
        return result
    }

    private fun rootMessage(e: Throwable): String {
        var cause: Throwable = e
        while (true) cause = cause.cause?.takeIf { it !== cause } ?: break
        return cause.message ?: e.message ?: e.javaClass.name
    }
}
