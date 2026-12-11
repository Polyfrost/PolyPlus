package org.polyfrost.polyplus.client.party

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.eos.EosRtcSupport
import org.polyfrost.polyplus.client.network.http.responses.MemberVoice
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.VoiceProviderId
import org.polyfrost.polyplus.client.network.http.responses.VoiceTransport
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.party.soundboard.Soundboard
import org.polyfrost.polyplus.client.party.soundboard.SoundboardStream
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.SocialOverlay
import org.polyfrost.polyplus.client.utils.ClientPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object PartyVoice {
    private val LOGGER = LogManager.getLogger()

    private const val RTC_RETRY_MS = 5 * 60_000L
    private const val VAD_HANGOVER_MS = 400L
    private const val SILENCE_HINT_MS = 10_000L
    private const val LEVEL_EVERY_FRAMES = 3
    private const val SPEECH_PROBABILITY = 0.5f
    private const val AUTO_FLOOR = 0.001f
    private const val CONNECT_TIMEOUT_MS = 20_000L

    private val ECHO_TAP_FAILED = VoiceAvailability.Unavailable("Doesn't work with echo cancellation on this computer")
    private val NOT_ON_SYSTEM = VoiceAvailability.Unavailable("Not available on this system")
    private val RETRYING = VoiceAvailability.Unavailable("Couldn't connect. Trying again soon")
    private val CHECKING = VoiceAvailability.Unavailable("Checking your audio devices")

    data class Ui(
        val inVoice: Boolean = false,
        val transport: VoiceTransport? = null,
        val muted: Boolean = false,
        val deafened: Boolean = false,
        val micBlocked: Boolean = false,
        val micSilent: Boolean = false,
        val blockedNotice: String? = null,
        val talking: Boolean = false,
        val speaking: Set<String> = emptySet(),
        val noticeOpen: Boolean = false,
        val micTest: Boolean = false,
        val micTestFailed: Boolean = false,
        val soundsReady: Boolean = false,
        val elsewhere: Boolean = false,
        val cantJoin: Boolean = false,
        val connectFailed: Boolean = false,
        val waiting: Int = 0,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui = _ui.asStateFlow()

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel = _inputLevel.asStateFlow()

    @Volatile private var inVoice = false
    @Volatile private var muted = false
    @Volatile private var deafened = false
    @Volatile private var micBlocked = false
    @Volatile private var pttHeld = false
    @Volatile private var ptmHeld = false
    @Volatile private var controllerPttHeld = false
    @Volatile private var rtcFailedAt = 0L
    @Volatile private var rtcSessionFailed = false
    @Volatile private var linuxRtcChecked = false
    @Volatile private var linuxRtcReady = false
    @Volatile private var session: VoiceSession? = null
    @Volatile private var pending: VoiceSession? = null
    private val active: VoiceTransport? get() = session?.provider?.id?.transport
    @Volatile private var talking = false
    @Volatile private var selfHardMuted = false
    @Volatile private var noticeOpen = false
    @Volatile private var capture: VoiceStream? = null
    @Volatile private var lastLoud = 0L
    @Volatile private var silentSince = 0L
    @Volatile private var micHeard = false
    @Volatile private var micSilent = false
    @Volatile private var micTest = false
    @Volatile private var micTestFailed = false
    @Volatile private var suppressor: NoiseSuppressor? = null
    private val suppressorLock = Any()
    @Volatile private var captureToken = 0
    @Volatile private var soundClockStarted = false
    private val silence = ShortArray(PartyAudio.FRAME_SAMPLES)
    private var levelPeak = 0f
    private var levelFrames = 0
    private var speakingPlayers: Set<String> = emptySet()
    private var autoJoinedParty: String? = null
    private var voicePartyId: String? = null
    @Volatile private var elsewhere = false
    @Volatile private var rejected = false
    @Volatile private var rejectedParty: Party? = null
    @Volatile private var cantJoin = false
    @Volatile private var connectFailed = false
    @Volatile private var waiting = 0
    @Volatile private var lastLinkedAt = 0L
    @Volatile private var lastErrorCode: String? = null
    @Volatile private var lastErrorSource: String? = null
    @Volatile private var lastErrorAt = 0L

    internal class Diagnostics(
        val provider: VoiceProvider?,
        val pending: VoiceProvider?,
        val micHeard: Boolean,
        val lastErrorCode: String?,
        val lastErrorSource: String?,
        val lastErrorAt: Long,
    )

    internal fun diagnostics(): Diagnostics = Diagnostics(session?.provider, pending?.provider, micHeard, lastErrorCode, lastErrorSource, lastErrorAt)

    private fun recordError(code: String, source: String) {
        lastErrorCode = code
        lastErrorSource = source
        lastErrorAt = System.currentTimeMillis()
    }

    private val launcher: String? by lazy {
        runCatching {
            val parent = ProcessHandle.current().parent().orElse(null) ?: return@runCatching null
            val command = parent.info().command().orElse(null) ?: return@runCatching null
            Regex("([^/]+)\\.app/").find(command)?.groupValues?.get(1) ?: command.substringAfterLast('/').substringAfterLast('\\')
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.startsWith("java", ignoreCase = true) }
    }

    fun join() {
        val party = PartyRepository.party.value ?: return
        if (!PolyPlusConfig.voiceEnabled) return
        if (!PolyPlusConfig.voiceNoticeAccepted) {
            noticeOpen = true
            publish()
            return
        }
        if (inVoice) return
        LOGGER.info("Joining party voice for party {}", party.id)
        startSoundClock()
        elsewhere = false
        rejected = false
        rejectedParty = null
        connectFailed = false
        lastLinkedAt = System.currentTimeMillis()
        inVoice = true
        voicePartyId = party.id
        micBlocked = false
        startCapture()
        publish()
    }

    fun acceptNotice() {
        PolyPlusConfig.voiceNoticeAccepted = true
        PolyPlusConfig.save()
        noticeOpen = false
        join()
    }

    fun dismissNotice() {
        noticeOpen = false
        publish()
    }

    fun leave() {
        if (!inVoice) return
        inVoice = false
        stopTransport()
        if (!micTest) stopCapture()
        Soundboard.onVoiceStopped()
        SoundboardStream.reset()
        VoiceLinks.reset()
        VoiceAnnouncer.reset()
        talking = false
        speakingPlayers = emptySet()
        connectFailed = false
        waiting = 0
        publish()
    }

    fun retryConnect() {
        if (!inVoice) return
        LOGGER.info("Retrying the party voice connection")
        connectFailed = false
        lastLinkedAt = System.currentTimeMillis()
        stopTransport()
        publish()
    }

    fun toggleMute() {
        muted = !muted
        session?.setMuted(muted)
        publish()
    }

    fun toggleDeafen() {
        deafened = !deafened
        session?.setDeafened(deafened)
        publish()
    }

    fun onToggleMuteKey() {
        if (!inVoice) return
        toggleMute()
        notifyKey(if (muted) "Muted" else "Unmuted")
    }

    fun onToggleDeafenKey() {
        if (!inVoice) return
        toggleDeafen()
        notifyKey(if (deafened) "Deafened" else "Undeafened")
    }

    fun onJoinLeaveKey() {
        if (inVoice) {
            leave()
            notifyKey("Left party voice")
            return
        }
        if (PartyRepository.party.value == null) return
        join()
        when {
            noticeOpen -> SocialOverlay.open()
            inVoice -> notifyKey("Joined party voice")
        }
    }

    fun onVoiceElsewhere(active: Boolean) {
        ClientPlatform.runOnMain {
            elsewhere = active
            if (active && inVoice) {
                LOGGER.info("Party voice moved to another connection of this account")
                leave()
            }
            publish()
        }
    }

    fun onCantJoinVoice() {
        ClientPlatform.runOnMain {
            LOGGER.info("Party voice join rejected: no voice provider in common")
            recordError("no_common_provider", "backend")
            rejected = true
            rejectedParty = PartyRepository.party.value
            cantJoin = true
            if (inVoice) leave()
            publish()
        }
    }

    private fun notifyKey(message: String) {
        runCatching { Notifications.builder("Party Voice", message).duration(1500f).send() }
            .onFailure { LOGGER.warn("Could not show the party voice notification", it) }
    }

    fun retryMic() {
        if (!inVoice) return
        micBlocked = false
        stopCapture()
        startCapture()
        publish()
    }

    fun setMicTest(enabled: Boolean) {
        if (micTest == enabled && !(enabled && micTestFailed)) return
        micTest = enabled
        micTestFailed = false
        LocalMonitor.setHearSelf(enabled)
        if (enabled) {
            if (inVoice && micBlocked) micBlocked = false
            startCapture()
        } else if (!inVoice) {
            stopCapture()
        }
        publish()
    }

    fun canSendSounds(): Boolean = inVoice && !deafened && !soundboardBlocked() && soundTransportReady()

    private fun soundTransportReady(): Boolean = session?.soundReady() == true

    private fun startSoundClock() {
        if (soundClockStarted) return
        soundClockStarted = true
        val clock = Executors.newSingleThreadScheduledExecutor { task -> Thread(task, "polyplus-soundboard").apply { isDaemon = true } }
        clock.scheduleAtFixedRate({
            runCatching { if (inVoice && capture == null) SoundboardStream.pump(active, canSendSounds()) }
                .onFailure { LOGGER.warn("Soundboard clock failed", it) }
        }, PartyAudio.FRAME_MILLIS, PartyAudio.FRAME_MILLIS, TimeUnit.MILLISECONDS)
    }

    fun soundboardBlocked(): Boolean = PartyRepository.party.value?.let { PartyRepository.self(it)?.soundboardMuted } == true

    fun onPushToTalk(state: Boolean) {
        pttHeld = state
    }

    fun onPushToMute(state: Boolean) {
        ptmHeld = state
    }

    fun onControllerPushToTalk(state: Boolean) {
        controllerPttHeld = state
    }

    fun onSettingsChanged(restartAudio: Boolean = false) {
        if (EchoReference.enabled != PolyPlusConfig.voiceEchoCancellation) {
            EchoReference.setEnabled(PolyPlusConfig.voiceEchoCancellation)
            if (session?.provider == RtcVoiceProvider) stopTransport() else dropPending()
            PartyPresence.forceSend()
        }
        if (active == VoiceTransport.P2p) P2PSessionManager.setVoiceRelay(PolyPlusConfig.voiceHideIp)
        if (!restartAudio) return
        LocalMonitor.restart()
        if (!inVoice) {
            if (micTest) {
                stopCapture()
                startCapture()
            }
            return
        }
        if (!micBlocked) {
            stopCapture()
            startCapture()
        }
        val party = PartyRepository.party.value
        if (party != null) session?.restartAudio(VoiceRoom(party.id))
    }

    fun onCaptureFailed() {
        val testing = micTest
        if (testing) {
            LOGGER.warn("The microphone gave nothing during the mic test")
            micTest = false
            micTestFailed = true
            LocalMonitor.setHearSelf(false)
        }
        if (!inVoice) {
            if (!testing) return
            stopCapture()
            publish()
            return
        }
        if (micBlocked) {
            publish()
            return
        }
        LOGGER.warn("The microphone gave nothing; party voice is listen-only until you retry")
        recordError("mic_capture_failed", "microphone")
        micBlocked = true
        talking = false
        session?.stopTransmit()
        pending?.stopTransmit()
        stopCapture()
        publish()
    }

    fun onRtcJoined() {
        PolyPlusClient.SCOPE.launch { RtcVoice.applyOutputDevice(PartyVoiceSettings.outputDevice()) }
    }

    fun rtcCapable(): Boolean = rtcAvailability() == VoiceAvailability.Available

    internal fun rtcAvailability(): VoiceAvailability {
        if (PolyPlusConfig.voiceEchoCancellation && EchoReference.tapFailed) return ECHO_TAP_FAILED
        if (rtcSessionFailed) return NOT_ON_SYSTEM
        val bridge = P2PSessionManager.activeBridge
        if (bridge?.rtcEnabled != true) {
            val eos = MeshVoiceProvider.eosAvailability()
            return if (bridge == null && eos is VoiceAvailability.Unavailable) eos else NOT_ON_SYSTEM
        }
        if (System.currentTimeMillis() - rtcFailedAt <= RTC_RETRY_MS) return RETRYING
        if (!EosRtcSupport.isLinux) return VoiceAvailability.Available
        checkLinuxRtc()
        return if (linuxRtcReady) VoiceAvailability.Available else CHECKING
    }

    private fun checkLinuxRtc() {
        if (linuxRtcChecked) return
        linuxRtcChecked = true
        PolyPlusClient.SCOPE.launch {
            val counts = RtcVoice.deviceCounts()
            if (counts != null && counts.first > 0 && counts.second > 0) {
                LOGGER.info("EOS voice on Linux found {} input and {} output device(s)", counts.first, counts.second)
                linuxRtcReady = true
            } else {
                LOGGER.warn("EOS voice on Linux found no usable devices ({}); using peer-to-peer voice", counts)
                rtcSessionFailed = true
            }
        }
    }

    private fun markRtcFailed(sessionWide: Boolean) {
        rtcFailedAt = System.currentTimeMillis()
        if (sessionWide && EosRtcSupport.isLinux) rtcSessionFailed = true
    }

    fun capabilities(): List<VoiceTransport> = VoiceProviders.available().mapNotNull { it.transport }

    private var voiceCache = MemberVoice()
    private var voiceCacheRtc = false
    private var voiceCacheP2p = false

    fun memberVoice(): MemberVoice {
        val rtc = RtcVoiceProvider.available()
        val p2p = MeshVoiceProvider.available()
        val transport = if (inVoice) active else null
        val preference = VoiceProviders.preference()
        val cached = voiceCache
        if (cached.inVoice == inVoice && cached.muted == muted && cached.deafened == deafened &&
            cached.micBlocked == micBlocked && cached.transport == transport &&
            voiceCacheRtc == rtc && voiceCacheP2p == p2p && cached.preference == preference
        ) {
            return cached
        }
        val fresh = MemberVoice(
            inVoice = inVoice,
            muted = muted,
            deafened = deafened,
            micBlocked = micBlocked,
            capabilities = buildList {
                if (rtc) add(VoiceTransport.Rtc)
                if (p2p) add(VoiceTransport.P2p)
            },
            transport = transport,
            providers = buildList {
                if (rtc) add(RtcVoiceProvider.id)
                if (p2p) add(MeshVoiceProvider.id)
            },
            preference = preference,
        )
        voiceCache = fresh
        voiceCacheRtc = rtc
        voiceCacheP2p = p2p
        return fresh
    }

    private fun startCapture() {
        if (capture != null) return
        EchoReference.setEnabled(PolyPlusConfig.voiceEchoCancellation)
        silentSince = 0L
        micHeard = false
        micSilent = false
        val token = synchronized(suppressorLock) { ++captureToken }
        val mic = PartyAudio.openCapture(PartyVoiceSettings.inputDevice(), PartyVoiceSettings::inputGain) { frame, level ->
            synchronized(suppressorLock) { if (token == captureToken) onFrame(frame, level) }
        }
        if (mic != null) {
            capture = mic
        } else {
            onCaptureFailed()
        }
    }

    private fun stopCapture() {
        capture?.stop()
        capture = null
        synchronized(suppressorLock) {
            captureToken++
            suppressor?.close()
            suppressor = null
            levelPeak = 0f
            levelFrames = 0
            _inputLevel.value = 0f
        }
    }

    private fun denoise(frame: ShortArray): Float? {
        val clean = PolyPlusConfig.voiceNoiseSuppression
        val current = synchronized(suppressorLock) {
            if (!clean && !PolyPlusConfig.voiceAutoSensitivity) {
                suppressor?.close()
                suppressor = null
                return null
            }
            suppressor ?: NoiseSuppressor.open()?.also { suppressor = it }
        } ?: return null
        return if (clean) current.process(frame, PartyVoiceSettings.noiseStrength() / 100f) else current.analyze(frame)
    }

    private fun reportLevel(level: Float) {
        levelPeak = max(levelPeak, level)
        if (++levelFrames < LEVEL_EVERY_FRAMES) return
        _inputLevel.value = levelPeak
        levelPeak = 0f
        levelFrames = 0
    }

    private fun onFrame(frame: ShortArray, level: Float) {
        val now = System.currentTimeMillis()
        if (EosRtcSupport.isMac && !micHeard) {
            if (level != 0f) {
                silentSince = 0L
                micHeard = true
                setMicSilent(false)
            } else if (muted || PartyVoiceSettings.inputGain() <= 0f) {
                silentSince = 0L
            } else if (silentSince == 0L) {
                silentSince = now
            } else if (now - silentSince >= SILENCE_HINT_MS) {
                setMicSilent(true)
            }
        }
        EchoReference.process(frame)
        val speech = denoise(frame)
        val voiceLevel = PartyAudio.rms(frame)
        reportLevel(voiceLevel)
        if (micTest) LocalMonitor.pushLoopback(frame)
        if (!inVoice) return
        val voiced = if (speech != null && PartyVoiceSettings.autoSensitivity()) {
            speech >= SPEECH_PROBABILITY && voiceLevel >= AUTO_FLOOR
        } else {
            voiceLevel >= PartyVoiceSettings.activityThreshold()
        }
        if (voiced) lastLoud = now
        val recent = now - lastLoud < VAD_HANGOVER_MS
        val gate = when (PartyVoiceSettings.inputMode()) {
            VoiceInputMode.PUSH_TO_TALK -> pttHeld || controllerPttHeld
            VoiceInputMode.PUSH_TO_MUTE -> recent && !ptmHeld
            VoiceInputMode.VOICE_ACTIVITY -> recent
        }
        val allowed = !muted && !deafened && !micBlocked && !selfHardMuted
        val talk = allowed && gate
        talking = talk
        session?.capture(frame, silence, talk)
        SoundboardStream.pump(active, canSendSounds())
    }

    private fun setMicSilent(silent: Boolean) {
        if (micSilent == silent) return
        micSilent = silent
        if (silent) {
            LOGGER.warn("The microphone has sent only silence so far; macOS may be blocking it")
            recordError("mic_silent", "microphone")
        }
        publish()
    }

    private fun desiredProvider(party: Party): VoiceProvider =
        if (VoiceProviders.partyProvider(party) == VoiceProviderId.EosRtc && rtcCapable()) RtcVoiceProvider else MeshVoiceProvider

    private fun stopTransport() {
        session = null
        pending = null
        VoiceProviders.all.forEach { it.shutdown() }
    }

    private fun dropPending() {
        val joining = pending ?: return
        pending = null
        if (joining.running) joining.leave()
    }

    private fun startTransport(provider: VoiceProvider, party: Party) {
        // Peer-to-peer keeps carrying audio until the EOS room is joined, so a failed RTC attempt doesn't drop the call.
        if (provider == RtcVoiceProvider && session?.provider == MeshVoiceProvider) {
            if (pending?.running != true) pending = provider.join(VoiceRoom(party.id), ::onRtcEnded).also { it.setDeafened(deafened) }
            return
        }
        stopTransport()
        session = provider.join(VoiceRoom(party.id), ::onRtcEnded)
        lastLinkedAt = System.currentTimeMillis()
        LOGGER.info("Party voice transport is now {}", provider.id.serializedName)
    }

    private fun onRtcEnded(outcome: RtcVoice.Outcome) {
        val reason = (outcome as? RtcVoice.Outcome.Failed)?.reason ?: outcome.javaClass.simpleName
        LOGGER.warn("EOS party voice ended ({}); moving to peer-to-peer voice", reason)
        recordError(reason, VoiceProviderId.EosRtc.serializedName)
        markRtcFailed(outcome !is RtcVoice.Outcome.WrongTransport)
        PartyPresence.forceSend()
    }

    private fun promoteRtc() {
        val joined = pending ?: return
        session?.leave()
        session = joined
        pending = null
        lastLinkedAt = System.currentTimeMillis()
        LOGGER.info("Party voice transport is now {}", joined.provider.id.serializedName)
    }

    fun tick() {
        migrateSensitivity()
        val party = PartyRepository.party.value
        if (party == null) {
            autoJoinedParty = null
            elsewhere = false
            rejected = false
            rejectedParty = null
            cantJoin = false
            if (inVoice) leave()
            if (noticeOpen) dismissNotice()
            return
        }
        if (inVoice && voicePartyId != party.id) leave()
        val self = PartyRepository.self(party)
        if (rejected && party !== rejectedParty && self?.canJoinVoice != false) {
            rejected = false
            rejectedParty = null
        }
        cantJoin = rejected || self?.canJoinVoice == false
        if (autoJoinedParty != party.id) {
            autoJoinedParty = party.id
            if (PolyPlusConfig.voiceAutoJoin && PolyPlusConfig.voiceNoticeAccepted) join()
        }
        if (!inVoice) {
            publish()
            return
        }
        val desired = desiredProvider(party)
        val current = session?.provider
        when {
            desired == RtcVoiceProvider && current == MeshVoiceProvider && pending?.joined == true -> promoteRtc()
            desired != current -> startTransport(desired, party)
            current == MeshVoiceProvider && pending?.running == true -> dropPending()
        }
        selfHardMuted = self?.voiceHardMuted == true
        mixPeers(party)
        publish()
    }

    private fun migrateSensitivity() {
        if (PolyPlusConfig.voiceSensitivityMigrated) return
        PolyPlusConfig.voiceSensitivityMigrated = true
        if (PolyPlusConfig.voiceNoticeAccepted) PolyPlusConfig.voiceAutoSensitivity = false
        PolyPlusConfig.save()
    }

    private fun mixPeers(party: Party) {
        val others = PartyRepository.others(party)
        val talkers = others.filter { it.online && it.state?.voice?.inVoice == true }
        val outputGain = PartyVoiceSettings.outputGain()
        val current = session
        ProximityMixer.mix(party, others, current, deafened, outputGain)
        val byPuid = others.mapNotNull { member -> member.eosProductUserId?.let { it to member.player } }.toMap()
        SoundboardStream.retain(byPuid.keys)
        VoiceAnnouncer.update(talkers.associate { it.player to PlayerNamesRepository.nameOr(it.player) })
        pending?.setDeafened(deafened)
        current?.setDeafened(deafened)
        current?.applyMix(outputGain, talkers.mapNotNullTo(HashSet()) { it.eosProductUserId })
        current?.setMuted(muted)
        val present = current?.participants?.value.orEmpty()
        val linked = when {
            current == null -> emptySet()
            current.provider.capabilities.mixesLocally -> present.mapTo(HashSet()) { it.productUserId }
            else -> present.mapNotNullTo(HashSet()) { participant -> participant.productUserId.takeIf { it in byPuid } }
        }
        VoiceLinks.tick(active, linked)
        if (current != null && !current.provider.capabilities.mixesLocally) EchoReference.checkTap(linked.isNotEmpty())
        val now = System.currentTimeMillis()
        val reachable = talkers.count { it.eosProductUserId != null }
        if (reachable == 0 || linked.isNotEmpty()) lastLinkedAt = now
        waiting = reachable
        val failed = current != null && now - lastLinkedAt > CONNECT_TIMEOUT_MS
        if (failed && !connectFailed) recordError("connect_timeout", current.provider.id.serializedName)
        connectFailed = failed
        val speaking = current?.speaking().orEmpty()
        speakingPlayers = speaking.mapNotNullTo(HashSet()) { byPuid[it] }.toSet()
    }

    private fun blockedNotice(): String? {
        if (!micBlocked && !micSilent) return null
        if (!EosRtcSupport.isMac) return "No microphone found. You can still hear your party."
        val name = launcher ?: "your launcher"
        if (!micBlocked) {
            return "Your microphone hasn't picked up any sound yet. If you're talking, macOS may not be giving $name " +
                "your microphone. Allow it in System Settings > Privacy & Security > Microphone if $name is listed there, " +
                "or play through OneLauncher. This goes away as soon as you're heard."
        }
        return "macOS isn't giving $name your microphone. Allow it in System Settings > Privacy & Security > Microphone " +
            "if $name is listed there, or play through OneLauncher to talk. You can still hear your party."
    }

    private var selfSpeakingBase: Set<String>? = null
    private var selfSpeakingId: String? = null
    private var selfSpeaking: Set<String> = emptySet()
    private var noticeKey = -1
    private var noticeText: String? = null

    private fun selfSpeakingWith(self: String): Set<String> {
        if (selfSpeakingBase === speakingPlayers && selfSpeakingId == self) return selfSpeaking
        val next = speakingPlayers + self
        selfSpeakingBase = speakingPlayers
        selfSpeakingId = self
        selfSpeaking = next
        return next
    }

    private fun noticeNow(): String? {
        val key = (if (micBlocked) 1 else 0) or (if (micSilent) 2 else 0)
        if (key == noticeKey) return noticeText
        noticeKey = key
        noticeText = blockedNotice()
        return noticeText
    }

    private fun publish() {
        val self = PartyRepository.localId()
        val talkingNow = talking && inVoice
        val speaking = if (talkingNow && self !in speakingPlayers) selfSpeakingWith(self) else speakingPlayers
        val transport = if (inVoice) active else null
        val silent = micSilent && !micBlocked
        val notice = noticeNow()
        val failed = inVoice && connectFailed
        val waitingNow = if (inVoice) waiting else 0
        val current = _ui.value
        if (current.inVoice == inVoice && current.transport == transport && current.muted == muted &&
            current.deafened == deafened && current.micBlocked == micBlocked && current.micSilent == silent &&
            current.blockedNotice == notice && current.talking == talkingNow && current.speaking == speaking &&
            current.noticeOpen == noticeOpen && current.elsewhere == elsewhere && current.cantJoin == cantJoin &&
            current.connectFailed == failed && current.waiting == waitingNow
        ) {
            return
        }
        _ui.value = Ui(
            inVoice = inVoice,
            transport = transport,
            muted = muted,
            deafened = deafened,
            micBlocked = micBlocked,
            micSilent = silent,
            blockedNotice = notice,
            talking = talkingNow,
            speaking = speaking,
            noticeOpen = noticeOpen,
            micTest = micTest,
            micTestFailed = micTestFailed,
            soundsReady = canSendSounds(),
            elsewhere = elsewhere,
            cantJoin = cantJoin,
            connectFailed = failed,
            waiting = waitingNow,
        )
    }
}
