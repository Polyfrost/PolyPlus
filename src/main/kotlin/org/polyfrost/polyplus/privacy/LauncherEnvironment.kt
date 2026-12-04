package org.polyfrost.polyplus.privacy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import java.io.File

object LauncherEnvironment {
    private const val BRAND_PROPERTY = "minecraft.launcher.brand"
    private const val BRAND = "OneClient"

    private const val MARKER_PROPERTY = "polyplus.launcher"
    private const val MARKER_ENV = "POLYPLUS_LAUNCHER"

    private const val MAX_WALK_UP = 6

    val launcherDir: File? by lazy { findLauncherDir() }

    val isOneClient: Boolean by lazy {
        when (override()) {
            "oneclient" -> true
            "standalone" -> false
            else -> brandIsOneClient() || launcherDir != null
        }
    }

    private const val TERMS_RECHECK_NANOS = 1_000_000_000L

    private class TermsCheck(val checkedAt: Long, val accepted: Boolean?)

    private val settingsFile: File? by lazy { launcherDir?.let { File(it, "settings.json") } }

    @Volatile
    private var lastTermsCheck: TermsCheck? = null

    fun launcherAcceptedTerms(): Boolean? {
        val settings = settingsFile ?: return null
        val now = System.nanoTime()
        val last = lastTermsCheck
        if (last != null && now - last.checkedAt < TERMS_RECHECK_NANOS) return last.accepted
        val accepted = readAcceptedTerms(settings)
        lastTermsCheck = TermsCheck(now, accepted)
        return accepted
    }

    private fun readAcceptedTerms(settings: File): Boolean? {
        if (!settings.isFile) return null
        val terms = runCatching {
            Json.parseToJsonElement(settings.readText())
                .jsonObject["accepted_tos_version"]?.jsonPrimitive?.intOrNull
        }.getOrNull() ?: return null
        return terms > 0
    }

    private fun override(): String? =
        (System.getProperty(MARKER_PROPERTY) ?: System.getenv(MARKER_ENV))?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

    private fun brandIsOneClient(): Boolean =
        System.getProperty(BRAND_PROPERTY)?.trim().equals(BRAND, ignoreCase = true)

    private fun findLauncherDir(): File? {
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
