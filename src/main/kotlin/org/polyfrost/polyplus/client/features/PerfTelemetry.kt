package org.polyfrost.polyplus.client.features

import com.google.common.net.InternetDomainName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.metadata.ModOrigin
import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.FramebufferRenderEvent
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.lobby.LobbySky
import org.polyfrost.polyplus.client.network.http.postAuthorized
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.contentType
import org.polyfrost.polyplus.libs.ktor.http.isSuccess
import org.polyfrost.polyplus.privacy.PrivacyConsent
//? if > 1.8.9 {
//~ if >= 26.4 'oshi.SystemInfo' -> 'oshi.spi.SystemInfoFactory'
import oshi.SystemInfo
//?} else {
/*import net.minecraft.client.options.GameOptions
import oshi.SystemInfo
import java.io.File
import java.util.concurrent.TimeUnit
*///?}
import com.sun.management.OperatingSystemMXBean
import java.lang.management.ManagementFactory
import java.security.MessageDigest
import java.util.UUID

object PerfTelemetry {
    private val logger = LogManager.getLogger("PolyPlus/PerfTelemetry")

    private const val MICRO_NANOS = 10_000L
    private const val MICRO_LIMIT_NANOS = 2_000_000L
    private const val FINE_NANOS = 50_000L
    private const val FINE_LIMIT_NANOS = 50_000_000L
    private const val COARSE_NANOS = 1_000_000L
    private const val MAX_FRAME_NANOS = 2_000_000_000L
    private const val MICRO_BUCKETS = (MICRO_LIMIT_NANOS / MICRO_NANOS).toInt()
    private const val FINE_END = MICRO_BUCKETS + ((FINE_LIMIT_NANOS - MICRO_LIMIT_NANOS) / FINE_NANOS).toInt()
    private const val BUCKETS = FINE_END + ((MAX_FRAME_NANOS - FINE_LIMIT_NANOS) / COARSE_NANOS).toInt()

    private const val WARMUP_NANOS = 15_000_000_000L
    private const val REPORT_NANOS = 5L * 60L * 1_000_000_000L
    private const val MIN_REPORT_NANOS = 60L * 1_000_000_000L

    private const val MAX_GPUS = 8
    private const val MAX_GPU_NAME = 128

    private val histogram = IntArray(BUCKETS)
    private var frames = 0
    private var sampledNanos = 0L
    private var lastFrameNanos = 0L
    private var inWorldSince = 0L
    private var lastUploadNanos = 0L
    private var sampling = false
    private var windowAccount: UUID? = null
    private var gcCountMark = 0L
    private var gcMillisMark = 0L
    private var gcCountSum = 0L
    private var gcMillisSum = 0L

    private var server: String? = null
    private var serverSampledNanos = 0L
    private val serverNanos = HashMap<String?, Long>()

    @Volatile
    private var gpu: String? = null

    @Volatile
    private var gpuDriver: String? = null

    fun initialize() {
        val sampler: (FramebufferRenderEvent.End) -> Boolean = {
            onFrame()
            false
        }
        eventHandler(sampler)
    }

    fun enabled(): Boolean = PolyPlusConfig.performanceTelemetry && PrivacyConsent.allowsOnlineServices()

    private fun onFrame() {
        if (!PolyPlusConfig.performanceTelemetry) {
            pauseSampling()
            if (frames != 0) reset()
            inWorldSince = 0L
            return
        }
        val now = System.nanoTime()
        val inWorld = Minecraft.getInstance().player != null
        if (!inWorld) {
            pauseSampling()
            if (inWorldSince != 0L) {
                inWorldSince = 0L
                if (sampledNanos >= MIN_REPORT_NANOS && (lastUploadNanos == 0L || now - lastUploadNanos >= REPORT_NANOS)) flush()
            }
            return
        }
        if (inWorldSince == 0L) {
            inWorldSince = now
            if (gpu == null) gpu = runCatching { LobbySky.gpuName() }.getOrNull()
            if (gpuDriver == null) gpuDriver = runCatching { LobbySky.gpuDriver() }.getOrNull()
            sampling = PrivacyConsent.allowsOnlineServices()
            val account = ClientPlatform.localPlayerUuid()
            if (!sampling || account != windowAccount) reset() else commitServer()
            windowAccount = account
            server = runCatching { currentServer() }.getOrNull()
        }
        if (!sampling || now - inWorldSince < WARMUP_NANOS || !ClientPlatform.windowFocused() || ClientPlatform.currentScreen() != null || AfkProfiler.idleThrottled()) {
            pauseSampling()
            return
        }

        val last = lastFrameNanos
        lastFrameNanos = now
        if (last == 0L) {
            LagSpikes.frameEnded(now, 0L)
            return markGc()
        }
        val delta = now - last
        if (delta > 0L) LagSpikes.frameEnded(now, delta)
        if (delta <= 0L || delta >= MAX_FRAME_NANOS) return
        histogram[bucket(delta)]++
        frames++
        sampledNanos += delta
        serverSampledNanos += delta
        if (sampledNanos >= REPORT_NANOS) flush()
    }

    @JvmStatic
    fun bucket(nanos: Long): Int = when {
        nanos < MICRO_LIMIT_NANOS -> (nanos / MICRO_NANOS).toInt()
        nanos < FINE_LIMIT_NANOS -> MICRO_BUCKETS + ((nanos - MICRO_LIMIT_NANOS) / FINE_NANOS).toInt()
        else -> (FINE_END + (nanos - FINE_LIMIT_NANOS) / COARSE_NANOS).toInt().coerceAtMost(BUCKETS - 1)
    }

    private fun bucketNanos(index: Int): Long = when {
        index < MICRO_BUCKETS -> index * MICRO_NANOS + MICRO_NANOS / 2
        index < FINE_END -> MICRO_LIMIT_NANOS + (index - MICRO_BUCKETS) * FINE_NANOS + FINE_NANOS / 2
        else -> FINE_LIMIT_NANOS + (index - FINE_END) * COARSE_NANOS + COARSE_NANOS / 2
    }

    @JvmStatic
    fun quantileNanos(histogram: IntArray, frames: Int, quantile: Double): Long {
        val target = (frames * quantile).toLong().coerceIn(1L, frames.toLong())
        var seen = 0L
        for (i in histogram.indices) {
            seen += histogram[i]
            if (seen >= target) return bucketNanos(i)
        }
        return bucketNanos(histogram.lastIndex)
    }

    private fun reset() {
        LagSpikes.clear()
        histogram.fill(0)
        frames = 0
        sampledNanos = 0L
        serverSampledNanos = 0L
        serverNanos.clear()
        gcCountSum = 0L
        gcMillisSum = 0L
    }

    private fun commitServer() {
        if (serverSampledNanos > 0L) serverNanos[server] = (serverNanos[server] ?: 0L) + serverSampledNanos
        serverSampledNanos = 0L
    }

    private fun currentServer(): String? {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        if (mc.hasSingleplayerServer()) return "singleplayer"
        val data = mc.currentServer ?: return null
        return if (data.isRealm) "realms" else normalizeServer(data.ip)
        //?} else {
        /*if (mc.isIntegratedServerRunning) return "singleplayer"
        if (mc.isConnectedToRealms) return "realms"
        return mc.currentServerEntry?.ip?.let(::normalizeServer)
        *///?}
    }

    private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    @JvmStatic
    fun normalizeServer(address: String): String? {
        val raw = address.trim().lowercase()
        val host = when {
            raw.startsWith("[") -> raw.substringAfter('[').substringBefore(']')
            raw.count { it == ':' } == 1 -> raw.substringBefore(':')
            else -> raw
        }.trimEnd('.')
        if (host.isEmpty()) return null
        if (':' in host || IPV4.matches(host) || host == "localhost" || '.' !in host) return "ip"
        return runCatching { InternetDomainName.from(host).takeIf { it.isUnderPublicSuffix }?.topPrivateDomain()?.toString() }.getOrNull()
            ?: host.split('.').takeLast(2).joinToString(".")
    }

    private fun gcCount(): Long = ManagementFactory.getGarbageCollectorMXBeans().sumOf { it.collectionCount.coerceAtLeast(0L) }

    private fun gcMillis(): Long = ManagementFactory.getGarbageCollectorMXBeans().sumOf { it.collectionTime.coerceAtLeast(0L) }

    private fun markGc() {
        gcCountMark = gcCount()
        gcMillisMark = gcMillis()
    }

    private fun takeGc() {
        gcCountSum += gcCount() - gcCountMark
        gcMillisSum += gcMillis() - gcMillisMark
    }

    private fun pauseSampling() {
        LagSpikes.pause()
        if (lastFrameNanos != 0L) takeGc()
        lastFrameNanos = 0L
    }

    private fun flush() {
        if (lastFrameNanos != 0L) {
            takeGc()
            markGc()
        }
        if (frames == 0 || !enabled()) return reset()
        lastUploadNanos = System.nanoTime()
        val seconds = sampledNanos / 1e9
        val fps = { nanos: Long -> 1e9 / nanos }
        commitServer()
        val window = Window(
            seconds = seconds,
            frames = frames,
            avgFps = frames / seconds,
            medianFps = fps(quantileNanos(histogram, frames, 0.5)),
            low1Fps = fps(quantileNanos(histogram, frames, 0.99)),
            low01Fps = fps(quantileNanos(histogram, frames, 0.999)),
            server = serverNanos.maxByOrNull { it.value }?.key,
            gcCount = gcCountSum.toInt(),
            gcMillis = gcMillisSum.toInt(),
            shaders = runCatching { shaderChecks.any { it() } }.getOrNull(),
            afk = runCatching { AfkProfiler.drainDiagnostics() }.getOrNull(),
            spikes = runCatching { LagSpikes.drain() }.getOrNull(),
        )
        reset()
        val settings = runCatching { settings() }.getOrNull()
        PolyPlusClient.SCOPE.launch(Dispatchers.IO) { upload(window, settings) }
    }

    private class Window(
        val seconds: Double,
        val frames: Int,
        val avgFps: Double,
        val medianFps: Double,
        val low1Fps: Double,
        val low01Fps: Double,
        val server: String?,
        val gcCount: Int?,
        val gcMillis: Int?,
        val shaders: Boolean?,
        val afk: Map<String, Int>?,
        val spikes: LagSpikes.Report?,
    )

    private class Settings(
        val renderDistance: Int,
        val maxFps: Int?,
        val vsync: Boolean,
        val width: Int,
        val height: Int,
        val fullscreen: Boolean,
    )

    private fun settings(): Settings {
        val mc = Minecraft.getInstance()
        val options = mc.options
        //? if > 1.8.9 {
        return Settings(
            options.renderDistance().get(),
            cap(options.framerateLimit().get()),
            options.enableVsync().get(),
            mc.window.width,
            mc.window.height,
            options.fullscreen().get(),
        )
        //?} else {
        /*return Settings(
            options.getFloat(GameOptions.Option.RENDER_DISTANCE).toInt(),
            cap(options.getFloat(GameOptions.Option.FRAMERATE_LIMIT).toInt()),
            options.getBoolean(GameOptions.Option.ENABLE_VSYNC),
            mc.width,
            mc.height,
            mc.isFullscreen,
        )
        *///?}
    }

    private fun cap(limit: Int): Int? = limit.takeIf { it < ClientPlatform.unlimitedFramerate }

    private class Hardware(val cpu: String?, val cores: Int, val ramMb: Long?, val gpus: List<String>?)

    private val hardware: Hardware by lazy {
        Hardware(
            cpu = cpuName(),
            cores = Runtime.getRuntime().availableProcessors(),
            ramMb = runCatching {
                (ManagementFactory.getOperatingSystemMXBean() as OperatingSystemMXBean).totalMemorySize / MB
            }.getOrNull(),
            gpus = gpuNames(),
        )
    }

    //? if > 1.8.9 {
    //~ if >= 26.4 'SystemInfo()' -> 'SystemInfoFactory.create()'
    private fun cpuName(): String? = runCatching { SystemInfo().hardware.processor.processorIdentifier.name.trim() }.getOrNull()

    private fun gpuNames(): List<String>? = runCatching {
        //~ if >= 26.4 'SystemInfo()' -> 'SystemInfoFactory.create()'
        SystemInfo().hardware.graphicsCards.take(MAX_GPUS).map { it.name.trim().take(MAX_GPU_NAME) }.ifEmpty { null }
    }.getOrNull()
    //?} else {
    /*private fun gpuNames(): List<String>? = null

    private fun cpuName(): String? =
        runCatching { SystemInfo().hardware.processors.firstOrNull()?.name }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: runCatching { osCpuName() }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    private fun osCpuName(): String? = when {
        ClientPlatform.isMac -> command("sysctl", "-n", "machdep.cpu.brand_string")
        ClientPlatform.isWindows ->
            command("reg", "query", "HKLM\\HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0", "/v", "ProcessorNameString")?.let(::registryString)
        else -> File("/proc/cpuinfo").useLines { lines -> lines.firstOrNull { it.startsWith("model name") }?.substringAfter(':') }
    }

    private fun command(vararg command: String): String? {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroy()
            return null
        }
        return process.inputStream.bufferedReader().readText().takeIf { process.exitValue() == 0 }
    }
    *///?}

    @JvmStatic
    fun registryString(output: String): String? =
        output.lineSequence().firstOrNull { "REG_SZ" in it }?.substringAfter("REG_SZ")?.trim()?.takeIf { it.isNotEmpty() }

    private val mods: Map<String, String> by lazy {
        FabricLoader.getInstance().allMods
            .filter { it.containingMod.isEmpty && it.origin.kind == ModOrigin.Kind.PATH }
            .associate { it.metadata.id to it.metadata.version.friendlyString }
    }

    val packHash: String by lazy { packHash(mods) }

    @Volatile
    private var modsSent = false

    @JvmStatic
    fun packHash(mods: Map<String, String>): String {
        val canonical = mods.entries.sortedBy { it.key }.joinToString("\n") { "${it.key}@${it.value}" }
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private val modCount: Int by lazy { FabricLoader.getInstance().allMods.count { it.containingMod.isEmpty } }

    private val irisInUse: (() -> Boolean)? by lazy {
        runCatching {
            val api = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
            val instance = api.getMethod("getInstance").invoke(null)
            val inUse = api.getMethod("isShaderPackInUse")
            ({ inUse.invoke(instance) as Boolean })
        }.getOrNull()
    }

    private val ceraInUse: (() -> Boolean)? by lazy {
        if (!Mods.cera) return@lazy null
        runCatching {
            val engine = Minecraft::class.java.getMethod("cera\$getShaderEngine")
            val initialized = engine.returnType.getMethod("isInitializedImpl")
            ({ initialized.invoke(engine.invoke(Minecraft.getInstance())) as Boolean })
        }.getOrNull()
    }

    private val shaderChecks: List<() -> Boolean> by lazy { listOfNotNull(irisInUse, ceraInUse) }

    private suspend fun upload(window: Window, settings: Settings?) {
        if (!PolyPlusConfig.performanceTelemetry) return
        val hw = hardware
        val report = PerfReport(
            clientVersion = PolyPlusConstants.VERSION,
            minecraftVersion = PolyPlusConstants.MINECRAFT_VERSION,
            loader = PolyPlusConstants.LOADER,
            os = System.getProperty("os.name") ?: "unknown",
            osVersion = System.getProperty("os.version"),
            javaVersion = System.getProperty("java.version"),
            cpu = hw.cpu,
            cpuCores = hw.cores,
            ramMb = hw.ramMb,
            heapMb = Runtime.getRuntime().maxMemory() / MB,
            gpu = gpu,
            gpuDriver = gpuDriver,
            gpus = hw.gpus,
            server = window.server,
            width = settings?.width,
            height = settings?.height,
            fullscreen = settings?.fullscreen,
            gcCount = window.gcCount,
            gcMillis = window.gcMillis,
            renderDistance = settings?.renderDistance,
            maxFps = settings?.maxFps,
            vsync = settings?.vsync,
            shaders = window.shaders,
            afk = window.afk,
            spikes = window.spikes,
            modCount = modCount,
            packHash = packHash,
            mods = if (modsSent) null else mods,
            seconds = window.seconds,
            frames = window.frames,
            avgFps = window.avgFps,
            medianFps = window.medianFps,
            low1Fps = window.low1Fps,
            low01Fps = window.low01Fps,
        )
        runCatching {
            val response = PolyPlusClient.HTTP.postAuthorized("${PolyPlusConfig.apiUrl}/account/perf") {
                contentType(ContentType.Application.Json)
                setBody(report)
            }
            if (response.status.isSuccess()) modsSent = true
            else logger.debug("Performance report rejected: {}", response.status)
        }.onFailure { logger.debug("Could not send performance report", it) }
    }

    private const val MB = 1024L * 1024L

    @Serializable
    private class PerfReport(
        @SerialName("client_version") val clientVersion: String,
        @SerialName("minecraft_version") val minecraftVersion: String,
        val loader: String,
        val os: String,
        @SerialName("os_version") val osVersion: String?,
        @SerialName("java_version") val javaVersion: String?,
        val cpu: String?,
        @SerialName("cpu_cores") val cpuCores: Int,
        @SerialName("ram_mb") val ramMb: Long?,
        @SerialName("heap_mb") val heapMb: Long,
        val gpu: String?,
        @SerialName("gpu_driver") val gpuDriver: String?,
        val gpus: List<String>?,
        val server: String?,
        val width: Int?,
        val height: Int?,
        val fullscreen: Boolean?,
        @SerialName("gc_count") val gcCount: Int?,
        @SerialName("gc_millis") val gcMillis: Int?,
        @SerialName("render_distance") val renderDistance: Int?,
        @SerialName("max_fps") val maxFps: Int?,
        val vsync: Boolean?,
        val shaders: Boolean?,
        val afk: Map<String, Int>?,
        val spikes: LagSpikes.Report?,
        @SerialName("mod_count") val modCount: Int,
        @SerialName("pack_hash") val packHash: String,
        val mods: Map<String, String>?,
        val seconds: Double,
        val frames: Int,
        @SerialName("avg_fps") val avgFps: Double,
        @SerialName("median_fps") val medianFps: Double,
        @SerialName("low1_fps") val low1Fps: Double,
        @SerialName("low01_fps") val low01Fps: Double,
    )
}
