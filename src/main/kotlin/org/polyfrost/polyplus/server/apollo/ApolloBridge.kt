package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonPrimitive
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.OptionRegistry
import org.polyfrost.polyplus.server.ServerChannels
import org.polyfrost.polyplus.server.OverrideSource
import org.polyfrost.polyplus.server.ServerIntegration
import java.util.concurrent.ConcurrentHashMap
import org.polyfrost.polyplus.server.ServerCommand

object ApolloBridge {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    private const val MAX_LOGGED_TYPES = 64
    private val loggedTypes: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var handshakeSent = false
    /** Malformed messages are logged up to this many times per session, so a flood can't fill the log. */
    private const val MAX_MALFORMED_LOGS = 8
    private var malformedLogs = 0
    /** The mod settings reported to the server this session, sent again when it asks for the mod status. */
    private val reported = ConcurrentHashMap<String, JsonPrimitive>()

    fun initialize() {
        // Servers may send JSON rules as soon as they see the main channel, so it has to be announced last
        val enabled = { PolyPlusConfig.apolloEnabled }
        ServerChannels.register(ApolloProtocol.JSON_CHANNEL, enabled) { handle(it, true, ApolloProtocol::decodeJson) }
        ServerChannels.register(ApolloProtocol.CHANNEL, enabled) { handle(it, false, ApolloProtocol::decode) }
        ServerChannels.onServerRegister { channels -> if (ApolloProtocol.triggersHandshake(channels)) sendHandshake() }
        ServerIntegration.addSessionStartListener { if (!handshakeSent && ServerChannels.canSend(ApolloProtocol.CHANNEL)) sendHandshake() }
        ApolloFeatures.onReset {
            handshakeSent = false
            malformedLogs = 0
            reported.clear()
        }
        ApolloFeatures.on<ModSetting.InstalledModsRequest> {
            ApolloReplies.modSettingResponse(it.requestId, false, emptyMap(), handlingJson).forEach { page -> reply(handlingJson, page) }
        }
        ApolloFeatures.on<ModSetting.ModStatusRequest> {
            ApolloReplies.modSettingResponse(it.requestId, true, HashMap(reported), handlingJson).forEach { page -> reply(handlingJson, page) }
        }
    }

    /** Follows the player's Apollo switch while connected, so turning it on or off doesn't need a rejoin. */
    fun applySwitch() {
        val enabled = PolyPlusConfig.apolloEnabled
        if (enabled == ServerChannels.isActive(ApolloProtocol.CHANNEL)) return
        ServerChannels.applySwitches()
        if (!enabled) ServerIntegration.endApollo()
        else if (!handshakeSent && ServerChannels.canSend(ApolloProtocol.CHANNEL)) sendHandshake()
    }

    private fun sendHandshake() {
        val json = handlingJson
        handshakeSent = reply(json, ApolloProtocol.encodeHandshake(PolyPlusConstants.VERSION, PolyPlusConstants.MINECRAFT_VERSION, json)) || handshakeSent
    }

    /**
     * Whether the last Apollo message came on `apollo:json`. Like Lunar Client, everything the client sends goes on
     * that channel, and it is kept across servers.
     */
    @Volatile
    var handlingJson = false
        private set

    /** Sends a client-to-server message built by [ApolloReplies] on `lunar:apollo` or `apollo:json`. */
    fun reply(json: Boolean, message: ByteArray): Boolean =
        ServerChannels.send(if (json) ApolloProtocol.JSON_CHANNEL else ApolloProtocol.CHANNEL, message)

    private fun handle(data: ByteArray, json: Boolean, decoder: (ByteArray, Collection<String>) -> ApolloProtocol.Decoded) {
        handlingJson = json
        val decoded = try {
            decoder(data, OptionRegistry.keys())
        } catch (e: Exception) {
            if (malformedLogs < MAX_MALFORMED_LOGS) {
                malformedLogs++
                LOGGER.warn("Dropping malformed Apollo message ({} bytes): {}", data.size, e.toString())
            }
            return
        }
        val commands = decoded.commands
        if (commands == null) {
            if (loggedTypes.size < MAX_LOGGED_TYPES && loggedTypes.add(decoded.type)) LOGGER.debug("Ignoring Apollo message {}", decoded.type)
            return
        }
        commands.forEach { ServerIntegration.dispatch(OverrideSource.APOLLO, it) }
        reportModSettings(commands, json)
    }

    /**
     * Tells the server which values the client now uses for the mod settings it just changed, as Lunar Client does;
     * Apollo's status API and its option update event depend on it. Only options PolyPlus really applies are
     * reported, so the server never sees a value nothing here uses; combat options belong to another module.
     */
    private fun reportModSettings(commands: List<ServerCommand>, json: Boolean) {
        val values = ApolloReplies.modSettingValues(commands) { key ->
            OptionRegistry.bindings(key).firstOrNull()?.let { runCatching { it.serverValue() }.getOrNull() }
        }
        if (values.isEmpty()) return
        reported += values
        reply(json, ApolloReplies.modSettings(values, json))
    }
}
