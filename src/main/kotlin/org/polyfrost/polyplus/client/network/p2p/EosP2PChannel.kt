package org.polyfrost.polyplus.client.network.p2p

import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.AbstractChannel
import io.netty.channel.Channel
import io.netty.channel.ChannelConfig
import io.netty.channel.ChannelMetadata
import io.netty.channel.ChannelOutboundBuffer
import io.netty.channel.ChannelPromise
import io.netty.channel.DefaultChannelConfig
import io.netty.channel.EventLoop
import io.netty.handler.timeout.ReadTimeoutException
import io.netty.handler.timeout.ReadTimeoutHandler
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.network.eos.EosNotificationHandle
import org.polyfrost.polyplus.client.network.eos.EosP2PSocketId
import org.polyfrost.polyplus.client.network.eos.EosProductUserId
import org.polyfrost.polyplus.client.network.eos.EosSdkBridge
import java.io.IOException
import java.net.SocketAddress
import java.nio.ByteBuffer
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

class EosP2PChannel internal constructor(parent: Channel?) : AbstractChannel(parent) {
    constructor() : this(null)

    private val LOGGER = LogManager.getLogger()
    private val bridge: EosSdkBridge
        get() = requireNotNull(Holder.bridge) { "EosP2PChannel used before P2PSessionManager.install() was called" }

    private val bridgeOrNull: EosSdkBridge? get() = Holder.bridge

    internal object Holder {
        @Volatile var bridge: EosSdkBridge? = null
    }

    private val config = DefaultChannelConfig(this)

    @Volatile private var localSocket: EosP2PSocketId? = null

    @Volatile private var remoteUser: EosProductUserId? = null

    @Volatile private var open = true

    @Volatile private var active = false

    private var connectionStateHandle: EosNotificationHandle? = null
    private var interruptExpiry: ScheduledFuture<*>? = null

    companion object {
        private val METADATA = ChannelMetadata(false)

        // EOS' MTU is ~1170 bytes/packet
        const val MAX_PAYLOAD_BYTES = 1169

        private const val TIMEOUT_HANDLER = "timeout"

        private const val READ_TIMEOUT_SECONDS = 60

        private const val TIMEOUT_INSTALL_ATTEMPTS = 5
        private const val TIMEOUT_INSTALL_RETRY_MS = 100L

        private const val HOST_INTERRUPT_GRACE_MS = 10_000L
    }

    internal fun setupAccepted(socket: EosP2PSocketId, remote: EosProductUserId) {
        localSocket = socket
        remoteUser = remote
    }

    override fun metadata(): ChannelMetadata = METADATA

    override fun config(): ChannelConfig = config

    override fun isOpen(): Boolean = open

    override fun isActive(): Boolean = open && active

    override fun isCompatible(loop: EventLoop): Boolean = true

    override fun localAddress0(): SocketAddress? =
        localSocket?.let { socket -> bridgeOrNull?.localUser?.let { EosP2PAddress(it, socket) } }

    override fun remoteAddress0(): SocketAddress? =
        remoteUser?.let { remote -> localSocket?.let { EosP2PAddress(remote, it) } }

    override fun newUnsafe(): AbstractUnsafe = object : AbstractUnsafe() {
        override fun connect(remoteAddress: SocketAddress, localAddress: SocketAddress?, promise: ChannelPromise) {
            try {
                val target = requireNotNull(P2PConnectionContext.resolveTarget(remoteAddress)) {
                    "EosP2PChannel needs an EosP2PAddress or an armed P2P join, got $remoteAddress"
                }
                localSocket = (localAddress as? EosP2PAddress)?.socket ?: target.socket
                remoteUser = target.user
                activate()
                // Explicitly request the connection now
                bridge.acceptConnection(target.socket, target.user)
                promise.setSuccess()
                pipeline().fireChannelActive()
            } catch (e: Throwable) {
                promise.setFailure(e)
                close(voidPromise())
            }
        }
    }

    override fun doBind(localAddress: SocketAddress) {
        if (localAddress is EosP2PAddress) {
            localSocket = localAddress.socket
        }
    }

    private fun activate() {
        val socket = requireNotNull(localSocket) { "EosP2PChannel socket must be assigned before activation" }
        val remote = requireNotNull(remoteUser) { "EosP2PChannel remote must be assigned before activation" }
        P2PChannelRegistry.register(socket, remote, this)

        connectionStateHandle = bridge.addConnectionStateHandler(socket) { event ->
            if (event.remote != remoteUser) return@addConnectionStateHandler
            when (event) {
                is EosSdkBridge.ConnectionStateEvent.Established -> {
                    LOGGER.info(
                        "EOS P2P connection established on socket {} ({})",
                        socket,
                        if (event.direct) "direct" else "relayed",
                    )
                    eventLoop().execute { cancelInterruptExpiry() }
                }

                is EosSdkBridge.ConnectionStateEvent.Interrupted -> {
                    LOGGER.warn("EOS P2P connection on socket {} interrupted, attempting to recover", socket)
                    if (parent() != null) eventLoop().execute { armInterruptExpiry() }
                }

                is EosSdkBridge.ConnectionStateEvent.Closed -> {
                    LOGGER.info("EOS P2P connection on socket {} closed: {}", socket, event.reason)
                    eventLoop().execute { unsafe().close(unsafe().voidPromise()) }
                }
            }
        }

        active = true
    }

    private fun armInterruptExpiry() {
        if (interruptExpiry != null || !isOpen) return
        interruptExpiry = eventLoop().schedule({ expireInterruptedPeer() }, HOST_INTERRUPT_GRACE_MS, TimeUnit.MILLISECONDS)
    }

    private fun cancelInterruptExpiry() {
        interruptExpiry?.cancel(false)
        interruptExpiry = null
    }

    private fun expireInterruptedPeer() {
        interruptExpiry = null
        if (!isOpen) return
        LOGGER.warn("EOS P2P peer {} did not recover within {}ms; dropping them", remoteUser, HOST_INTERRUPT_GRACE_MS)
        pipeline().fireExceptionCaught(ReadTimeoutException.INSTANCE)
        close()
    }

    // Netty 4.1, which 1.21.x ships, only has this hook
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun doRegister() {
        super.doRegister()
        // inbound packets need an event loop to be handed to, so an accepted channel must not be
        // reachable nor have its peer accepted before this point
        if (parent() != null) {
            activate()
            bridge.acceptConnection(checkNotNull(localSocket), checkNotNull(remoteUser))
        }
        eventLoop().execute { relaxReadTimeout(attempt = 1) }
    }

    private fun relaxReadTimeout(attempt: Int) {
        if (pipeline().get(TIMEOUT_HANDLER) == null) {
            if (attempt < TIMEOUT_INSTALL_ATTEMPTS) {
                eventLoop().schedule({ relaxReadTimeout(attempt + 1) }, TIMEOUT_INSTALL_RETRY_MS, TimeUnit.MILLISECONDS)
            } else {
                LOGGER.warn("No read timeout handler on the P2P pipeline; leaving whatever this version uses in place")
            }
            return
        }

        runCatching { pipeline().replace(TIMEOUT_HANDLER, TIMEOUT_HANDLER, ReadTimeoutHandler(READ_TIMEOUT_SECONDS)) }
            .onSuccess { LOGGER.info("Relaxed the P2P read timeout to {}s", READ_TIMEOUT_SECONDS) }
            .onFailure { LOGGER.warn("Couldn't relax the P2P read timeout; sticking with vanilla's", it) }
    }

    override fun doDisconnect() = doClose()

    override fun doClose() {
        open = false
        active = false
        cancelInterruptExpiry()

        val socket = localSocket
        val remote = remoteUser
        val bridge = bridgeOrNull
        connectionStateHandle?.let { handle -> bridge?.removeNotificationHandler(handle) }
        connectionStateHandle = null
        if (socket != null && remote != null) {
            P2PChannelRegistry.unregister(socket, remote, this)
            // a newer channel for the same peer (e.g. after a quick rejoin) is using this connection now
            if (P2PChannelRegistry.get(socket, remote) == null) bridge?.closeConnection(socket, remote)
        }
    }

    override fun doBeginRead() {
        // No-op
    }

    override fun doWrite(input: ChannelOutboundBuffer) {
        val socket = localSocket ?: throw IllegalStateException("Cannot write before the channel is connected")
        val remote = remoteUser ?: throw IllegalStateException("Cannot write before the channel is connected")

        while (true) {
            val msg = input.current() ?: break
            val buf = msg as? ByteBuf
            if (buf == null) {
                input.remove(IllegalArgumentException("EosP2PChannel only supports ByteBuf messages, got ${msg.javaClass}"))
                continue
            }

            val readable = buf.readableBytes()
            if (readable == 0) {
                input.remove()
                continue
            }

            var remaining = readable
            while (remaining > 0) {
                val chunkSize = remaining.coerceAtMost(MAX_PAYLOAD_BYTES)
                val chunk = ByteBuffer.allocate(chunkSize)
                buf.readBytes(chunk)
                chunk.flip()
                bridge.sendPacket(socket, remote, chunk, onFailure = ::failStream)
                remaining -= chunkSize
            }

            input.remove()
        }
    }

    // a gap in the byte stream desyncs the peer's decoder, so the connection can't carry on
    private fun failStream(reason: String) {
        eventLoop().execute {
            if (!isOpen) return@execute
            pipeline().fireExceptionCaught(IOException("Couldn't send to the P2P peer: $reason"))
            close()
        }
    }

    internal fun deliverInbound(remote: EosProductUserId, data: ByteBuffer) {
        if (remoteUser != null && remote != remoteUser) return

        val buf = Unpooled.wrappedBuffer(data)
        if (eventLoop().inEventLoop()) {
            firePacket(buf)
        } else {
            eventLoop().execute { firePacket(buf) }
        }
    }

    private fun firePacket(buf: ByteBuf) {
        pipeline().fireChannelRead(buf)
        pipeline().fireChannelReadComplete()
    }

    internal fun updateCongestion(congested: Boolean) {
        //? if > 1.8.9
        unsafe().outboundBuffer()?.setUserDefinedWritability(1, !congested)
    }

    internal fun currentSocket(): EosP2PSocketId? = localSocket

    internal fun currentRemote(): EosProductUserId? = remoteUser
}
