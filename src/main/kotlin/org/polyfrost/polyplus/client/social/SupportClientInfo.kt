package org.polyfrost.polyplus.client.social

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.api.metadata.ModOrigin
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.features.PerfTelemetry
import org.polyfrost.polyplus.client.lobby.LobbySky
import org.polyfrost.polyplus.client.nameplate.material.NameplateMaterialBackend
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import com.sun.management.OperatingSystemMXBean
import java.lang.management.ManagementFactory

object SupportClientInfo {
    private const val MB = 1024L * 1024L

    private val BUILT_IN = setOf("minecraft", "java", "fabricloader", "mixinextras")

    private class Graphics(val renderer: String, val gpu: String?, val vendor: String?)

    @Volatile
    private var graphics: Graphics? = null

    @Volatile
    var knownProjectModIds: Set<String> = emptySet()

    data class InstalledMod(val id: String, val name: String, val version: String)

    private val topLevelMods: List<ModContainer> by lazy {
        runCatching {
            FabricLoader.getInstance().allMods.filter { it.containingMod.isEmpty && it.origin.kind == ModOrigin.Kind.PATH }
        }.getOrDefault(emptyList())
    }

    fun polyfrostMods(): List<InstalledMod> = topLevelMods.filter(::isPolyfrost).map {
        InstalledMod(it.metadata.id, it.metadata.name ?: it.metadata.id, it.metadata.version.friendlyString)
    }

    fun installedModIds(): Set<String> = runCatching {
        FabricLoader.getInstance().allMods.mapTo(HashSet()) { it.metadata.id }
    }.getOrDefault(emptySet())

    private fun isPolyfrost(mod: ModContainer): Boolean {
        val meta = mod.metadata
        if (meta.id in knownProjectModIds) return true
        if (meta.authors.any { it.name.contains("polyfrost", ignoreCase = true) }) return true
        return meta.contact.asMap().values.any { it.contains("polyfrost", ignoreCase = true) }
    }

    fun warmUp() {
        if (graphics != null) return
        ClientPlatform.runOnMain { graphics = readGraphics() }
    }

    private fun readGraphics(): Graphics {
        val api = runCatching { NameplateMaterialBackend.api() }.getOrNull()
        val renderer = if (Mods.vulkanMod || api?.contains("vulkan", ignoreCase = true) == true) "vulkan" else "opengl"
        return Graphics(
            renderer = renderer,
            gpu = runCatching { LobbySky.gpuName() }.getOrNull()?.takeIf { it.isNotBlank() },
            vendor = runCatching { NameplateMaterialBackend.vendor() }.getOrNull()?.takeIf { it.isNotBlank() },
        )
    }

    private fun currentGraphics(): Graphics = graphics ?: runCatching {
        ClientPlatform.runOnMainSync { readGraphics() }
    }.getOrElse { Graphics(if (Mods.vulkanMod) "vulkan" else "opengl", null, null) }.also { graphics = it }

    fun build(voice: JsonObject? = null): JsonObject {
        val graphics = currentGraphics()
        val polyfrost = polyfrostMods()
        val thirdParty = topLevelMods.count { !isPolyfrost(it) && it.metadata.id !in BUILT_IN }
        val systemRam = runCatching {
            (ManagementFactory.getOperatingSystemMXBean() as OperatingSystemMXBean).totalMemorySize / MB
        }.getOrNull()
        return buildJsonObject {
            put("source", "game")
            put("minecraft_version", PolyPlusConstants.MINECRAFT_VERSION)
            put("loader", PolyPlusConstants.LOADER)
            put("polyplus_version", PolyPlusConstants.VERSION)
            put("os", System.getProperty("os.name") ?: "unknown")
            System.getProperty("os.version")?.let { put("os_version", it) }
            System.getProperty("os.arch")?.let { put("arch", it) }
            System.getProperty("java.version")?.let { put("java_version", it) }
            put("renderer", graphics.renderer)
            graphics.gpu?.let { put("gpu", it) }
            graphics.vendor?.let { put("gpu_vendor", it) }
            put("ram_allocated_mb", Runtime.getRuntime().maxMemory() / MB)
            systemRam?.let { put("ram_system_mb", it) }
            put("launcher", if (LauncherEnvironment.isOneClient) "oneclient" else "other")
            System.getProperty("polyplus.instanceType")?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { put("instance_type", it) }
            runCatching { PerfTelemetry.packHash }.getOrNull()?.let { put("mod_list_hash", it) }
            putJsonArray("polyfrost_mods") {
                polyfrost.forEach { mod ->
                    addJsonObject {
                        put("id", mod.id)
                        put("version", mod.version)
                    }
                }
            }
            put("third_party_mod_count", thirdParty)
            voice?.let { put("voice", it) }
        }
    }

    fun summaryLines(): List<Pair<String, String>> {
        val info = build()
        fun text(key: String): String? = (info[key] as? JsonPrimitive)?.content
        val loaderVersion = runCatching { FabricLoader.getInstance().getModContainer("fabricloader").orElse(null)?.metadata?.version?.friendlyString }.getOrNull()
        val arch = when (text("arch")) {
            "amd64", "x86_64" -> "x64"
            "aarch64" -> "arm64"
            else -> text("arch")
        }
        val allocated = text("ram_allocated_mb")?.toLongOrNull()
        val system = text("ram_system_mb")?.toLongOrNull()
        return listOfNotNull(
            "Minecraft" to (text("minecraft_version") ?: "unknown"),
            "Loader" to listOfNotNull(text("loader")?.replaceFirstChar { it.uppercase() }, loaderVersion).joinToString(" "),
            "PolyPlus" to (text("polyplus_version") ?: "unknown"),
            "Polyfrost mods" to polyfrostMods().size.toString(),
            "Other mods" to (text("third_party_mod_count") ?: "0"),
            "Renderer" to if (text("renderer") == "vulkan") "Vulkan" else "OpenGL",
            text("gpu")?.let { "Graphics" to it },
            allocated?.let { "Memory" to if (system != null) "${gigabytes(it)} GB of ${gigabytes(system)} GB" else "${gigabytes(it)} GB" },
            "System" to listOfNotNull(text("os"), arch).joinToString(" · "),
            "Java" to (text("java_version") ?: "unknown"),
            "Launcher" to if (text("launcher") == "oneclient") "OneClient" else "Another launcher",
        )
    }

    private fun gigabytes(mb: Long): String {
        val tenths = Math.round(mb / 102.4)
        return if (tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    }
}
