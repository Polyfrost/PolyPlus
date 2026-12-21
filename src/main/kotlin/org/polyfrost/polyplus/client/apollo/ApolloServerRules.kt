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
    @Volatile private var rulesReceived = false
    @Volatile private var antiPortalTrapsRule = true

    /** On by default as in Apollo, but only once an Apollo server sent its server rules. 1.8.9 only. */
    @JvmStatic val antiPortalTraps get() = rulesReceived && antiPortalTrapsRule
    private val brightness = Override("override-brightness", "brightness", 1, 10_000, 50)
    private val nametagRenderDistance = Override("override-nametag-render-distance", "nametag-render-distance", 1, 96, 64)
    private val maxChatLength = Override("override-max-chat-length", "max-chat-length", 1, 256, 256)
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
        rulesReceived = false
        antiPortalTrapsRule = true
        brightness.reset()
        nametagRenderDistance.reset()
        maxChatLength.reset()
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
        rulesReceived = true
        val p = options.properties
        p.bool("competitive-game")?.let { competitiveGame = it }
        p["competitive-commands"]?.let { commands -> competitiveCommands = (commands as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }?.take(64) ?: competitiveCommands }
        p.bool("disable-shaders")?.let { disableShaders = it }
        p.bool("disable-chunk-reloading")?.let { disableChunkReloading = it }
        p.bool("disable-broadcasting")?.let { disableBroadcasting = it }
        p.bool("anti-portal-traps")?.let { antiPortalTrapsRule = it }
        p.bool("crystal-optimizer")?.let { crystalOptimizer = it }
        brightness.apply(p)
        nametagRenderDistance.apply(p)
        maxChatLength.apply(p)
        onChanged()
    }

    /**
     * "override-x" turns the value on or off; "x" sets it. The two can arrive in separate messages, in either order.
     * Values outside Apollo's range are clamped.
     */
    private class Override(private val flag: String, private val key: String, private val min: Int, private val max: Int, private val default: Int) {
        @Volatile private var enabled = false
        @Volatile private var value = default

        fun get(): Int? = if (enabled) value else null

        fun apply(p: Map<String, JsonElement>) {
            (p[key] as? JsonPrimitive)?.doubleOrNull?.let { value = it.toInt().coerceIn(min, max) }
            p.bool(flag)?.let { enabled = it }
        }

        fun reset() {
            enabled = false
            value = default
        }
    }

    private fun Map<String, JsonElement>.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    fun nametagDistance(): Double = nametagRenderDistance.get()?.toDouble() ?: DEFAULT_NAMETAG_DISTANCE

    /** The server's nametag distance in blocks, or [vanilla] when it set none. */
    @JvmStatic
    fun nametagDistance(vanilla: Double): Double = nametagRenderDistance.get()?.toDouble() ?: vanilla

    /** Like [nametagDistance] but squared, for vanilla's squared-distance checks. */
    @JvmStatic
    fun nametagDistanceSquared(vanilla: Double): Double = nametagRenderDistance.get()?.let { it.toDouble() * it } ?: vanilla

    /** Brightness as a gamma value: Apollo's percent (50 = vanilla "Moody"..."Bright" range) over 100. */
    @JvmStatic
    fun gamma(): Double? = brightness.get()?.let { it / 100.0 }

    @JvmStatic
    fun chatLength(): Int = maxChatLength.get() ?: DEFAULT_MAX_CHAT_LENGTH

    /** True when [command] (with or without the slash) is one the server marked as leaving a competitive game. */
    @JvmStatic
    fun isCompetitiveCommand(command: String): Boolean {
        if (!competitiveGame) return false
        val name = "/" + command.removePrefix("/").substringBefore(' ').lowercase()
        return competitiveCommands.any { it.lowercase() == name }
    }
}
