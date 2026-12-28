package org.polyfrost.polyplus.client.apollo

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.TitleScreen
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloReplies
import org.polyfrost.polyplus.server.apollo.Transfer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

//? if >= 1.21.8 {
import net.minecraft.client.multiplayer.ClientLevel
//?}
//? if > 1.8.9 {
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
//?} else {
/*import net.minecraft.client.multiplayer.ServerData as ServerData
*///?}

/**
 * Apollo transfer module. A ping request pings the listed servers and answers with the results. A transfer request
 * to a valid address is accepted at once, like Lunar Client: the client leaves the server and opens a plain connection
 * to the target.
 */
object ApolloTransfer {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    private const val PING_TIMEOUT_MS = 3000

    /** Goes up when a session ends, so a late ping result never reaches the next server. */
    @Volatile
    private var session = 0
    private const val MAX_PING_THREADS = 20

    // a lookup or socket can outlive its timeout, so a server sending many requests must not get a thread for each
    private val pings = ThreadPoolExecutor(0, MAX_PING_THREADS, 60, TimeUnit.SECONDS, SynchronousQueue()) { Thread(it, "PolyPlus Apollo ping").apply { isDaemon = true } }

    fun initialize() {
        ApolloFeatures.onReset { session++ }
        ApolloFeatures.on<Transfer.PingRequest> { request ->
            val askedIn = session
            val pings = ServerPinger.plan(request.servers).map { (server, ping) ->
                val timedOut = ApolloReplies.PingResult(server, null)
                if (!ping) return@map CompletableFuture.completedFuture(timedOut)
                try {
                    CompletableFuture.supplyAsync({ ApolloReplies.PingResult(server, ServerPinger.ping(server, PING_TIMEOUT_MS)) }, pings)
                        .completeOnTimeout(timedOut, PING_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
                } catch (_: RejectedExecutionException) {
                    CompletableFuture.completedFuture(timedOut)
                }
            }
            CompletableFuture.allOf(*pings.toTypedArray()).thenRun {
                val results = pings.map { it.join() }
                ClientPlatform.runOnMain {
                    val json = ApolloBridge.handlingJson
                    if (askedIn == session) ApolloBridge.reply(json, ApolloReplies.pingResponse(request.requestId, results, json))
                }
            }
        }
        ApolloFeatures.on<Transfer.TransferRequest> { request ->
            val json = ApolloBridge.handlingJson
            //? if > 1.8.9 {
            // vanilla swaps a bad address for server.invalid and drops the current connection
            if (!ServerAddress.isValidAddress(request.server) || ServerAddress.parseString(request.server).port !in 1..65535) {
                ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, false, json))
                return@on
            }
            val server = request.server
            //?} else {
            /*val server = legacyAddress(request.server)
            if (server == null) {
                ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, false, json))
                return@on
            }
            *///?}
            ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, true, json))
            ClientPlatform.runOnMain {
                runCatching { connect(server) }.onFailure { LOGGER.error("Could not transfer to {}", server, it) }
            }
        }
    }

    //? if = 1.8.9 {
    /*// host:port with an IPv6 host bracketed, so vanilla parses it as checked here; null when the address is bad
    private fun legacyAddress(address: String): String? {
        val trimmed = address.trim()
        val host: String
        val portText: String
        when {
            trimmed.startsWith("[") -> {
                val end = trimmed.indexOf(']')
                if (end < 0) return null
                val rest = trimmed.substring(end + 1)
                if (rest.isNotEmpty() && !rest.startsWith(":")) return null
                host = trimmed.substring(1, end)
                portText = rest.removePrefix(":")
            }
            trimmed.count { it == ':' } == 1 -> {
                host = trimmed.substringBefore(':')
                portText = trimmed.substringAfter(':')
            }
            else -> {
                host = trimmed
                portText = ""
            }
        }
        val port = if (portText.isEmpty()) 25565 else portText.toIntOrNull() ?: return null
        if (host.isBlank() || port !in 1..65535) return null
        return if (':' in host) "[$host]:$port" else "$host:$port"
    }
    *///?}

    private fun connect(server: String) {
        val mc = Minecraft.getInstance()
        // Lunar Client quits the server, then opens a plain connection, on every version
        //? if >= 1.21.8 {
        mc.level?.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE)
        mc.disconnectWithProgressScreen()
        //?} else if > 1.8.9 {
        /*mc.level?.disconnect()
        mc.disconnect()
        *///?}
        //? if > 1.8.9 {
        ConnectScreen.startConnecting(TitleScreen(), mc, ServerAddress.parseString(server), ServerData(server, server, ServerData.Type.OTHER), false, null)
        //?} else {
        /*mc.level?.disconnect()
        mc.setWorld(null)
        ClientPlatform.setScreen(ConnectScreen(TitleScreen(), mc, ServerData(server, server, false)))
        *///?}
    }
}
