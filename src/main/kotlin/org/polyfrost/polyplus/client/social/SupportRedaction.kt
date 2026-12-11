package org.polyfrost.polyplus.client.social

import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.SupportApi
import org.polyfrost.polyplus.client.network.http.responses.SupportRedactionRules
import java.io.File
import java.util.regex.Matcher
import java.util.regex.Pattern

object SupportRedaction {
    private val LOGGER = LogManager.getLogger("polyplus/support-redaction")

    private class Compiled(val version: String, val rules: List<Pair<Pattern, String>>)

    @Volatile
    private var compiled: Compiled? = null

    private val cacheFile: File
        get() = File(FabricLoader.getInstance().gameDir.toFile(), "polyplus/support/redaction-rules.json")

    val version: String? get() = current()?.version

    suspend fun refresh() {
        SupportApi.redactionRules()
            .onSuccess { rules ->
                if (compiled?.version == rules.version) return@onSuccess
                compile(rules)?.let { fresh ->
                    compiled = fresh
                    store(rules)
                }
            }
            .onFailure { LOGGER.warn("Couldn't fetch the support redaction rules", it) }
    }

    suspend fun ready(): Boolean {
        if (current() == null) refresh()
        return current() != null
    }

    fun apply(text: String): String {
        val set = current() ?: error("No support redaction rules are loaded")
        var out = text
        for ((pattern, replacement) in set.rules) {
            out = pattern.matcher(out).replaceAll(replacement)
        }
        return out
    }

    private fun current(): Compiled? {
        compiled?.let { return it }
        val cached = runCatching {
            cacheFile.takeIf { it.isFile }?.readText()?.let { PolyPlusClient.JSON.decodeFromString(SupportRedactionRules.serializer(), it) }
        }.getOrNull() ?: return null
        return compile(cached)?.also { compiled = it }
    }

    private fun compile(rules: SupportRedactionRules): Compiled? = runCatching {
        Compiled(rules.version, rules.rules.map { Pattern.compile(it.pattern) to Matcher.quoteReplacement(it.replacement) })
    }.onFailure { LOGGER.warn("Couldn't compile the support redaction rules {}", rules.version, it) }.getOrNull()

    private fun store(rules: SupportRedactionRules) {
        runCatching {
            val file = cacheFile
            file.parentFile.mkdirs()
            file.writeText(PolyPlusClient.JSON.encodeToString(SupportRedactionRules.serializer(), rules))
        }.onFailure { LOGGER.warn("Couldn't cache the support redaction rules", it) }
    }
}
