package org.polyfrost.polyplus.server

import org.apache.logging.log4j.LogManager
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.impl.networking.RegistrationPayload
import net.minecraft.client.Minecraft
import net.minecraft.network.Connection
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
//?} else {
/*import io.netty.buffer.Unpooled
import net.minecraft.client.Minecraft
import net.minecraft.network.PacketByteBuf
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket
*///?}

//? if >= 26.1 {
import net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents
//?} else if > 1.8.9 {
/*import net.fabricmc.fabric.api.client.networking.v1.C2SPlayChannelEvents
*///?}

//? if > 1.8.9 {
class RawPayload(private val type: CustomPacketPayload.Type<RawPayload>, val data: ByteArray) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<RawPayload> = type
}
//?}

object ServerChannels {
    private val LOGGER = LogManager.getLogger("PolyPlus/ServerChannels")
    private val handlers = Collections.synchronizedMap(LinkedHashMap<String, (ByteArray) -> Unit>())
    private val registerListeners = CopyOnWriteArrayList<(Collection<String>) -> Unit>()
    private val switches = ConcurrentHashMap<String, () -> Boolean>()

    // The channels turned on for the current connection
    private val active: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // Kept until the player disconnects, because proxies don't announce their own channels again after a server switch
    private val serverChannels: MutableSet<String> = ConcurrentHashMap.newKeySet()

    //? if > 1.8.9 {
    private val types = ConcurrentHashMap<String, CustomPacketPayload.Type<RawPayload>>()
    private var hooked = false
    private var serverConnection = WeakReference<Connection>(null)
    //?} else {
    /*private var respawned = false
    *///?}

    /**
     * Channels are announced to servers in the order they are registered here. While [enabled] is false the channel is
     * neither announced nor used; [applySwitches] applies a change to the connection that is already open.
     */
    fun register(channel: String, enabled: () -> Boolean = { true }, handler: (ByteArray) -> Unit) {
        require(handlers.putIfAbsent(channel, handler) == null) { "Channel $channel is already registered" }
        switches[channel] = enabled
        //? if > 1.8.9 {
        val type = CustomPacketPayload.Type<RawPayload>(Identifier.parse(channel))
        val codec: StreamCodec<FriendlyByteBuf, RawPayload> = StreamCodec.of(
            { buf, payload -> buf.writeBytes(payload.data) },
            { buf -> RawPayload(type, ByteArray(buf.readableBytes()).also { buf.readBytes(it) }) },
        )
        //? if >= 26.1 {
        PayloadTypeRegistry.serverboundPlay().register(type, codec)
        PayloadTypeRegistry.clientboundPlay().register(type, codec)
        //?} else {
        /*PayloadTypeRegistry.playC2S().register(type, codec)
        PayloadTypeRegistry.playS2C().register(type, codec)
        *///?}
        types[channel] = type
        hookEvents()
        //?}
        if (enabled()) activate(channel)
    }

    fun isActive(channel: String): Boolean = channel in active

    /** Applies each channel's switch; called before the client announces its channels to a new connection. */
    internal fun onConnectionStart() {
        for (channel in handlers.keys.toList()) {
            if (switches[channel]?.invoke() != false) activate(channel) else deactivate(channel)
        }
    }

    /** Applies each channel's switch to the open connection, telling the server which channels came or went. */
    fun applySwitches() {
        //? if = 1.8.9
        /*val before = active.toSet()*/
        for (channel in handlers.keys.toList()) {
            if (switches[channel]?.invoke() != false) activate(channel) else deactivate(channel)
        }
        //? if = 1.8.9 {
        /*announceLegacy("REGISTER", handlers.keys.filter { it in active && it !in before })
        announceLegacy("UNREGISTER", before.filter { it !in active })
        *///?}
    }

    // Fabric announces every global receiver by itself, so a channel that is off must not have one
    private fun activate(channel: String) {
        if (!active.add(channel)) return
        //? if > 1.8.9 {
        val type = types[channel] ?: return
        ClientPlayNetworking.registerGlobalReceiver(type) { payload, _ -> receive(channel, payload.data) }
        //?}
    }

    private fun deactivate(channel: String) {
        if (!active.remove(channel)) return
        //? if > 1.8.9 {
        types[channel]?.let { ClientPlayNetworking.unregisterGlobalReceiver(it.id()) }
        //?}
    }

    fun onServerRegister(listener: (Collection<String>) -> Unit) {
        registerListeners += listener
    }

    fun canSend(channel: String): Boolean {
        if (channel !in active) return false
        //? if > 1.8.9 {
        if (Minecraft.getInstance().connection?.connection !== serverConnection.get()) return false
        //?}
        return channel in serverChannels
    }

    fun send(channel: String, data: ByteArray): Boolean = runCatching {
        if (channel !in active && channel in handlers) return false
        //? if > 1.8.9 {
        val type = types[channel] ?: return false
        if (Minecraft.getInstance().connection == null) return false
        ClientPlayNetworking.send(RawPayload(type, data))
        //?} else {
        /*val connection = Minecraft.getInstance().networkHandler ?: return false
        connection.sendPacket(CustomPayloadC2SPacket(channel, PacketByteBuf(Unpooled.wrappedBuffer(data))))
        *///?}
        true
    }.onFailure { LOGGER.warn("Could not send a plugin message on {}", channel, it) }.getOrDefault(false)

    private fun receive(channel: String, data: ByteArray) {
        if (channel !in active) return
        val handler = handlers[channel] ?: return
        runCatching { handler(data) }.onFailure { LOGGER.error("Handler for {} failed", channel, it) }
    }

    private fun notifyRegistered(channels: Collection<String>) {
        for (listener in registerListeners) {
            runCatching { listener(channels) }.onFailure { LOGGER.error("Channel registration listener failed", it) }
        }
    }

    //? if > 1.8.9 {
    private fun hookEvents() {
        if (hooked) return
        hooked = true
        ClientLoginConnectionEvents.INIT.register { _, _ -> onConnectionStart() }
        // Fabric announces channels in no fixed order, right after this event
        ClientPlayConnectionEvents.JOIN.register { _, sender, _ ->
            sender.sendPacket(RegistrationPayload(RegistrationPayload.REGISTER, handlers.keys.filter(active::contains).map(Identifier::parse)))
        }
        //? if >= 26.1 {
        ServerboundPlayChannelEvents.REGISTER.register { handler, _, client, channels ->
            val names = channels.map { it.toString() }
            client.execute { onRegistered(handler.connection, names) }
        }
        //?} else {
        /*C2SPlayChannelEvents.REGISTER.register { handler, _, client, channels ->
            val names = channels.map { it.toString() }
            client.execute { onRegistered(handler.connection, names) }
        }
        *///?}
    }

    private fun onRegistered(connection: Connection, channels: Collection<String>) {
        if (connection !== serverConnection.get()) {
            serverConnection = WeakReference(connection)
            serverChannels.clear()
        }
        serverChannels += channels
        notifyRegistered(channels)
    }
    //?}

    //? if = 1.8.9 {
    /*@JvmStatic
    fun onLegacyPayload(channel: String, data: PacketByteBuf) {
        val bytes = ByteArray(data.readableBytes())
        data.getBytes(data.readerIndex(), bytes)
        if (channel == "REGISTER") {
            val channels = String(bytes, Charsets.UTF_8).split('\u0000').filter { it.isNotEmpty() }
            serverChannels += channels
            notifyRegistered(channels)
        } else if (channel == "MC|Brand") {
            // Proxies switch a 1.8 client to another server with respawns instead of a login
            if (respawned) ServerIntegration.onJoinGame()
        } else {
            receive(channel, bytes)
        }
    }

    @JvmStatic
    fun onLegacyRespawn() {
        respawned = true
    }

    internal fun onLegacyJoin() {
        // a proxy hop keeps the channels the proxy already has registered, so the switches apply only on login
        if (!respawned) onConnectionStart()
        respawned = false
        announceLegacy("REGISTER", handlers.keys.filter(active::contains))
    }

    private fun announceLegacy(message: String, channels: Collection<String>) {
        if (channels.isEmpty()) return
        send(message, channels.joinToString("\u0000").toByteArray(Charsets.UTF_8))
    }

    internal fun onLegacyDisconnect() {
        serverChannels.clear()
        respawned = false
    }
    *///?}
}
