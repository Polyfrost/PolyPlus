@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.features

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.ModCardOrder
import org.polyfrost.oneconfig.api.ui.v1.ModSortMode
import org.polyfrost.oneconfig.api.ui.v1.ModSortModes
import org.polyfrost.oneconfig.internal.ui.api.ConfigData
import org.polyfrost.oneconfig.internal.ui.api.ConfigRegistry
import org.polyfrost.oneconfig.internal.ui.api.ModFavorites
import org.polyfrost.oneconfig.internal.ui.api.modCardGroupRank
import org.polyfrost.oneconfig.internal.ui.components.asRenderText
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.libs.ktor.client.request.get
import org.polyfrost.polyplus.libs.ktor.client.statement.bodyAsText
import org.polyfrost.polyplus.libs.ktor.http.isSuccess
import org.polyfrost.polyplus.privacy.PrivacyConsent
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

object DefaultModOrder {
    private val logger = LogManager.getLogger("PolyPlus/DefaultModOrder")

    private const val RESOURCE = "/assets/polyplus/mod-order"
    private const val FILE_NAME = "mod-order"
    private const val CACHE_FILE_NAME = "polyplus-mod-order.txt"
    private const val REMOTE_URL = "https://data-v2.polyfrost.org/oneclient/mod-order.txt"
    private val CARD_ID = Regex("[A-Za-z0-9_.:/-]+")

    private const val ORDER_SEED = "239252252"

    private const val HUD_CARD_PREFIX = "oneconfig.hud:"

    private const val RECOMMENDED_MODE = "polyplus:recommended"

    val recommendedMode = ModSortMode(
        RECOMMENDED_MODE,
        "star",
        "Recommended order",
        "This wipes your existing mod order, including any mods you dragged around.",
        "Wipe and switch",
    ) { select(alphabetical = false) }

    fun alphabetical(): Boolean = ModSortModes.currentId() == ModSortModes.ALPHABETICAL

    fun select(alphabetical: Boolean) {
        ModSortModes.select(modeId(alphabetical))
        PolyPlusConfig.alphabeticalModOrder = alphabetical
        PolyPlusConfig.save()
        apply()
    }

    private fun modeId(alphabetical: Boolean) = if (alphabetical) ModSortModes.ALPHABETICAL else RECOMMENDED_MODE

    private fun syncSortMode() {
        val firstSync = !PolyPlusConfig.modSortModeSynced
        if (firstSync) {
            if (ModSortModes.currentId() == ModSortModes.CUSTOM) {
                if (PolyPlusConfig.alphabeticalModOrder && readOrder(orderFile()).isNotEmpty()) {
                    PolyPlusConfig.modOrderSeed = ORDER_SEED
                } else {
                    ModSortModes.select(modeId(PolyPlusConfig.alphabeticalModOrder))
                }
            }
            PolyPlusConfig.modSortModeSynced = true
        }
        val alphabetical = alphabetical()
        if (!firstSync && PolyPlusConfig.alphabeticalModOrder == alphabetical) return
        PolyPlusConfig.alphabeticalModOrder = alphabetical
        PolyPlusConfig.save()
    }

    @Volatile
    private var defaults: List<String>? = null

    fun preview(alphabetical: Boolean): List<ConfigData> {
        val order = if (alphabetical) emptyList() else defaultOrder()
        return ConfigRegistry.modCardConfigs.sortedWith(
            compareBy<ConfigData> { modCardGroupRank(it.id) }
                .thenByDescending { ModFavorites.isFavorite(it.id) }
                .thenBy { order.indexOf(it.id) }
                .thenBy { it.id.startsWith(HUD_CARD_PREFIX) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title.asRenderText() },
        )
    }

    fun apply() {
        val path = orderFile()
        runCatching { Files.deleteIfExists(path) }.onFailure { logger.error("Could not delete {}", path, it) }
        initialize()
        refreshOneConfig()
    }

    private fun refreshOneConfig() {
        ModCardOrder.replace(readOrder(orderFile()))
    }

    fun initialize() {
        syncSortMode()
        if (PolyPlusConfig.alphabeticalModOrder) return

        val defaults = defaultOrder()
        if (defaults.isEmpty()) {
            logger.warn("Default mod order is missing or empty, leaving OneConfig's order alone")
            return
        }

        val path = orderFile()
        val current = readOrder(path)
        val reseed = PolyPlusConfig.modOrderSeed != ORDER_SEED
        val merged = merge(current, defaults).let { if (reseed) realign(it, defaults) else it }

        if (reseed) {
            PolyPlusConfig.modOrderSeed = ORDER_SEED
            PolyPlusConfig.save()
        }
        if (merged == current) return

        write(path, merged)
        logger.info("Updated the mod order in {} ({} new entries)", path, merged.size - current.size)
    }

    internal fun realign(current: List<String>, defaults: List<String>): List<String> {
        val known = defaults.toSet()
        val slots = current.indices.filter { current[it] in known }
        val ordered = defaults.filter { it in current }
        if (slots.size != ordered.size) return current

        val result = current.toMutableList()
        slots.forEachIndexed { i, slot -> result[slot] = ordered[i] }
        return result
    }

    internal fun merge(current: List<String>, defaults: List<String>): List<String> {
        if (current.isEmpty()) return defaults

        val result = current.toMutableList()
        defaults.forEachIndexed { index, id ->
            if (id in result) return@forEachIndexed

            val after = defaults.take(index).asReversed().firstNotNullOfOrNull { previous ->
                result.indexOf(previous).takeIf { it >= 0 }?.plus(1)
            }
            val before = after ?: defaults.drop(index + 1).firstNotNullOfOrNull { next ->
                result.indexOf(next).takeIf { it >= 0 }
            }
            result.add(before ?: result.size, id)
        }
        return result
    }

    /** The order from DataStorage, falling back to the copy baked into the jar at build time. */
    internal fun defaultOrder(): List<String> =
        defaults ?: readOrder(cacheFile()).ifEmpty { bundledOrder() }.also { defaults = it }

    /** Fetches the latest order so new pack mods get a slot without a PolyPlus update. */
    fun refresh() {
        if (!PrivacyConsent.allowsOnlineServices()) return
        PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
            runCatching {
                val response = PolyPlusClient.HTTP.get(REMOTE_URL)
                check(response.status.isSuccess()) { "HTTP ${response.status}" }
                // merge never drops ids, so a bad response (an HTML error page) would stick in every user's order
                response.bodyAsText().lines().clean().also { ids ->
                    check(ids.isNotEmpty() && ids.all(CARD_ID::matches)) { "not a mod order" }
                }
            }.onSuccess { remote ->
                if (remote == defaultOrder()) return@onSuccess
                write(cacheFile(), remote)
                ClientPlatform.runOnMain {
                    defaults = remote
                    logger.info("Fetched a new mod order ({} entries)", remote.size)
                    AdvancedModCards.initialize()
                    if (alphabetical()) return@runOnMain
                    val current = ModCardOrder.current()
                    val merged = merge(current, remote)
                    if (current.isNotEmpty() && merged != current) ModCardOrder.replace(merged)
                }
            }.onFailure { logger.warn("Could not fetch the mod order from {}", REMOTE_URL, it) }
        }
    }

    private fun bundledOrder(): List<String> =
        runCatching {
            javaClass.getResourceAsStream(RESOURCE)
                ?.bufferedReader(StandardCharsets.UTF_8)
                ?.use { it.readLines() }
                .orEmpty()
                .clean()
        }.onFailure { logger.error("Could not read the bundled mod order", it) }.getOrDefault(emptyList())

    private fun readOrder(path: Path): List<String> =
        runCatching {
            if (Files.exists(path)) Files.readAllLines(path, StandardCharsets.UTF_8).clean() else emptyList()
        }.onFailure { logger.error("Could not read {}", path, it) }.getOrDefault(emptyList())

    private fun List<String>.clean(): List<String> = map(String::trim).filter(String::isNotEmpty).distinct()

    private fun write(path: Path, order: List<String>) {
        runCatching {
            Files.createDirectories(path.parent)
            Files.write(path, order.joinToString("\n").toByteArray(StandardCharsets.UTF_8))
        }.onFailure { logger.error("Could not write {}", path, it) }
    }

    private fun orderFile(): Path = configFolder().resolve(FILE_NAME)

    private fun cacheFile(): Path = configFolder().resolve(CACHE_FILE_NAME)

    private fun configFolder(): Path =
        runCatching { ConfigManager.internal().folder }.getOrElse { Paths.get("oneconfig") }
}
