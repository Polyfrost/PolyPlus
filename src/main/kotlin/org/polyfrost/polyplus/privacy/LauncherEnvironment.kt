package org.polyfrost.polyplus.privacy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object LauncherEnvironment {
    private const val BRAND_PROPERTY = "minecraft.launcher.brand"
    private const val BRAND = "OneClient"

    private const val MARKER_PROPERTY = "polyplus.launcher"
    private const val MARKER_ENV = "POLYPLUS_LAUNCHER"

    // lets a client started outside OneClient (a dev instance) follow a specific launcher's data folder
    private const val DIR_PROPERTY = "polyplus.launcher.dir"
    private const val DIR_ENV = "POLYPLUS_LAUNCHER_DIR"

    private const val MAX_WALK_UP = 6

    val launcherDir: File? by lazy { findLauncherDir() }

    val isOneClient: Boolean by lazy {
        when (override()) {
            "oneclient" -> true
            "standalone" -> false
            else -> brandIsOneClient() || launcherDir != null
        }
    }

    private const val TERMS_POLL_SECONDS = 2L

    private val settingsFile: File? by lazy { launcherDir?.let { File(it, "settings.json") } }

    @Volatile
    private var acceptedTerms: Boolean? = null

    private var settingsStamp = -1L to -1L

    private val termsPolling: Unit by lazy {
        if (settingsFile == null) return@lazy
        refreshAcceptedTerms()
        Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "PolyPlus-LauncherTerms").apply { isDaemon = true }
        }.scheduleWithFixedDelay(
            { runCatching { refreshAcceptedTerms() } },
            TERMS_POLL_SECONDS, TERMS_POLL_SECONDS, TimeUnit.SECONDS,
        )
        Unit
    }

    fun launcherAcceptedTerms(): Boolean? {
        termsPolling
        return acceptedTerms
    }

    private fun refreshAcceptedTerms() {
        val settings = settingsFile ?: return
        if (!settings.isFile) {
            settingsStamp = -1L to -1L
            acceptedTerms = null
            return
        }
        val stamp = settings.lastModified() to settings.length()
        if (stamp == settingsStamp) return
        val terms = runCatching {
            Json.parseToJsonElement(settings.readText())
                .jsonObject["accepted_tos_version"]?.jsonPrimitive?.intOrNull
        }.getOrElse { return }
        settingsStamp = stamp
        acceptedTerms = terms?.let { it > 0 }
    }

    private fun override(): String? =
        (System.getProperty(MARKER_PROPERTY) ?: System.getenv(MARKER_ENV))?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

    private fun brandIsOneClient(): Boolean =
        System.getProperty(BRAND_PROPERTY)?.trim().equals(BRAND, ignoreCase = true)

    private fun findLauncherDir(): File? {
        (System.getProperty(DIR_PROPERTY) ?: System.getenv(DIR_ENV))?.trim()?.takeIf { it.isNotEmpty() }?.let { path ->
            val pinned = File(path).absoluteFile
            if (isLauncherDir(pinned)) return pinned
        }
        var dir: File? = runCatching { FabricLoader.getInstance().gameDir.toFile().absoluteFile }.getOrNull()
        var depth = 0
        while (dir != null && depth <= MAX_WALK_UP) {
            if (isLauncherDir(dir)) return dir
            dir = dir.parentFile
            depth++
        }
        return null
    }

    private fun isLauncherDir(dir: File): Boolean {
        val settings = File(dir, "settings.json")
        if (settings.isFile) {
            val text = runCatching { settings.readText() }.getOrNull()
            if (text != null && text.contains("accepted_tos_version")) return true
        }
        return File(dir, "auth.json").isFile && File(dir, "clusters").isDirectory
    }
}
