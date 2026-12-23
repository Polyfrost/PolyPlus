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
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

//? if >= 1.21.8 {
import net.minecraft.client.multiplayer.ClientLevel
//?}
//? if > 1.8.9 {
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
//?} else {
/*import net.minecraft.client.gui.screen.ConfirmScreen
import net.minecraft.client.gui.screen.ConfirmationListener
import net.minecraft.client.options.ServerListEntry as ServerData
import org.lwjgl.input.Keyboard
import org.polyfrost.polyplus.client.lobby.currentServer
*///?}

/**
 * Apollo transfer module. A ping request pings the listed servers and answers with the results. A transfer request
 * is accepted at once when the target's DNS consent record lists the current server ([ApolloTransferConsent]),
 * otherwise the player is asked first. Like Lunar Client, the client then leaves the server and opens a plain connection
 * to the target.
 */
object ApolloTransfer {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    private const val PING_TIMEOUT_MS = 3000
    private const val CONSENT_TIMEOUT_MS = 3000L

    /** Goes up when a session ends, so a late ping result never reaches the next server. */
    @Volatile
    private var session = 0
    private const val MAX_PING_THREADS = 20
    // a lookup or socket can outlive its timeout, so a server sending many requests must not get a thread for each
    private val pings = ThreadPoolExecutor(0, MAX_PING_THREADS, 60, TimeUnit.SECONDS, SynchronousQueue()) { Thread(it, "PolyPlus Apollo ping").apply { isDaemon = true } }
    private val consent = Executors.newSingleThreadExecutor { Thread(it, "PolyPlus Apollo transfer consent").apply { isDaemon = true } }

    private class Pending(val requestId: Transfer.RequestId, val json: Boolean)

    // One transfer request at a time, from the request until the player answers; others are rejected. A prompt that
    // something else replaced (a server opening an inventory) no longer holds it, and is rejected when a new one comes.
    private val busy = AtomicReference<Pending?>()
    @Volatile
    private var prompt: Screen? = null
    // one blocking DNS lookup at a time across sessions; it can outlive its timeout, and requests meanwhile get the prompt
    private val dnsRunning = AtomicBoolean()

    //? if > 1.8.9 {
    /**
     * The host the client last started connecting to: the server list entry, a quick play target or a transfer
     * target. Vanilla keeps the first server's ServerData across transfers, so the consent check can't use it.
     */
    @JvmStatic
    @Volatile
    var connectingTo: String? = null
    //?}

    fun initialize() {
        ApolloFeatures.onReset {
            session++
            busy.set(null)
            prompt = null
        }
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
            if (!ServerAddress.isValidAddress(request.server)) {
                ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, false, json))
                return@on
            }
            //?} else {
            /*if (runCatching { ServerPinger.parse(request.server).second }.getOrNull() !in 1..65535) {
                ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, false, json))
                return@on
            }
            *///?}
            val held = busy.get()
            val open = prompt
            if (held != null && (open == null || ClientPlatform.currentScreen() === open)) {
                ApolloBridge.reply(json, ApolloReplies.transferResponse(request.requestId, false, json))
                return@on
            }
            val token = Pending(request.requestId, json)
            busy.getAndSet(token)?.let { ApolloBridge.reply(it.json, ApolloReplies.transferResponse(it.requestId, false, it.json)) }
            prompt = null
            val askedIn = session
            val source = currentServer()
            val consent = if (source != null && dnsRunning.compareAndSet(false, true)) {
                CompletableFuture.supplyAsync({
                    try {
                        ApolloTransferConsent.allows(request.server, source)
                    } finally {
                        dnsRunning.set(false)
                    }
                }, consent)
            } else {
                CompletableFuture.completedFuture(false)
            }
            consent.completeOnTimeout(false, CONSENT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .exceptionally { false }
                .thenAccept { consented ->
                    ClientPlatform.runOnMain {
                        if (busy.get() !== token) return@runOnMain
                        if (askedIn != session) {
                            busy.compareAndSet(token, null)
                            return@runOnMain
                        }
                        if (consented) answer(request, json, true, ClientPlatform.currentScreen(), token) else confirm(request, json, token)
                    }
                }
        }
    }

    private fun confirm(request: Transfer.TransferRequest, json: Boolean, token: Pending) {
        val previous = ClientPlatform.currentScreen()
        val title = Component.translatable("polyplus.apollo.transfer.title")
        val message = Component.translatable("polyplus.apollo.transfer.message", request.server)
        //? if > 1.8.9 {
        val screen = ConfirmScreen({ accepted -> answer(request, json, accepted, previous, token) }, title, message)
        //?} else {
        /*val listener = ConfirmationListener { accepted, _ -> answer(request, json, accepted, previous, token) }
        val screen = object : ConfirmScreen(listener, title.string, message.string, 0) {
            // vanilla closes the screen on Escape without telling the listener
            override fun keyPressed(chr: Char, key: Int) {
                if (key == Keyboard.KEY_ESCAPE) listener.confirmResult(false, 0) else super.keyPressed(chr, key)
            }
        }
        *///?}
        prompt = screen
        ClientPlatform.setScreen(screen)
    }

    private fun answer(request: Transfer.TransferRequest, json: Boolean, accepted: Boolean, previous: Screen?, token: Pending) {
        prompt = null
        if (!busy.compareAndSet(token, null)) {
            // a stale prompt (its session ended or a newer request took over): just close it
            ClientPlatform.setScreen(previous)
            return
        }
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
        /*mc.world?.disconnect()
        mc.setWorld(null)
        ClientPlatform.setScreen(ConnectScreen(TitleScreen(), mc, ServerData(server, server, false)))
        *///?}
    }

    //? if > 1.8.9 {
    private fun currentServer(): String? = connectingTo ?: Minecraft.getInstance().currentServer?.ip
    //?} else {
    /*private fun currentServer(): String? = Minecraft.getInstance().currentServer?.ip
    *///?}
}
