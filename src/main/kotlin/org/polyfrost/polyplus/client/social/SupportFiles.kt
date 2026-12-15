package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.client.network.http.SupportApi
import org.polyfrost.polyplus.client.network.http.SupportApiException
import org.polyfrost.polyplus.client.network.http.responses.SupportLimits
import org.polyfrost.polyplus.client.network.http.responses.SupportUploadRequest
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import java.io.File

object SupportFiles {
    private const val MAX_SCREENSHOTS = 60
    const val CONNECTION_HINT = "Check your connection and try again."

    enum class Kind(val wire: String) { LOG("log"), CRASH_REPORT("crash_report"), SCREENSHOT("screenshot"), FILE("file") }

    data class PickedFile(
        val name: String,
        val kind: Kind,
        val source: File?,
        val generated: String? = null,
        val parts: List<PickedFile> = emptyList(),
    ) {
        val sizeBytes: Long get() = when {
            parts.isNotEmpty() -> parts.sumOf { it.sizeBytes }
            else -> generated?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: source?.length() ?: 0L
        }
        val text: Boolean get() = kind != Kind.SCREENSHOT
    }

    sealed interface UploadResult {
        data class Done(val id: String) : UploadResult

        data class TooBig(val name: String, val message: String) : UploadResult

        data class Failed(val name: String, val message: String) : UploadResult
    }

    private val gameDir: File get() = FabricLoader.getInstance().gameDir.toFile()

    fun latestLog(): PickedFile? = File(gameDir, "logs/latest.log").takeIf { it.isFile }?.let { PickedFile("latest.log", Kind.LOG, it) }

    fun newestCrashReport(): PickedFile? = newest(File(gameDir, "crash-reports")) { it.extension == "txt" }
        ?.let { PickedFile(it.name, Kind.CRASH_REPORT, it) }

    fun newestHsErr(): PickedFile? = newest(gameDir) { it.name.startsWith("hs_err_pid") && it.extension == "log" }
        ?.let { PickedFile(it.name, Kind.CRASH_REPORT, it) }

    fun launcherLogs(maxFiles: Int = SupportLimits.DEFAULT_FILES): PickedFile? {
        val dir = LauncherEnvironment.launcherDir?.let { File(it, "logs") }?.takeIf { it.isDirectory } ?: return null
        val files = dir.listFiles { file -> file.isFile && (file.extension == "log" || file.extension == "txt") }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .take(maxFiles.coerceAtLeast(1))
            .map { PickedFile(it.name, Kind.LOG, it) }
        if (files.isEmpty()) return null
        return PickedFile("OneClient logs", Kind.LOG, dir, parts = files)
    }

    fun modList(): PickedFile {
        val text = runCatching {
            FabricLoader.getInstance().allMods
                .filter { it.containingMod.isEmpty }
                .sortedBy { it.metadata.id }
                .joinToString("\n") { "${it.metadata.id} ${it.metadata.version.friendlyString} (${it.metadata.name})" }
        }.getOrDefault("")
        return PickedFile("mods.txt", Kind.FILE, null, text)
    }

    fun screenshots(): List<File> {
        val dir = File(gameDir, "screenshots").takeIf { it.isDirectory } ?: return emptyList()
        return dir.listFiles { file -> file.isFile && file.extension.lowercase() in setOf("png", "jpg", "jpeg") }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .take(MAX_SCREENSHOTS)
    }

    fun screenshot(file: File): PickedFile = PickedFile(file.name, Kind.SCREENSHOT, file)

    fun forRequest(kind: String): PickedFile? = when (kind) {
        "latest_log" -> latestLog()
        "crash_report" -> newestCrashReport()
        "hs_err" -> newestHsErr()
        "launcher_log" -> launcherLogs()
        "mod_list" -> modList()
        else -> null
    }

    fun closestTo(kind: String): PickedFile? = when (kind) {
        "crash_report" -> newestHsErr() ?: latestLog()
        "hs_err" -> newestCrashReport() ?: latestLog()
        "launcher_log" -> latestLog()
        else -> latestLog()
    }

    fun tooBig(file: PickedFile, limits: SupportLimits): Boolean = file.sizeBytes > limits.maxFileBytes

    fun tooBigMessage(name: String): String =
        "$name is too big to send from the game. Open this ticket in Discord and attach it there."

    suspend fun upload(file: PickedFile): UploadResult = withContext(Dispatchers.IO) {
        if (file.text && !SupportRedaction.ready()) {
            return@withContext UploadResult.Failed(file.name, "PolyPlus couldn't check ${file.name} for private details, so it wasn't sent. $CONNECTION_HINT")
        }
        val bytes = runCatching { read(file) }.getOrElse {
            return@withContext UploadResult.Failed(file.name, "PolyPlus couldn't read it. Try again in a moment.")
        }
        val request = SupportUploadRequest(
            kind = file.kind.wire,
            fileName = uploadName(file.name),
            contentType = contentType(file.name),
            sizeBytes = bytes.size.toLong(),
            redactionVersion = if (file.text) SupportRedaction.version else null,
        )
        val upload = SupportApi.createUpload(request).getOrElse { error ->
            val api = error as? SupportApiException
            return@withContext if (api?.code == "too_big") {
                UploadResult.TooBig(file.name, api.playerMessage ?: tooBigMessage(file.name))
            } else {
                UploadResult.Failed(file.name, api?.playerMessage ?: CONNECTION_HINT)
            }
        }
        SupportApi.uploadBytes(upload, bytes).fold(
            onSuccess = { UploadResult.Done(upload.id) },
            onFailure = { UploadResult.Failed(file.name, CONNECTION_HINT) },
        )
    }

    private fun read(file: PickedFile): ByteArray {
        if (!file.text) return file.source!!.readBytes()
        val raw = file.generated ?: file.source!!.readText(Charsets.UTF_8)
        return SupportRedaction.apply(raw).toByteArray(Charsets.UTF_8)
    }

    fun uploadName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpeg" -> name.substringBeforeLast('.') + ".jpg"
        "log", "txt", "json", "png", "jpg", "webp", "gif" -> name
        else -> "$name.txt"
    }

    private fun contentType(name: String): String = when (uploadName(name).substringAfterLast('.').lowercase()) {
        "png" -> "image/png"
        "jpg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "json" -> "application/json"
        else -> "text/plain"
    }

    private fun newest(dir: File, filter: (File) -> Boolean): File? =
        dir.takeIf { it.isDirectory }?.listFiles { file -> file.isFile && filter(file) }?.maxByOrNull { it.lastModified() }
}
