package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.gui.copyToClipboard
import org.polyfrost.polyplus.client.network.http.SupportApi
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import java.io.File
import java.io.RandomAccessFile

object SupportRepository {
    private val LOGGER = LogManager.getLogger()

    // mclo.gs rejects logs over 10 MiB or 25k lines
    internal const val MAX_LOG_BYTES = 8L * 1024 * 1024
    internal const val MAX_LOG_LINES = 25_000
    internal const val MAX_UPLOAD_BYTES = 10L * 1024 * 1024 - 64

    private const val SECRET_KEY = """[\w-]{0,32}(?:token|secret|password|passwd|api[_-]?key|session)[\w-]{0,32}"""

    // Best-effort only: mclo.gs scrubs IPs and some tokens server-side, but the upload itself leaves the machine.
    // Matches start only at token starts with bounded quantifiers, so an 8 MiB log can't backtrack quadratically.
    private val REDACTIONS = listOf(
        Regex("""(?<![\w-])eyJ[\w-]{1,8192}\.[\w-]{1,8192}\.[\w-]{1,8192}""") to "<token>",
        Regex("""(?i)(authorization["']?[ \t]{0,8}[:=][ \t]{0,8}).+""") to "$1<redacted>",
        Regex("""(?i)((?:(?<![\w-])--(?:$SECRET_KEY|xuid|clientId)|bearer)(?:[ \t]{1,8}|=)).*""") to "$1<redacted>",
        Regex("""(?i)((?<![\w-])$SECRET_KEY["']?[ \t]{0,8}[:=][ \t]{0,8}).*""") to "$1<redacted>",
        Regex("""(?<![\w.+-])[\w.+-]{1,64}@(?:[\w-]{1,63}\.){1,8}[A-Za-z]{2,24}\b""") to "<email>",
    )

    private val _uploading = MutableStateFlow(false)
    val uploading = _uploading.asStateFlow()

    fun open(onOpen: (Int) -> Unit) = PolyPlusClient.SCOPE.launch {
        val identity = ChatIdentity.selfId()
        SupportApi.open()
            .onSuccess { summary ->
                if (ChatIdentity.selfId() != identity) return@onSuccess
                GroupsRepository.upsertGroup(summary)
                onOpen(summary.id)
            }
            .onFailure {
                LOGGER.error("Failed to open Support chat", it)
                SocialErrors.emit("Couldn't open Support", it)
            }
    }

    fun attachLatestLog(groupId: Int) {
        if (!_uploading.compareAndSet(expect = false, update = true)) return
        val identity = ChatIdentity.selfId()
        PolyPlusClient.SCOPE.launch {
            try {
                val file = File(FabricLoader.getInstance().gameDir.toFile(), "logs/latest.log")
                runSuspendCatching { withContext(Dispatchers.IO) { readTail(file) } }
                    .mapCatching { SupportApi.uploadLog(it).getOrThrow() }
                    .onSuccess { url ->
                        val fallback = { cause: Throwable? ->
                            LOGGER.error("Failed to post log link", cause)
                            ClientPlatform.runOnMain { copyToClipboard(url) }
                            SocialErrors.emit("Couldn't post the log link, copied it instead: $url")
                        }
                        // the group belongs to the initiating identity; sending as another would be rejected or misattributed
                        if (ChatIdentity.selfId() != identity) fallback(null)
                        else GroupsRepository.sendMessage(groupId, url) { fallback(it) }
                    }
                    .onFailure {
                        LOGGER.error("Failed to upload latest.log", it)
                        SocialErrors.emit("Couldn't upload latest.log: ${it.message ?: it.javaClass.simpleName}")
                    }
            } finally {
                _uploading.value = false
            }
        }
    }

    internal fun readTail(file: File): String = RandomAccessFile(file, "r").use { raf ->
        val length = raf.length()
        val start = (length - MAX_LOG_BYTES).coerceAtLeast(0)
        raf.seek(start)
        val bytes = ByteArray((length - start).toInt()).also(raf::readFully)
        fitUpload(redact(trim(String(bytes, Charsets.UTF_8), partialFirstLine = start > 0)))
    }

    internal fun redact(
        text: String,
        home: String? = System.getProperty("user.home"),
        user: String? = System.getProperty("user.name"),
        player: String? = runCatching { ClientPlatform.localPlayerName() }.getOrNull(),
    ): String {
        var out = REDACTIONS.fold(text) { acc, (pattern, replacement) -> pattern.replace(acc, replacement) }
        if (!home.isNullOrBlank() && home.length > 1) {
            for (variant in setOf(home, home.replace('\\', '/'))) out = out.replace(variant, "<home>", ignoreCase = true)
        }
        // short names like "a" or "pc" would shred unrelated words
        for ((name, placeholder) in listOf(user to "<user>", player to "<player>")) {
            if (name == null || name.length < 3) continue
            out = Regex("""(?<![\w])${Regex.escape(name)}(?![\w])""", RegexOption.IGNORE_CASE).replace(out, placeholder)
        }
        return out
    }

    internal fun trim(text: String, partialFirstLine: Boolean = false): String {
        val lines = text.lines().let { if (partialFirstLine) it.drop(1) else it }
        return lines.takeLast(MAX_LOG_LINES).joinToString("\n")
    }

    internal fun fitUpload(text: String): String {
        val lines = text.lines().filter { formEncodedSize(it) + 3 <= MAX_UPLOAD_BYTES }
        var size = 0L
        val keep = lines.asReversed().takeWhile { size += formEncodedSize(it) + 3; size <= MAX_UPLOAD_BYTES }.size
        return lines.takeLast(keep).joinToString("\n")
    }

    internal fun formEncodedSize(text: String): Long = text.toByteArray(Charsets.UTF_8).sumOf { b ->
        val c = b.toInt().toChar()
        if (b >= 0 && (c.isLetterOrDigit() || c in "*-._ ")) 1L else 3L
    }
}
