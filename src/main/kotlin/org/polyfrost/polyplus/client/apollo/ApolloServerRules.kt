package org.polyfrost.polyplus.client.apollo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ModuleOptions

/**
 * Apollo server rules (`server_rule` module options): switches the server sets for how the client behaves. Mixins and
 * features read the values here; everything goes back to normal when the session ends.
 */
object ApolloServerRules {
    const val DEFAULT_NAMETAG_DISTANCE = 64.0
    const val DEFAULT_MAX_CHAT_LENGTH = 256
    private val DEFAULT_COMPETITIVE_COMMANDS = listOf("/server", "/servers", "/hub")

    @JvmStatic @Volatile var competitiveGame = false
    @JvmStatic @Volatile var competitiveCommands: List<String> = DEFAULT_COMPETITIVE_COMMANDS
    @JvmStatic @Volatile var disableShaders = false
    @JvmStatic @Volatile var disableChunkReloading = false
    @JvmStatic @Volatile var disableBroadcasting = false
    @JvmStatic @Volatile var antiPortalTraps = false
    @JvmStatic @Volatile var brightness: Int? = null
    @JvmStatic @Volatile var nametagRenderDistance: Int? = null
    @JvmStatic @Volatile var maxChatLength: Int? = null
    @JvmStatic @Volatile var crystalOptimizer = false

    /** Run after the rules change, so features that cache state (shaders) can react. */
    @JvmStatic
    var onChanged: () -> Unit = {}

    fun initialize() {
        ApolloFeatures.on<ModuleOptions> { if (it.module == "server_rule") apply(it) }
        ApolloFeatures.onReset {
            reset()
            onChanged()
        }
    }

    fun reset() {
        competitiveGame = false
        competitiveCommands = DEFAULT_COMPETITIVE_COMMANDS
        disableShaders = false
        disableChunkReloading = false
        disableBroadcasting = false
        antiPortalTraps = false
        brightness = null
        nametagRenderDistance = null
        maxChatLength = null
        crystalOptimizer = false
    }

    /**
     * Applies one `server_rule` settings message. A disabled module resets every rule; otherwise only the properties
     * present change, so the server can update one rule at a time.
     */
    fun apply(options: ModuleOptions) {
        if (!options.enable) {
            reset()
            onChanged()
            return
        }
        val p = options.properties
        p.bool("competitive-game")?.let { competitiveGame = it }
        p["competitive-commands"]?.let { commands -> competitiveCommands = (commands as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }?.take(64) ?: competitiveCommands }
        p.bool("disable-shaders")?.let { disableShaders = it }
        p.bool("disable-chunk-reloading")?.let { disableChunkReloading = it }
        p.bool("disable-broadcasting")?.let { disableBroadcasting = it }
        p.bool("anti-portal-traps")?.let { antiPortalTraps = it }
        p.bool("crystal-optimizer")?.let { crystalOptimizer = it }
        brightness = override(p, "override-brightness", "brightness", brightness, 1, 10_000, 50)
        nametagRenderDistance = override(p, "override-nametag-render-distance", "nametag-render-distance", nametagRenderDistance, 1, 96, 64)
        maxChatLength = override(p, "override-max-chat-length", "max-chat-length", maxChatLength, 1, 256, 256)
        onChanged()
    }

    /** "override-x" turns the value on or off; "x" sets it. Values outside Apollo's range are clamped. */
    private fun override(p: Map<String, JsonElement>, flag: String, key: String, current: Int?, min: Int, max: Int, default: Int): Int? {
        val enabled = p.bool(flag) ?: (current != null)
        if (!enabled) return null
        val value = (p[key] as? JsonPrimitive)?.doubleOrNull?.toInt() ?: current ?: default
        return value.coerceIn(min, max)
    }

    private fun Map<String, JsonElement>.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    fun nametagDistance(): Double = nametagRenderDistance?.toDouble() ?: DEFAULT_NAMETAG_DISTANCE

    /** The server's nametag distance in blocks, or [vanilla] when it set none. */
    @JvmStatic
    fun nametagDistance(vanilla: Double): Double = nametagRenderDistance?.toDouble() ?: vanilla

    /** Like [nametagDistance] but squared, for vanilla's squared-distance checks. */
    @JvmStatic
    fun nametagDistanceSquared(vanilla: Double): Double = nametagRenderDistance?.let { it.toDouble() * it } ?: vanilla

    /** Brightness as a gamma value: Apollo's percent (50 = vanilla "Moody"..."Bright" range) over 100. */
    @JvmStatic
    fun gamma(): Double? = brightness?.let { it / 100.0 }

    @JvmStatic
    fun chatLength(): Int = maxChatLength ?: DEFAULT_MAX_CHAT_LENGTH

    /** True when [command] (with or without the slash) is one the server marked as leaving a competitive game. */
    @JvmStatic
    fun isCompetitiveCommand(command: String): Boolean {
        if (!competitiveGame) return false
        val name = "/" + command.removePrefix("/").substringBefore(' ').lowercase()
        return competitiveCommands.any { it.lowercase() == name }
    }
}
