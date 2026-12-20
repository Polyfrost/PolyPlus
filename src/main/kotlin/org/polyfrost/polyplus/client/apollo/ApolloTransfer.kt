package org.polyfrost.polyplus.client.apollo

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloReplies
import org.polyfrost.polyplus.server.apollo.Transfer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
//?} else {
/*import net.minecraft.client.gui.screen.ConfirmScreen
import net.minecraft.client.gui.screen.ConfirmationListener
import net.minecraft.client.options.ServerListEntry as ServerData
import org.lwjgl.input.Keyboard
*///?}

/**
 * Apollo transfer module. A ping request pings the listed servers and answers with the results; a transfer
 * request asks the player first, answers, and connects to the new server if they agree.
 */
object ApolloTransfer {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    private const val PING_TIMEOUT_MS = 5000
    private const val MAX_PENDING_PINGS = 4
    private val pendingPings = AtomicInteger()

    /** Goes up when a session ends, so a late ping result never reaches the next server. */
    @Volatile
    private var session = 0
    private val pool = Executors.newCachedThreadPool { Thread(it, "PolyPlus Apollo ping").apply { isDaemon = true } }

    fun initialize() {
        ApolloFeatures.onReset { session++ }
        ApolloFeatures.on<Transfer.PingRequest> { request ->
            if (pendingPings.incrementAndGet() > MAX_PENDING_PINGS) {
                pendingPings.decrementAndGet()
                return@on
            }
            val json = ApolloBridge.handlingJson
            val askedIn = session
            val pings = request.servers.map { server ->
                CompletableFuture.supplyAsync({ ApolloReplies.PingResult(server, ServerPinger.ping(server, PING_TIMEOUT_MS)) }, pool)
            }
            CompletableFuture.allOf(*pings.toTypedArray()).whenComplete { _, _ -> pendingPings.decrementAndGet() }.thenRun {
                val results = pings.map { it.join() }
                ClientPlatform.runOnMain { if (askedIn == session) ApolloBridge.reply(json, ApolloReplies.pingResponse(request.requestId, results, json)) }
            }
        }
        ApolloFeatures.on<Transfer.TransferRequest> { request ->
            val json = ApolloBridge.handlingJson
            ClientPlatform.runOnMain { confirm(request, json) }
        }
    }

    private fun confirm(request: Transfer.TransferRequest, json: Boolean) {
        val previous = ClientPlatform.currentScreen()
        val title = Component.translatable("polyplus.apollo.transfer.title")
        val message = Component.translatable("polyplus.apollo.transfer.message", request.server)
        //? if > 1.8.9 {
        ClientPlatform.setScreen(ConfirmScreen({ accepted -> answer(request, json, accepted, previous) }, title, message))
        //?} else {
        /*val listener = ConfirmationListener { accepted, _ -> answer(request, json, accepted, previous) }
        ClientPlatform.setScreen(object : ConfirmScreen(listener, title.string, message.string, 0) {
            // vanilla closes the screen on Escape without telling the listener
            override fun keyPressed(chr: Char, key: Int) {
                if (key == Keyboard.KEY_ESCAPE) listener.confirmResult(false, 0) else super.keyPressed(chr, key)
            }
        })
        *///?}
    }

    private fun answer(request: Transfer.TransferRequest, json: Boolean, accepted: Boolean, previous: Screen?) {
        ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, accepted, json))
        if (!accepted) {
            ClientPlatform.setScreen(previous)
            return
        }
        runCatching { connect(request.server) }.onFailure {
            LOGGER.error("Could not transfer to {}", request.server, it)
            ClientPlatform.setScreen(previous)
        }
    }

    private fun connect(server: String) {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        // the same steps vanilla takes for a server transfer packet
        mc.connection?.connection?.let {
            it.disconnect(Component.translatable("disconnect.transfer"))
            it.setReadOnly()
            it.handleDisconnection()
        }
        ConnectScreen.startConnecting(TitleScreen(), mc, ServerAddress.parseString(server), ServerData(server, server, ServerData.Type.OTHER), false, null)
        //?} else {
        /*mc.world?.disconnect()
        mc.setWorld(null)
        ClientPlatform.setScreen(ConnectScreen(TitleScreen(), mc, ServerData(server, server, false)))
        *///?}
    }
}
