package org.polyfrost.polyplus.client.network.eos

import gg.sona.eos.Eos
import gg.sona.eos.EosClientCredentials
import gg.sona.eos.EosInitializeOptions
import gg.sona.eos.EosPlatform
import gg.sona.eos.EosRtcOptions
import gg.sona.eos.EosPlatformFlags
import gg.sona.eos.EosPlatformOptions
import gg.sona.eos.EosResult
import gg.sona.eos.common.EosExternalCredentialType
import gg.sona.eos.common.EosLoginStatus
import gg.sona.eos.common.ProductUserId as SdkProductUserId
import gg.sona.eos.logging.EosLogCategory
import gg.sona.eos.logging.EosLogLevel
import gg.sona.eos.logging.EosLogging
import gg.sona.eos.p2p.EosNetworkConnectionType
import gg.sona.eos.p2p.EosP2PSocketId as SdkSocketId
import gg.sona.eos.p2p.EosPacketReliability
import gg.sona.eos.p2p.EosRelayControl
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.network.p2p.P2PChannelRegistry
import org.polyfrost.polyplus.client.party.RtcVoice
import java.nio.ByteBuffer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.polyfrost.polyplus.client.utils.runSuspendCatching

class EosSdkBridge {
    private val logger = LogManager.getLogger()

    @Volatile private var platform: EosPlatform? = null

    @Volatile private var sdkInitialized = false

    @Volatile private var tickThread: Thread? = null

    @Volatile private var running = false

    @Volatile private var abandoned = false

    @Volatile private var keepSdk = false
    private val starting = AtomicBoolean(false)

    @Volatile var mode: EosMode? = null
        private set

    private class PendingCall(val run: () -> Unit, val abandon: () -> Unit)

    private val pendingCalls = ConcurrentLinkedQueue<PendingCall>()

    private var stopped = false

    private val startupSettled = CountDownLatch(1)

    private val isOnTickThread: Boolean get() = Thread.currentThread() === tickThread

    @Volatile private var inboundHandler: ((Received) -> Unit)? = null

    @Volatile private var loginLostHandler: (() -> Unit)? = null

    private data class StateHandlerEntry(val handle: Long, val callback: (ConnectionStateEvent) -> Unit)

    private val requestHandlers = ConcurrentHashMap<String, (EosProductUserId) -> Unit>()
    private val sessionRequestHandlers = ConcurrentHashMap<String, (EosP2PSocketId, EosProductUserId) -> Unit>()
    private val stateHandlers = ConcurrentHashMap<String, CopyOnWriteArrayList<StateHandlerEntry>>()
    private val nextHandle = AtomicLong(1)

    @Volatile var localUser: EosProductUserId? = null
        private set

    private var lastLoggedReceiveFailure: Pair<EosProductUserId, String>? = null

    private val logThrottle = EosLogThrottle()

    @Volatile private var lastTickMs = 0L

    private var lastBacklogLogMs = 0L

    private var lastBusyMs = 0L

    val isLoggedIn: Boolean get() = localUser != null

    fun isStalled(): Boolean =
        EosTickHealth.isStalled(running && platform != null, lastTickMs, EosTickHealth.monotonicMs())

    companion object {
        @Volatile private var logTarget: EosSdkBridge? = null

        @Volatile private var sdkRetired = false

        @Volatile private var sdkPoisoned = false

        private val sdkLock = Any()

        private var sdkOwner: EosSdkBridge? = null

        private var logCallbackInstalled = false

        internal fun markSdkRetired() {
            sdkRetired = true
        }

        internal val isSdkRetired: Boolean get() = sdkRetired

        private const val MANY_FILES_AT_START = EosFailureDiagnosis.FD_SETSIZE / 2
        private const val STARTUP_TIMEOUT_SECONDS = 10L
        private const val EOS_CALL_TIMEOUT_SECONDS = 30L
        private const val SHUTDOWN_TIMEOUT_MS = 2_000L

        private const val MIN_TICK_SLEEP_NANOS = 1_000_000L

        private const val MAX_PACKETS_PER_TICK = 4096
        private const val CONGESTION_CHECK_EVERY_TICKS = 64
        private const val BACKLOG_LOG_BYTES = 1024L * 1024
        private const val BACKLOG_LOG_INTERVAL_MS = 5_000L

        const val SESSION_SOCKET_PREFIX_LENGTH = 28
    }

    fun initialize(): Boolean {
        if (platform != null) return true
        if (sdkRetired) {
            logger.error("EOS has already been shut down in this process; it cannot be started again until a restart")
            startupSettled.countDown()
            return false
        }
        if (!starting.compareAndSet(false, true)) return platform != null

        val worker = Thread({
            runCatching { start() }.onFailure { logger.error("Could not start EOS! P2P hosting/joining will be unavailable", it) }
            startupSettled.countDown()
            if (platform != null) {
                tickLoop()
            } else {
                EosLowDescriptors.release()
                synchronized(pendingCalls) { stopped = true }
                rejectPendingCalls()
                teardown()
            }
        }, EosTickHealth.THREAD_NAME).apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY + 1
        }
        synchronized(pendingCalls) {
            if (stopped) {
                logger.info("Not starting EOS; this bridge was already shut down")
                startupSettled.countDown()
                starting.set(false)
                return false
            }
            synchronized(sdkLock) { sdkOwner = this }
            tickThread = worker
            running = true
            worker.start()
        }

        if (!startupSettled.await(STARTUP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            logger.warn("EOS is still starting after {}s, continuing without it for now", STARTUP_TIMEOUT_SECONDS)
            return true
        }
        return platform != null
    }

    private fun awaitStartup() {
        if (platform != null || startupSettled.count == 0L) return
        startupSettled.await(STARTUP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    fun shutdown(retireSdk: Boolean = true) {
        val worker = synchronized(pendingCalls) {
            keepSdk = !retireSdk
            stopped = true
            running = false
            tickThread
        }

        detachHandlers()

        if (worker != null) {
            LockSupport.unpark(worker)
            worker.join(SHUTDOWN_TIMEOUT_MS)
        }
        if (worker != null && worker.isAlive) {
            logger.warn("The EOS tick thread did not stop within {}ms; leaving it to finish on its own", SHUTDOWN_TIMEOUT_MS)
        } else {
            teardown(retireSdk = !abandoned && !keepSdk)
            rejectPendingCalls()
        }
        startupSettled.countDown()
    }

    fun abandon() {
        val worker = synchronized(pendingCalls) {
            if (abandoned) return
            abandoned = true
            sdkPoisoned = true
            stopped = true
            running = false
            tickThread
        }
        logger.warn("Abandoning a stalled EOS platform, leaking its native resources until the game exits")
        detachHandlers()
        rejectPendingCalls()
        worker?.let(LockSupport::unpark)
        startupSettled.countDown()
    }

    private fun start() {
        if (sdkRetired) {
            logger.error("Not starting EOS; the SDK has already been shut down in this process")
            running = false
            return
        }
        if (System.getProperty("os.name").startsWith("Mac") && (EosFailureDiagnosis.openFileDescriptors() ?: 0L) >= MANY_FILES_AT_START) {
            EosLowDescriptors.hold()
        }
        val init = Eos.initialize(EosInitializeOptions.create(EosConstants.PRODUCT_NAME, EosConstants.PRODUCT_VERSION))
        if (init != EosResult.Success && init != EosResult.AlreadyConfigured) {
            logger.error("EOS::Initialize failed: {}", init)
            running = false
            return
        }
        sdkInitialized = true
        EosLowDescriptors.install()

        logTarget = this
        synchronized(sdkLock) {
            if (!logCallbackInstalled) {
                EosLogging.setCallback { msg -> logTarget?.onLog(msg.category, msg.level, msg.message) }
                logCallbackInstalled = true
            }
        }
        EosLogging.setLogLevel(EosLogCategory.AllCategories, EosLogLevel.Info)

        val mode = EosMode.current
        this.mode = mode
        logger.info("Using the {} EOS app", mode)
        val options = EosPlatformOptions.create(
            productId = mode.productId,
            sandboxId = mode.sandboxId,
            deploymentId = mode.deploymentId,
            clientCredentials = EosClientCredentials.of(mode.clientId, mode.clientSecret),
        ).apply {
            flags = EosPlatformFlags.DisableOverlay or EosPlatformFlags.DisableSocialOverlay
        }

        val rtc: EosRtcOptions? = runCatching { EosRtcSupport.options() }.getOrNull()
        options.rtcOptions = rtc
        var created = runCatching { Eos.createPlatform(options) }
            .onFailure { logger.error("Could not create the EOS platform", it) }
            .getOrNull()
        if (created == null && rtc != null) {
            logger.warn("Could not create the EOS platform with voice rooms; retrying without them")
            EosRtcSupport.markFailed("the EOS platform would not start with voice rooms")
            options.rtcOptions = null
            created = runCatching { Eos.createPlatform(options) }
                .onFailure { logger.error("Could not create the EOS platform", it) }
                .getOrNull()
        }
        if (created == null) {
            running = false
            return
        }
        rtcEnabled = options.rtcOptions != null
        platform = created
    }

    @Volatile var rtcEnabled = false
        private set

    fun onTick(block: (EosPlatform) -> Unit) = post { platform?.let(block) }

    suspend fun <T> callOnTick(what: String, block: (EosPlatform) -> CompletableFuture<T>): T =
        awaitOnTick(what) { block(requireNotNull(platform) { "EOS SDK has not started yet" }) }

    @Volatile private var hookedUser: EosProductUserId? = null
    private var unhookP2P: (() -> Unit)? = null
    private val loginWatchInstalled = AtomicBoolean(false)

    private fun installP2PHooksOnce(local: SdkProductUserId) {
        val user = EosProductUserId(local.toStringValue())
        if (hookedUser == user) return
        val p2p = requireNotNull(platform).p2p
        unhookP2P?.invoke()
        hookedUser = user

        p2p.setPacketQueueSize(DEFAULT_QUEUE_BYTES, DEFAULT_QUEUE_BYTES)

        val request = p2p.addNotifyPeerConnectionRequest(local, null) { info ->
            val name = info.socketId.name
            val remote = EosProductUserId(info.remoteUserId.toStringValue())
            val exact = requestHandlers[name]
            if (exact != null) {
                exact(remote)
            } else {
                sessionRequestHandlers[name.take(SESSION_SOCKET_PREFIX_LENGTH)]?.invoke(EosP2PSocketId(name), remote)
            }
        }
        val established = p2p.addNotifyPeerConnectionEstablished(local, null) { info ->
            dispatchState(info.socketId.name, info.remoteUserId) {
                ConnectionStateEvent.Established(it, info.networkType == EosNetworkConnectionType.DirectConnection)
            }
        }
        val interrupted = p2p.addNotifyPeerConnectionInterrupted(local, null) { info ->
            dispatchState(info.socketId.name, info.remoteUserId) { ConnectionStateEvent.Interrupted(it) }
        }
        val closed = p2p.addNotifyPeerConnectionClosed(local, null) { info ->
            dispatchState(info.socketId.name, info.remoteUserId) {
                ConnectionStateEvent.Closed(it, info.reason.toString())
            }
        }
        unhookP2P = {
            p2p.removeNotifyPeerConnectionRequest(request)
            p2p.removeNotifyPeerConnectionEstablished(established)
            p2p.removeNotifyPeerConnectionInterrupted(interrupted)
            p2p.removeNotifyPeerConnectionClosed(closed)
        }
    }

    private fun installLoginWatchOnce() {
        if (!loginWatchInstalled.compareAndSet(false, true)) return
        requireNotNull(platform).connect.addNotifyLoginStatusChanged { info ->
            if (info.currentStatus == EosLoginStatus.LoggedIn) return@addNotifyLoginStatusChanged
            // accounts switched away from stay logged in until their auth expires
            if (EosProductUserId(info.localUserId.toStringValue()) != localUser) return@addNotifyLoginStatusChanged
            logger.warn("EOS Connect login lost ({}), re-authenticating", info.currentStatus)
            localUser = null
            lastLoggedReceiveFailure = null
            loginLostHandler?.let { handler -> runCatching(handler).onFailure { logger.error("EOS re-authentication hook failed", it) } }
        }
    }

    private fun dispatchState(
        socket: String,
        sdkRemote: SdkProductUserId,
        make: (EosProductUserId) -> ConnectionStateEvent,
    ) {
        val handlers = stateHandlers[socket] ?: return
        val event = make(EosProductUserId(sdkRemote.toStringValue()))
        for (entry in handlers) entry.callback(event)
    }

    private fun tickLoop() {
        var idleTicks = 0
        var tick = 0L
        lastBusyMs = EosTickHealth.monotonicMs()

        while (running) {
            lastTickMs = EosTickHealth.monotonicMs()
            runCatching { pump() }.onFailure { logger.error("An EOS tick failed", it) }

            tick++
            if (tick % CONGESTION_CHECK_EVERY_TICKS == 0L) {
                runCatching {
                    checkCongestion()
                    logBacklog()
                }.onFailure { logger.warn("EOS congestion check failed", it) }
            }

            val hadWork = runCatching { drainInboundPackets() }
                .onFailure { logger.error("Draining inbound EOS packets failed", it) }
                .getOrDefault(false)
            if (hadWork) lastBusyMs = lastTickMs
            idleTicks = if (hadWork) 0 else idleTicks + 1

            park(idleTicks)
        }
        if (!abandoned) runCatching { pump() }.onFailure { logger.warn("The final EOS tick before shutdown failed", it) }
        rejectPendingCalls()
        teardown(retireSdk = !abandoned && !keepSdk)
    }

    private fun pump() {
        var call = pendingCalls.poll()
        while (call != null) {
            lastBusyMs = lastTickMs
            runCatching(call.run).onFailure { logger.warn("A queued EOS call failed", it) }
            call = pendingCalls.poll()
        }
        platform?.tick()
    }

    private fun drainInboundPackets(): Boolean {
        val platform = this.platform ?: return false
        val local = localUser ?: return false
        val handler = inboundHandler ?: return false
        val sdkLocal = SdkProductUserId.fromString(local.raw)

        var budget = MAX_PACKETS_PER_TICK
        var delivered = false
        while (budget-- > 0) {
            val packet = runCatching { platform.p2p.receivePacket(sdkLocal) }
                .onFailure { error ->
                    val failure = local to error.message.orEmpty()
                    if (lastLoggedReceiveFailure != failure) {
                        lastLoggedReceiveFailure = failure
                        logger.error("EOS_P2P_ReceivePacket failed; suppressing repeats of this same failure", error)
                    }
                }
                .getOrNull() ?: break

            lastLoggedReceiveFailure = null
            delivered = true
            runCatching {
                handler(
                    Received(
                        socket = EosP2PSocketId(packet.socketId.name),
                        remote = EosProductUserId(packet.remoteUserId.toStringValue()),
                        data = ByteBuffer.wrap(packet.data),
                    ),
                )
            }.onFailure { logger.error("Inbound EOS packet handler failed on socket '{}'", packet.socketId.name, it) }
        }
        return delivered
    }

    private fun checkCongestion() {
        P2PChannelRegistry.allChannels().forEach { channel ->
            if (channel.currentSocket() == null) return@forEach
            channel.updateCongestion(outboundQueueBytes() >= CONGESTION_THRESHOLD_BYTES)
        }
    }

    private fun logBacklog() {
        val now = EosTickHealth.monotonicMs()
        if (now - lastBacklogLogMs < BACKLOG_LOG_INTERVAL_MS) return
        val queued = outboundQueueBytes()
        if (queued < BACKLOG_LOG_BYTES) return
        lastBacklogLogMs = now
        logger.info("EOS outbound queue holds {} KiB", queued / 1024)
    }

    private fun park(idleTicks: Int) {
        if (idleTicks == 0) {
            Thread.onSpinWait()
            return
        }
        val longest = EosTickHealth.maxSleepNanos(isConnected(), lastBusyMs, lastTickMs)
        LockSupport.parkNanos((MIN_TICK_SLEEP_NANOS shl (idleTicks - 1).coerceAtMost(6)).coerceAtMost(longest))
    }

    private fun isConnected(): Boolean =
        sessionRequestHandlers.isNotEmpty() || stateHandlers.isNotEmpty() || RtcVoice.running

    private fun detachHandlers() {
        inboundHandler = null
        loginLostHandler = null
        requestHandlers.clear()
        sessionRequestHandlers.clear()
        stateHandlers.clear()
    }

    @Synchronized
    private fun teardown(retireSdk: Boolean = true) {
        localUser = null
        hookedUser = null
        // closing the platform below removes every notification along with it
        unhookP2P = null
        loginWatchInstalled.set(false)
        lastLoggedReceiveFailure = null

        detachHandlers()

        synchronized(sdkLock) {
            val ownsSdk = sdkOwner === this && !abandoned
            if (ownsSdk) sdkOwner = null

            this.platform?.let { platform ->
                this.platform = null
                if (!ownsSdk) {
                    logger.warn("Leaving a replaced EOS platform open until the game exits; closing it would free the callbacks of the platform that replaced it")
                    return@let
                }
                if (logCallbackInstalled) {
                    runCatching { EosLogging.setCallback(null) }.onFailure { logger.warn("Clearing the EOS log callback failed", it) }
                    logCallbackInstalled = false
                }
                runCatching { platform.close() }.onFailure { logger.warn("Closing the EOS platform failed", it) }
            }

            if (sdkInitialized) {
                sdkInitialized = false
                when {
                    !retireSdk -> Unit

                    sdkPoisoned || !ownsSdk ->
                        logger.warn("Not shutting the EOS SDK down; another EOS platform from this process is still open")

                    else -> {
                        sdkRetired = true
                        runCatching { Eos.shutdown() }
                            .onSuccess { if (it == EosResult.Success) EosLowDescriptors.releaseReserve() }
                            .onFailure { logger.warn("Shutting the EOS SDK down failed", it) }
                    }
                }
            }
        }
        if (logTarget === this) logTarget = null
    }

    private fun enqueue(entry: PendingCall) {
        synchronized(pendingCalls) {
            if (!stopped) {
                pendingCalls.add(entry)
                tickThread?.let(LockSupport::unpark)
                return
            }
        }
        entry.abandon()
    }

    private fun rejectPendingCalls() {
        val abandoned = synchronized(pendingCalls) { generateSequence(pendingCalls::poll).toList() }
        abandoned.forEach { entry ->
            runCatching(entry.abandon).onFailure { logger.warn("Abandoning a queued EOS call failed", it) }
        }
    }

    private suspend fun <T> awaitOnTick(what: String, block: () -> CompletableFuture<T>): T =
        try {
            withTimeout(TimeUnit.SECONDS.toMillis(EOS_CALL_TIMEOUT_SECONDS)) {
                suspendCancellableCoroutine { cont ->
                    val entry = PendingCall(
                        run = {
                            try {
                                block().orTimeout(EOS_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                                    .whenComplete { value, error ->
                                        if (error != null) cont.resumeWithException(error) else cont.resume(value)
                                    }
                            } catch (e: Throwable) {
                                cont.resumeWithException(e)
                            }
                        },
                        abandon = { cont.resumeWithException(IllegalStateException("The EOS SDK is shutting down")) },
                    )
                    cont.invokeOnCancellation { pendingCalls.remove(entry) }
                    if (isOnTickThread) entry.run() else enqueue(entry)
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException("$what did not answer within ${EOS_CALL_TIMEOUT_SECONDS}s", e)
        }

    private fun post(
        abandon: () -> Unit = { logger.debug("Dropping a queued EOS call; the SDK is shutting down") },
        block: () -> Unit,
    ) {
        if (isOnTickThread) {
            runCatching(block).onFailure { logger.warn("A posted EOS call failed", it) }
            return
        }
        enqueue(
            PendingCall(
                run = { runCatching(block).onFailure { logger.warn("A posted EOS call failed", it) } },
                abandon = abandon,
            ),
        )
    }

    private fun onLog(category: String, level: EosLogLevel, message: String) {
        val suppressed = logThrottle.onMessage(message, EosTickHealth.monotonicMs()) ?: return
        val text = if (suppressed == 0) message else "$message [+$suppressed identical messages suppressed]"

        val logName = category.removePrefix("LogEOS").ifBlank { "polyplus/eos" }.let { "polyplus/eos/$it" }
        val log = LogManager.getLogger(logName)
        when (level) {
            EosLogLevel.Fatal, EosLogLevel.Error -> log.error(text)
            EosLogLevel.Warning -> log.warn(text)
            else -> log.info(text)
        }
    }

    suspend fun connectLogin(openIdAccessToken: String): Result<EosProductUserId> = runSuspendCatching {
        if (platform == null) withContext(Dispatchers.IO) { awaitStartup() }
        check(platform != null) { "EOS SDK has not started yet" }

        val loginResult = awaitOnTick("EOS::Connect::Login") {
            requireNotNull(platform).connect.login(EosExternalCredentialType.OpenIdAccessToken, openIdAccessToken)
        }

        val userId = if (loginResult.result == EosResult.Success) {
            loginResult.localUserId
        } else {
            check(loginResult.result == EosResult.InvalidUser) { "EOS::Connect::Login failed: ${loginResult.result}" }
            logger.info("No EOS user mapped to this Poly+ account yet, creating one")

            val createResult = awaitOnTick("EOS::Connect::CreateUser") {
                requireNotNull(platform).connect.createUser(loginResult.continuanceToken)
            }
            check(createResult.result == EosResult.Success) { "EOS::Connect::CreateUser failed: ${createResult.result}" }
            createResult.localUserId
        }

        val resolved = EosProductUserId(userId.toStringValue())
        localUser = resolved
        post {
            installP2PHooksOnce(userId)
            installLoginWatchOnce()
        }
        resolved
    }

    fun setRelayControl(forceRelays: Boolean) = post {
        platform?.p2p?.setRelayControl(if (forceRelays) EosRelayControl.ForceRelays else EosRelayControl.AllowRelays)
    }

    suspend fun queryNatType(): Result<NatType> = runSuspendCatching {
        val result = awaitOnTick("EOS::P2P::QueryNATType") { requireNotNull(platform).p2p.queryNATType() }
        check(result.result == EosResult.Success) { "EOS::P2P::QueryNATType failed: ${result.result}" }
        runCatching { NatType.valueOf(result.natType.toString()) }.getOrDefault(NatType.Unknown)
    }

    fun outboundQueueBytes(): Long {
        return runCatching {
            platform?.p2p?.getPacketQueueInfo()?.outgoingCurrentSizeBytes ?: 0L
        }.getOrDefault(0L)
    }

    /**
     * Queues [data] for sending on the tick thread. Nothing retries a dropped packet, so [onFailure] is called with
     * the reason (on an arbitrary thread) whenever this one could not be handed to EOS.
     */
    fun sendPacket(
        socket: EosP2PSocketId,
        remote: EosProductUserId,
        data: ByteBuffer,
        reliability: PacketReliability = PacketReliability.ReliableOrdered,
        onFailure: (reason: String) -> Unit = {},
    ) {
        val bytes = ByteArray(data.remaining())
        data.get(bytes)
        val sdkReliability = when (reliability) {
            PacketReliability.UnreliableUnordered -> EosPacketReliability.UnreliableUnordered
            PacketReliability.ReliableUnordered -> EosPacketReliability.ReliableUnordered
            PacketReliability.ReliableOrdered -> EosPacketReliability.ReliableOrdered
        }

        post(abandon = { onFailure("the EOS SDK is shutting down") }) {
            val failure = runCatching {
                val local = localUser ?: return@runCatching "not logged into EOS Connect"
                val platform = platform ?: return@runCatching "the EOS platform is gone"
                platform.p2p.sendPacket(
                    localUserId = SdkProductUserId.fromString(local.raw),
                    remoteUserId = SdkProductUserId.fromString(remote.raw),
                    socketId = SdkSocketId(socket.name),
                    channel = 0,
                    data = bytes,
                    reliability = sdkReliability,
                ).takeIf { it != EosResult.Success }?.toString()
            }.getOrElse { it.toString() } ?: return@post

            logger.warn("Dropped an outbound packet to {} on '{}': {}", remote, socket, failure)
            onFailure(failure)
        }
    }

    fun setInboundPacketHandler(handler: (Received) -> Unit) {
        inboundHandler = handler
    }

    fun setLoginLostHandler(handler: () -> Unit) {
        loginLostHandler = handler
    }

    fun addConnectionRequestHandler(socket: EosP2PSocketId, handler: (remote: EosProductUserId) -> Unit) {
        requestHandlers[socket.name] = handler
    }

    fun addSessionRequestHandler(session: EosP2PSocketId, handler: (socket: EosP2PSocketId, remote: EosProductUserId) -> Unit) {
        sessionRequestHandlers[session.name.take(SESSION_SOCKET_PREFIX_LENGTH)] = handler
    }

    fun removeSessionRequestHandler(session: EosP2PSocketId) {
        sessionRequestHandlers.remove(session.name.take(SESSION_SOCKET_PREFIX_LENGTH))
    }

    fun acceptConnection(socket: EosP2PSocketId, remote: EosProductUserId) = post {
        val local = localUser
        if (local == null) {
            logger.warn("Cannot accept connection from {} on '{}': not logged into EOS Connect yet", remote, socket)
            return@post
        }
        platform?.p2p?.acceptConnection(
            SdkProductUserId.fromString(local.raw),
            SdkProductUserId.fromString(remote.raw),
            SdkSocketId(socket.name),
        )
    }

    fun closeConnection(socket: EosP2PSocketId, remote: EosProductUserId?) = post {
        if (remote == null) {
            requestHandlers.remove(socket.name)
            stateHandlers.remove(socket.name)
        }
        val local = localUser
        if (local == null) {
            logger.warn("Cannot close connection on '{}': not logged into EOS Connect yet", socket)
            return@post
        }
        val sdkSocket = SdkSocketId(socket.name)
        val sdkLocal = SdkProductUserId.fromString(local.raw)
        if (remote != null) {
            platform?.p2p?.closeConnection(sdkLocal, SdkProductUserId.fromString(remote.raw), sdkSocket)
        } else {
            platform?.p2p?.closeConnections(sdkLocal, sdkSocket)
        }
    }

    fun addConnectionStateHandler(
        socket: EosP2PSocketId,
        handler: (event: ConnectionStateEvent) -> Unit,
    ): EosNotificationHandle {
        val entry = StateHandlerEntry(nextHandle.getAndIncrement(), handler)
        // not getOrPut: removeNotificationHandler may drop the list between the lookup and the add
        stateHandlers.compute(socket.name) { _, list -> (list ?: CopyOnWriteArrayList()).apply { add(entry) } }
        return EosNotificationHandle(entry.handle)
    }

    fun removeNotificationHandler(handle: EosNotificationHandle) {
        for (socket in stateHandlers.keys) {
            stateHandlers.computeIfPresent(socket) { _, list ->
                list.removeIf { it.handle == handle.raw }
                list.takeUnless { it.isEmpty() }
            }
        }
    }

    data class Received(val socket: EosP2PSocketId, val remote: EosProductUserId, val data: ByteBuffer)

    sealed interface ConnectionStateEvent {
        val remote: EosProductUserId

        data class Established(override val remote: EosProductUserId, val direct: Boolean) : ConnectionStateEvent
        data class Interrupted(override val remote: EosProductUserId) : ConnectionStateEvent
        data class Closed(override val remote: EosProductUserId, val reason: String) : ConnectionStateEvent
    }

    enum class NatType { Open, Moderate, Strict, Unknown }

    enum class PacketReliability { UnreliableUnordered, ReliableUnordered, ReliableOrdered }
}

private const val DEFAULT_QUEUE_BYTES = 16L * 1024 * 1024
private const val CONGESTION_THRESHOLD_BYTES = 4L * 1024 * 1024
