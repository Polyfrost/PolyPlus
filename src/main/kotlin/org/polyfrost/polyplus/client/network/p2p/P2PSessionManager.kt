package org.polyfrost.polyplus.client.network.p2p

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
//?}
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.TitleScreen
//? if > 1.8.9 {
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
//?} else {
/*import net.minecraft.client.options.ServerListEntry
import org.polyfrost.polyplus.client.social.execute
import org.polyfrost.polyplus.client.social.setScreen
*///?}
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.FramebufferRenderEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusSentry
import org.polyfrost.polyplus.client.gui.MainMenuReplacement
import org.polyfrost.polyplus.client.network.eos.EosConnectAuth
import org.polyfrost.polyplus.client.network.eos.EosFailureDiagnosis
import org.polyfrost.polyplus.client.network.eos.EosMode
import org.polyfrost.polyplus.client.network.eos.EosNativeSupport
import org.polyfrost.polyplus.client.network.eos.EosP2PSocketId
import org.polyfrost.polyplus.client.network.eos.EosProductUserId
import org.polyfrost.polyplus.client.network.eos.EosSdkBridge
import org.polyfrost.polyplus.client.network.eos.EosTickHealth
import org.polyfrost.polyplus.client.network.http.AccountApi
import org.polyfrost.polyplus.client.network.http.PolyAuthorization
import org.polyfrost.polyplus.client.network.http.isSignInBlocked
import org.polyfrost.polyplus.client.network.http.SessionsApi
import org.polyfrost.polyplus.client.network.http.responses.SessionInvite
import org.polyfrost.polyplus.client.network.http.responses.SessionResponse
import org.polyfrost.polyplus.client.network.reconnectDelay
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.party.PartyMesh
import org.polyfrost.polyplus.client.party.SceneTransfer
import org.polyfrost.polyplus.client.resourcepack.HostSharedPack
import org.polyfrost.polyplus.client.resourcepack.P2PPackTransport
import org.polyfrost.polyplus.client.resourcepack.PackHttpBridge
import org.polyfrost.polyplus.client.social.SessionsRepository
import org.polyfrost.polyplus.client.social.toUserMessage
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.privacy.PrivacyConsent
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object P2PSessionManager {
    private val LOGGER = LogManager.getLogger()

    // this is a placeholder IP we hand to MC
    // it leads to literally nothing
    const val P2P_PLACEHOLDER_IP = "127.6.6.6"

    @Volatile private var bridge: EosSdkBridge? = null
    @Volatile private var sessionOwner: UUID? = null

    internal val activeBridge: EosSdkBridge? get() = bridge

    @Volatile var joinedSessionId: String? = null
        private set

    private val _rejoinSessionId = MutableStateFlow<String?>(null)
    val rejoinSessionId = _rejoinSessionId.asStateFlow()

    @Volatile private var lastRejoinMs = 0L

    @Volatile private var hostingRelay = false
    @Volatile private var voiceRelay = false
    @Volatile private var sceneRelay = false

    private val _currentSessionId = MutableStateFlow<String?>(null)
    val currentSessionIdFlow = _currentSessionId.asStateFlow()
    val currentSessionId: String? get() = _currentSessionId.value

    private val _status = MutableStateFlow<EosStatus>(EosStatus.Connecting)
    val status = _status.asStateFlow()

    @Volatile private var shutDownForConsent = false

    @Volatile private var starting = false

    // guarded by consentLock, like bridge, so it only ever runs for the current bridge
    private var authJob: Job? = null

    private const val CONSENT_REQUIRED =
        "Poly+ multiplayer is off until you accept the Terms of Service and Privacy Policy."
    private const val RESTART_REQUIRED =
        "Restart your game to turn Poly+ multiplayer back on."
    private const val SESSION_REJECTED =
        "Poly+ multiplayer is waiting for your Minecraft account to sign in again."
    private const val SIGN_IN_LIMITED =
        "Minecraft is limiting sign-ins right now. Wait a few minutes, then press Try again in Socials."

    private const val AUTH_READY_TIMEOUT_MS = 15_000L
    // EOS Connect auth expires after an hour, and gg.sona.eos doesn't expose EOS_Connect_AddNotifyAuthExpiration
    private const val AUTH_REFRESH_INTERVAL_MS = 50 * 60_000L
    private const val JOIN_HANDSHAKE_TIMEOUT_MS = 15_000L
    private const val REJOIN_COOLDOWN_MS = 2_000L
    private const val CHANNEL_CLOSE_TIMEOUT_MS = 250L
    private const val MAX_STALL_RECOVERIES = 2
    private const val STALL_RESTART_READY_TIMEOUT_MS = 20_000L
    private const val EOS_SDK_PACKAGE = "gg.sona.eos"
    private const val JOIN_INVITE_PROPERTY = "polyplus.joinInvite"
    private const val STALL_UNRECOVERABLE = "Poly+ multiplayer stopped responding. Restart your game, and if you see this message, please report it at https://polyfrost.org/discord."

    data class JoinTarget(val host: EosProductUserId, val socket: EosP2PSocketId)

    private val loggedJoin = AtomicReference<SocketAddress?>()

    /** Proxies send a new login packet on every backend switch, so one line per connection */
    @JvmStatic
    fun logJoin(address: SocketAddress?, typedAddress: String?) {
        if (address !is InetSocketAddress || address.hostString == P2P_PLACEHOLDER_IP || loggedJoin.getAndSet(address) === address) return
        //? if > 1.8.9 {
        val typed = typedAddress?.let(ServerAddress::parseString)
        LOGGER.info("Joined multiplayer server {}, {}", typed?.host ?: address.hostString, typed?.port ?: address.port)
        //?} else {
        /*LOGGER.info("Joined multiplayer server {}, {}", address.hostString, address.port)
        *///?}
    }

    private fun logLeave() {
        if (loggedJoin.getAndSet(null) != null) LOGGER.info("Disconnected from server")
    }

    fun earlyInitialize() {
        val unsupported = EosNativeSupport.unsupportedReason
        if (unsupported == null) {
            applyConsent()
        } else {
            LOGGER.warn("Not starting EOS on {}: {}", EosNativeSupport.platform, unsupported)
            _status.value = EosStatus.Failed(unsupported)
        }

        SessionsRepository.acceptedInvites
            .onEach { invite -> PolyPlusClient.SCOPE.launch { handleAcceptedInvite(invite) } }
            .launchIn(PolyPlusClient.SCOPE)
        registerLaunchInviteJoin()

        HostSharedPack.registerConfigurationHook()

        //? if > 1.8.9 {
        ClientPlayConnectionEvents.JOIN.register { handler, _, client -> logJoin(handler.connection.remoteAddress, client.currentServer?.ip) }
        ClientConfigurationConnectionEvents.DISCONNECT.register { _, _ -> logLeave() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            logLeave()
            joinedSessionId = null
            stopHosting()
            PackHttpBridge.setPackSource(null)
            if (_rejoinSessionId.value != null) SessionsRepository.refreshIncoming()
        }
        //?}

        if (unsupported == null) eventHandler<TickEvent.End> { checkForStalledEos() }
    }

    //? if = 1.8.9 {
    /*@JvmStatic
    fun onClientDisconnected() {
        logLeave()
        joinedSessionId = null
        stopHosting()
        PackHttpBridge.setPackSource(null)
        if (_rejoinSessionId.value != null) SessionsRepository.refreshIncoming()
    }
    *///?}

    private val consentLock = Any()

    fun applyConsent() {
        if (EosNativeSupport.unsupportedReason != null) return

        synchronized(consentLock) {
            if (PrivacyConsent.allowsOnlineServices()) {
                if (bridge != null || starting) return
                if (shutDownForConsent) {
                    _status.value = EosStatus.Failed(RESTART_REQUIRED)
                    return
                }
                starting = true
                _status.value = EosStatus.Connecting
                PolyPlusClient.SCOPE.launch {
                    val candidate = EosSdkBridge()
                    val started = runCatching {
                        withContext(Dispatchers.IO) {
                            if (candidate.initialize()) {
                                candidate
                            } else {
                                LOGGER.error("EOS did not start; P2P hosting/joining is unavailable")
                                null
                            }
                        }
                    }.onFailure { LOGGER.error("Starting EOS failed; P2P hosting/joining is unavailable", it) }
                        .getOrNull()
                    if (started == null) {
                        withContext(NonCancellable + Dispatchers.IO) { candidate.shutdown() }
                    }

                    val abandoned = synchronized(consentLock) {
                        starting = false
                        when {
                            started == null -> {
                                if (PrivacyConsent.allowsOnlineServices()) {
                                    _status.value = EosStatus.Failed("Unable to start Poly+ multiplayer services.")
                                }
                                false
                            }
                            PrivacyConsent.allowsOnlineServices() -> {
                                install(started)
                                false
                            }
                            else -> {
                                shutDownForConsent = true
                                true
                            }
                        }
                    }
                    if (abandoned && started != null) {
                        LOGGER.info("Consent was withdrawn while EOS was starting; shutting it back down.")
                        withContext(Dispatchers.IO) { started.shutdown() }
                    }
                }
            } else {
                _status.value = EosStatus.Failed(CONSENT_REQUIRED)
                val running = bridge ?: run {
                    if (starting) LOGGER.info("Consent withdrawn while EOS was starting; it will not be installed.")
                    return
                }
                LOGGER.info("Consent withdrawn; shutting EOS down.")
                bridge = null
                authJob?.cancel()
                //? if > 1.8.9
                EosVoicechatBridge.uninstall()
                P2PPackTransport.uninstall()
                shutDownForConsent = true
                stopHosting()
                PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
                    closeLiveConnections()
                    EosP2PChannel.Holder.bridge = null
                    running.shutdown()
                }
            }
        }
    }

    private fun closeLiveConnections() {
        val channels = P2PChannelRegistry.allChannels().toList()
        if (channels.isEmpty()) return
        LOGGER.info("Closing {} live P2P connection(s) before EOS shuts down", channels.size)
        channels.forEach { channel ->
            runCatching { channel.close().await(CHANNEL_CLOSE_TIMEOUT_MS) }
                .onSuccess { closed ->
                    if (!closed) {
                        LOGGER.warn(
                            "A P2P channel did not close within {}ms; its peer will see a read timeout rather than a clean disconnect",
                            CHANNEL_CLOSE_TIMEOUT_MS,
                        )
                    }
                }
                .onFailure { LOGGER.warn("Failed to close a P2P channel", it) }
        }
    }

    private fun install(bridge: EosSdkBridge) {
        this.bridge = bridge
        EosP2PChannel.Holder.bridge = bridge

        bridge.setRelayControl(forceRelays = hostingRelay || voiceRelay || sceneRelay)
        bridge.setInboundPacketHandler { received ->
            if (P2PPackTransport.handlePacket(received)) return@setInboundPacketHandler
            if (PartyMesh.handlePacket(received)) return@setInboundPacketHandler
            if (SceneTransfer.handlePacket(received)) return@setInboundPacketHandler
            //? if > 1.8.9
            if (EosVoicechatBridge.handlePacket(received)) return@setInboundPacketHandler

            val channel = P2PChannelRegistry.get(received.socket, received.remote)
            if (channel == null) {
                LOGGER.warn("Dropping EOS P2P packet on socket {} from unregistered peer {}", received.socket, received.remote)
            } else {
                channel.deliverInbound(received.remote, received.data)
            }
        }
        bridge.setLoginLostHandler { authenticate(bridge) }
        P2PPackTransport.install(bridge)
        //? if > 1.8.9
        EosVoicechatBridge.install(bridge)

        authenticate(bridge)
    }

    private var stallReported = false
    private var stallRecoveries = 0
    private var lastStallCheckMs = 0L
    private var suppressStallUntilMs = 0L

    private fun checkForStalledEos() {
        val bridge = this.bridge ?: return
        val now = EosTickHealth.monotonicMs()
        val lastCheck = lastStallCheckMs
        lastStallCheckMs = now

        if (!EosTickHealth.isObservationTrustworthy(lastCheck, now)) {
            suppressStallUntilMs = now + EosTickHealth.STALL_THRESHOLD_MS
        }
        if (now < suppressStallUntilMs) return

        if (!bridge.isStalled()) {
            if (stallReported) {
                stallReported = false
                LOGGER.info("The EOS tick thread is responding again")
                if (bridge.isLoggedIn) _status.value = EosStatus.Ready else authenticate(bridge)
            }
            return
        }
        if (stallReported) return

        stallReported = true
        val threads = Thread.getAllStackTraces()
        val stuck = threads.entries.firstOrNull { it.key.name == EosTickHealth.THREAD_NAME }
        val alsoInSdk = threads
            .filterKeys { it.name != EosTickHealth.THREAD_NAME }
            .filterValues { stack -> stack.any { it.className.startsWith(EOS_SDK_PACKAGE) } }
        val description = "${EosTickHealth.THREAD_NAME} hasn't ticked in over ${EosTickHealth.STALL_THRESHOLD_MS}ms"
        LOGGER.error(
            "{}.\n{}{}",
            description,
            stuck?.value?.let { renderStack("Stuck ${EosTickHealth.THREAD_NAME} thread", it) }
                ?: "The ${EosTickHealth.THREAD_NAME} thread is gone entirely.",
            alsoInSdk.entries.joinToString("") { (thread, stack) ->
                "\n" + renderStack("Thread ${thread.name} is also inside the EOS SDK", stack)
            },
        )
        stuck?.let { (thread, stack) -> PolyPlusSentry.captureStalledThread(thread, stack, description, alsoInSdk) }

        if (!restartStalledEos(bridge)) {
            // retrying logins would only time out and bury this message
            synchronized(consentLock) { if (isCurrent(bridge)) authJob?.cancel() }
            _status.value = EosStatus.Failed(STALL_UNRECOVERABLE)
        }
    }

    private fun renderStack(label: String, stack: Array<StackTraceElement>): String =
        stack.joinToString("\n\tat ", prefix = "$label:\n\tat ")

    private fun restartStalledEos(stalled: EosSdkBridge): Boolean {
        if (EosSdkBridge.isSdkRetired) return false
        if (!PrivacyConsent.allowsOnlineServices()) return false
        if (stallRecoveries >= MAX_STALL_RECOVERIES) {
            LOGGER.error("Not restarting EOS again after {} stall(s) this session", stallRecoveries)
            return false
        }

        synchronized(consentLock) {
            if (bridge !== stalled || starting) return false
            stallRecoveries++
            starting = true
            bridge = null
            authJob?.cancel()
            stallReported = false
            //? if > 1.8.9
            EosVoicechatBridge.uninstall()
            P2PPackTransport.uninstall()
            _status.value = EosStatus.Connecting
        }

        LOGGER.warn("Restarting EOS after a stalled tick thread ({} of {})", stallRecoveries, MAX_STALL_RECOVERIES)
        stopHosting()
        stalled.abandon()

        PolyPlusClient.SCOPE.launch {
            withContext(Dispatchers.IO) {
                closeLiveConnections()
                EosP2PChannel.Holder.bridge = null
            }

            val candidate = EosSdkBridge()
            val started = runCatching {
                withContext(Dispatchers.IO) { candidate.takeIf { it.initialize() } }
            }.onFailure { LOGGER.error("Could not restart EOS after a stall", it) }.getOrNull()

            if (started == null) {
                withContext(NonCancellable + Dispatchers.IO) { candidate.shutdown() }
            }

            val abandoned = synchronized(consentLock) {
                starting = false
                when {
                    started == null -> {
                        _status.value = EosStatus.Failed(STALL_UNRECOVERABLE)
                        false
                    }
                    PrivacyConsent.allowsOnlineServices() -> {
                        install(started)
                        false
                    }
                    else -> {
                        shutDownForConsent = true
                        true
                    }
                }
            }
            if (started == null) return@launch
            if (abandoned) {
                LOGGER.info("Consent was withdrawn while EOS was restarting, shutting it back down.")
                withContext(Dispatchers.IO) { started.shutdown() }
            } else {
                awaitRestartedReadiness(started)
            }
        }
        return true
    }

    private suspend fun awaitRestartedReadiness(restarted: EosSdkBridge) {
        val settled = withTimeoutOrNull(STALL_RESTART_READY_TIMEOUT_MS.milliseconds) {
            status.first { it == EosStatus.Ready || it is EosStatus.Failed }
        }
        if (settled != null || !isCurrent(restarted)) return
        LOGGER.error("The restarted EOS bridge never came up within {}ms; multiplayer needs a game restart", STALL_RESTART_READY_TIMEOUT_MS)
        _status.value = EosStatus.Failed(STALL_UNRECOVERABLE)
    }

    fun reconnect() {
        val bridge = this.bridge ?: return
        stopHosting()
        val mode = bridge.mode
        if (mode != null && mode != EosMode.current) restartForMode(bridge) else authenticate(bridge)
    }

    private fun restartForMode(old: EosSdkBridge) {
        synchronized(consentLock) {
            if (bridge !== old || starting) return
            bridge = null
            authJob?.cancel()
            //? if > 1.8.9
            EosVoicechatBridge.uninstall()
            P2PPackTransport.uninstall()
            _status.value = EosStatus.Connecting
        }
        LOGGER.info("The API URL now uses the {} EOS app; restarting EOS", EosMode.current)
        PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
            closeLiveConnections()
            EosP2PChannel.Holder.bridge = null
            old.shutdown(retireSdk = false)
            applyConsent()
        }
    }

    // skips the remaining backoff of a failed login, since a stalled bridge would only time out
    fun retryLoginNow() {
        val bridge = this.bridge ?: return
        if (_status.value is EosStatus.Failed && !bridge.isStalled()) authenticate(bridge)
    }

    private fun isCurrent(bridge: EosSdkBridge): Boolean = this.bridge === bridge

    // logs in now, then keeps the login alive: retries with backoff on failure and refreshes it ahead of expiry
    private fun authenticate(bridge: EosSdkBridge) {
        synchronized(consentLock) {
            if (!isCurrent(bridge)) return
            _status.value = EosStatus.Connecting
            authJob?.cancel()
            authJob = PolyPlusClient.SCOPE.launch {
                var failures = 0
                while (isCurrent(bridge)) {
                    if (PolyAuthorization.isSignInBlocked()) {
                        if (_status.value != EosStatus.Ready) _status.value = EosStatus.Failed(signInBlockedReason())
                        delay(5_000L)
                        continue
                    }
                    if (authenticateOnce(bridge, failures)) {
                        failures = 0
                        delay(AUTH_REFRESH_INTERVAL_MS.milliseconds)
                    } else if (!PolyAuthorization.isSignInBlocked()) {
                        delay(reconnectDelay(++failures).milliseconds)
                    }
                }
            }
        }
    }

    private fun signInBlockedReason(): String =
        if (PolyAuthorization.isSessionRejected()) SESSION_REJECTED else SIGN_IN_LIMITED

    private suspend fun authenticateOnce(bridge: EosSdkBridge, failures: Int): Boolean {
        // a failed refresh shouldn't kill a login that is still valid
        val refreshing = _status.value == EosStatus.Ready && bridge.isLoggedIn

        fun fail(message: String, error: Throwable, reason: String): Boolean {
            if (failures == 0) {
                LOGGER.error(message, error)
            } else {
                LOGGER.warn("{} (retry {}): {}", message, failures, error.toString())
            }
            if (isCurrent(bridge) && !refreshing) _status.value = EosStatus.Failed(reason)
            return false
        }

        val user = EosConnectAuth.login(bridge).getOrElse {
            if (!isCurrent(bridge)) return false
            if (it.isSignInBlocked()) {
                if (!refreshing) _status.value = EosStatus.Failed(signInBlockedReason())
                return false
            }
            if (failures == 0) {
                EosFailureDiagnosis
                    .explain(EosFailureDiagnosis.openFileDescriptors(), PolyConnection.isConnected)
                    ?.let(LOGGER::error)
            }
            return fail("EOS Connect login failed; P2P hosting/joining is unavailable", it, "Unable to connect to Poly+ multiplayer services.")
        }

        if (!isCurrent(bridge)) {
            LOGGER.info("Discarding an EOS login that finished after the transport was detached")
            return false
        }

        AccountApi.linkPuid(user.raw).getOrElse {
            return fail("Failed to link EOS ProductUserId with the backend", it, "Unable to link your account for multiplayer sessions.")
        }
        if (isCurrent(bridge)) _status.value = EosStatus.Ready

        bridge.queryNatType().onSuccess { LOGGER.info("EOS P2P NAT type: {}", it) }
        return true
    }

    fun socketFor(sessionId: String): EosP2PSocketId = EosP2PSocketId(sessionId.replace("-", "").take(32))

    private fun joinSocketFor(session: EosP2PSocketId): EosP2PSocketId =
        EosP2PSocketId(session.name.take(EosSdkBridge.SESSION_SOCKET_PREFIX_LENGTH) + "%04x".format(Random.nextInt(0x10000)))

    @JvmStatic
    fun canRejoin(): Boolean = _rejoinSessionId.value != null

    @JvmStatic
    fun rejoin() {
        val session = _rejoinSessionId.value ?: return
        val now = EosTickHealth.monotonicMs()
        if (now - lastRejoinMs < REJOIN_COOLDOWN_MS) return
        lastRejoinMs = now
        SessionsRepository.rejoin(session)
    }

    fun forgetRejoin() {
        _rejoinSessionId.value = null
    }

    fun setPrivateRelay(enabled: Boolean) {
        hostingRelay = enabled
        bridge?.setRelayControl(forceRelays = hostingRelay || voiceRelay || sceneRelay)
    }

    fun setVoiceRelay(enabled: Boolean) {
        if (voiceRelay == enabled) return
        voiceRelay = enabled
        bridge?.setRelayControl(forceRelays = hostingRelay || voiceRelay || sceneRelay)
    }

    fun setSceneRelay(enabled: Boolean) {
        if (sceneRelay == enabled) return
        sceneRelay = enabled
        bridge?.setRelayControl(forceRelays = hostingRelay || voiceRelay || sceneRelay)
    }

    suspend fun beginHostingSession(privateRelay: Boolean = false, autoShareResourcePack: Boolean = false): Result<SessionResponse> {
        val bridge = this.bridge ?: return Result.failure(IllegalStateException("P2P transport is not installed"))
        val localUser = bridge.localUser
            ?: return Result.failure(IllegalStateException("Not logged into EOS Connect yet"))

        setPrivateRelay(privateRelay)

        return SessionsApi.create().onSuccess { session ->
            if (autoShareResourcePack) HostSharedPack.enable() else HostSharedPack.disable()
            _currentSessionId.value = session.id
            sessionOwner = localProfileId()
            forgetRejoin()
            val socket = socketFor(session.id)
            P2PListenContext.setPendingListen(socket, localUser)
            SessionsApi.updateEosSessionId(session.id, socket.name)
                .onFailure { LOGGER.error("Failed to record EOS session id for session {}", session.id, it) }
        }
    }

    fun stopHosting() {
        HostSharedPack.disable()
        val sessionId = currentSessionId ?: return
        val owner = sessionOwner
        _currentSessionId.value = null
        sessionOwner = null
        if (owner != null && owner != localProfileId()) return
        SessionsRepository.close(sessionId)
    }

    private fun localProfileId(): UUID? = runCatching { Minecraft.getInstance().user.profileId }.getOrNull()

    private fun registerLaunchInviteJoin() {
        val inviteId = System.getProperty(JOIN_INVITE_PROPERTY)?.toIntOrNull() ?: return
        val handler: (FramebufferRenderEvent.End) -> Boolean = {
            val screen = ClientPlatform.currentScreen()
            val onMainMenu = when {
                MainMenuReplacement.isMenu(screen) -> true
                screen is TitleScreen -> !MainMenuReplacement.replacesTitleScreen()
                else -> false
            }
            if (onMainMenu) PolyPlusClient.SCOPE.launch { joinLaunchInvite(inviteId) }
            onMainMenu
        }
        eventHandler(handler)
    }

    private suspend fun joinLaunchInvite(inviteId: Int) {
        if (!awaitEosReady()) {
            LOGGER.error("Gave up waiting for EOS Connect readiness; cannot join invite {}", inviteId)
            val reason = (status.value as? EosStatus.Failed)?.reason ?: "Poly+ multiplayer took too long to connect."
            Notifications.error("PolyPlus", reason)
            return
        }

        val invites = SessionsApi.incomingInvites().getOrElse {
            LOGGER.error("Failed to load session invite {}", inviteId, it)
            Notifications.error("PolyPlus", it.toUserMessage("Couldn't load your world invite."))
            return
        }
        val invite = invites.find { it.id == inviteId }
        if (invite == null) {
            LOGGER.warn("Session invite {} from the launch arguments is no longer open", inviteId)
            Notifications.error("PolyPlus", "This world invite has expired.")
            return
        }
        SessionsRepository.accept(invite)
    }

    private suspend fun awaitEosReady(): Boolean {
        if (status.value == EosStatus.Ready) return true
        retryLoginNow()
        LOGGER.info("Waiting for EOS Connect to be ready")
        return withTimeoutOrNull(AUTH_READY_TIMEOUT_MS.milliseconds) {
            status.first { it == EosStatus.Ready || it is EosStatus.Failed }
        } == EosStatus.Ready
    }

    private suspend fun handleAcceptedInvite(invite: SessionInvite) {
        val bridge = this.bridge
        if (bridge == null) {
            LOGGER.error("Accepted session invite {} but the P2P transport isn't installed", invite.id)
            return
        }

        if (!awaitEosReady()) {
            LOGGER.error("Gave up waiting for EOS Connect readiness; cannot join session {}", invite.sessionId)
            return
        }

        val hostPuid = invite.eosProductUserId
        if (hostPuid == null) {
            LOGGER.error(
                "Host {} hasn't linked an EOS ProductUserId yet (they need to complete " +
                    "EOS Connect login, which calls POST /account/link-puid); cannot join over P2P",
                invite.sender,
            )
            return
        }

        val advertised = socketFor(invite.eosSessionId ?: invite.sessionId)
        val socket = joinSocketFor(advertised)
        val target = JoinTarget(EosProductUserId(hostPuid), socket)
        joinedSessionId = invite.sessionId
        _rejoinSessionId.value = invite.sessionId
        LOGGER.info("Resolved join target for session {}: host={} socket={}", invite.sessionId, hostPuid, socket)
        if (attemptJoin(bridge, target)) return
        if (_rejoinSessionId.value != invite.sessionId || ClientPlatform.currentScreen() !is ConnectScreen) return
        LOGGER.info("Retrying session {} on the advertised socket {}", invite.sessionId, advertised)
        attemptJoin(bridge, JoinTarget(target.host, advertised))
    }

    private suspend fun attemptJoin(bridge: EosSdkBridge, target: JoinTarget): Boolean {
        val established = AtomicBoolean(false)
        val handle = bridge.addConnectionStateHandler(target.socket) { event ->
            if (event.remote != target.host) return@addConnectionStateHandler
            if (event is EosSdkBridge.ConnectionStateEvent.Established) established.set(true)
        }

        LOGGER.info("Joining session socket {}", target.socket)
        onJoinTargetResolved(target)

        delay(JOIN_HANDSHAKE_TIMEOUT_MS.milliseconds)
        bridge.removeNotificationHandler(handle)

        if (established.get()) return true

        LOGGER.error("The host never accepted our P2P connection on socket {} within {}ms", target.socket, JOIN_HANDSHAKE_TIMEOUT_MS)
        P2PConnectionContext.clearPendingJoin(target)
        bridge.closeConnection(target.socket, target.host)
        return false
    }

    private fun onJoinTargetResolved(target: JoinTarget) {
        P2PConnectionContext.setPendingJoin(target)
        PackHttpBridge.setPackSource(target.host)

        val minecraft = Minecraft.getInstance()
        //? if = 1.8.9 {
        /*minecraft.execute {
            val screen = ConnectScreen(TitleScreen(), minecraft, P2P_PLACEHOLDER_IP, 2)
            minecraft.setCurrentServerEntry(ServerListEntry("PolyPlus P2P session", P2P_PLACEHOLDER_IP, false))
            minecraft.setScreen(screen)
        }
        *///?} else {
        val address = ServerAddress.parseString("$P2P_PLACEHOLDER_IP:2")
        val serverData = ServerData(
            "PolyPlus P2P session",
            P2P_PLACEHOLDER_IP,
            ServerData.Type.OTHER,
        )

        minecraft.execute {
            ConnectScreen.startConnecting(
                TitleScreen(),
                minecraft,
                address,
                serverData,
                false,
                null,
            )
        }
        //?}

    }
}
