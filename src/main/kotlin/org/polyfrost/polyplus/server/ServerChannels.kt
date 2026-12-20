package org.polyfrost.polyplus.server

import org.apache.logging.log4j.LogManager
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

//? if > 1.8.9 {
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
     * Channels are announced to servers in the order they are registered here
     */
    fun register(channel: String, handler: (ByteArray) -> Unit) {
        require(handlers.putIfAbsent(channel, handler) == null) { "Channel $channel is already registered" }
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
        ClientPlayNetworking.registerGlobalReceiver(type) { payload, _ -> receive(channel, payload.data) }
        types[channel] = type
        hookEvents()
        //?}
    }

    fun onServerRegister(listener: (Collection<String>) -> Unit) {
        registerListeners += listener
    }

    fun canSend(channel: String): Boolean {
        //? if > 1.8.9 {
        if (Minecraft.getInstance().connection?.connection !== serverConnection.get()) return false
        //?}
        return channel in serverChannels
    }

    fun send(channel: String, data: ByteArray): Boolean = runCatching {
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
        // Fabric announces channels in no fixed order, right after this event
        ClientPlayConnectionEvents.JOIN.register { _, sender, _ ->
            sender.sendPacket(RegistrationPayload(RegistrationPayload.REGISTER, handlers.keys.map(Identifier::parse)))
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
        respawned = false
        if (handlers.isEmpty()) return
        send("REGISTER", handlers.keys.joinToString("\u0000").toByteArray(Charsets.UTF_8))
    }

    internal fun onLegacyDisconnect() {
        serverChannels.clear()
    }
    *///?}
}
