package org.polyfrost.polyplus.client.party

import gg.sona.eos.EosPlatform
import gg.sona.eos.EosResult
import gg.sona.eos.common.ProductUserId
import gg.sona.eos.rtc.EosRtcAudioStatus
import gg.sona.eos.rtc.EosRtcParticipantStatus
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.eos.EosSdkBridge
import org.polyfrost.polyplus.client.network.http.PartyApi
import org.polyfrost.polyplus.client.network.http.PartyApiException
import org.polyfrost.polyplus.client.network.http.responses.VoiceTransport
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object RtcVoice {
    private val LOGGER = LogManager.getLogger()

    private const val MAX_BACKOFF_MS = 60_000L
    private const val VOLUME_STEP = 2f
    private const val VOLUME_INTERVAL_MS = 100L
    private const val UNCHANGED = 50f
    private const val CHUNK_SAMPLES = PartyAudio.SAMPLE_RATE / 100
    private const val DATA_CHANNEL_FLAG = 0x04

    sealed interface Outcome {
        object Left : Outcome
        object WrongTransport : Outcome
        class Failed(val reason: String) : Outcome
    }

    private class Volume(var value: Float, var at: Long)

    @Volatile private var job: Job? = null
    @Volatile private var bridge: EosSdkBridge? = null
    @Volatile private var room: String? = null
    @Volatile private var partyId: String? = null
    private class Hooks {
        val removals = ArrayList<(EosPlatform) -> Unit>()
    }

    @Volatile private var hooks: Hooks? = null
    @Volatile private var transmit = true
    @Volatile private var deafened = false
    @Volatile private var dataChannel = false

    private val speaking = ConcurrentHashMap.newKeySet<String>()
    private val volumes = ConcurrentHashMap<String, Volume>()
    private val receiving = ConcurrentHashMap<String, Boolean>()
    private val present = ConcurrentHashMap.newKeySet<String>()

    @Volatile var joined = false
        private set

    val running: Boolean get() = job?.isActive == true

    val dataReady: Boolean get() = joined && dataChannel && present.any { it != bridge?.localUser?.raw }

    fun start(party: String, onOutcome: (Outcome) -> Unit) {
        if (partyId == party && job?.isActive == true) return
        stop()
        partyId = party
        job = PolyPlusClient.SCOPE.launch {
            var backoff = 1_000L
            while (partyId == party) {
                val outcome = session(party) ?: break
                when (outcome) {
                    is Outcome.Failed -> if (outcome.reason == INVALID_AUTH) {
                        delay(backoff)
                        backoff = min(backoff * 2, MAX_BACKOFF_MS)
                        continue
                    }
                    else -> Unit
                }
                if (partyId == party) onOutcome(outcome)
                break
            }
        }
    }

    private const val INVALID_AUTH = "invalid_auth"

    private suspend fun session(party: String): Outcome? {
        val bridge = P2PSessionManager.activeBridge ?: return Outcome.Failed("EOS isn't running")
        if (!bridge.rtcEnabled) return Outcome.Failed("EOS voice rooms aren't available")
        val local = bridge.localUser ?: return Outcome.Failed("EOS isn't logged in")
        val token = PartyApi.voiceToken(party).getOrElse { error ->
            val code = PartyErrors.code(error)
            return when {
                code == PartyErrors.TRANSPORT_P2P || code == PartyErrors.WRONG_PROVIDER -> Outcome.WrongTransport
                error is PartyApiException && error.status == 429 -> Outcome.Failed(INVALID_AUTH)
                else -> Outcome.Failed(code ?: error.message ?: "token request failed")
            }
        }
        this.bridge = bridge
        val disconnected = CompletableDeferred<EosResult>()
        this.room = token.roomName
        val owned = Hooks()
        hooks = owned
        suspend fun attempt(flags: Int): EosResult = bridge.callOnTick("EOS::RTC::JoinRoom") { platform ->
            if (hooks !== owned) error("party voice stopped before joining")
            val user = ProductUserId.fromString(local.raw)
            install(platform, user, token.roomName, disconnected, owned)
            platform.rtc.joinRoom(user, token.roomName, token.clientBaseUrl, token.participantToken, flags = flags, manualAudioInput = true)
        }.result
        val result = runSuspendCatching {
            var outcome = attempt(DATA_CHANNEL_FLAG)
            dataChannel = outcome == EosResult.Success
            if (outcome != EosResult.Success && outcome != EosResult.InvalidAuth) {
                LOGGER.warn("EOS refused the party voice room with a data channel ({}); trying without one", outcome)
                uninstall(owned)
                outcome = attempt(0)
            }
            outcome
        }.getOrElse { error ->
            LOGGER.warn("Joining the party voice room failed", error)
            queueLeave(bridge, token.roomName)
            if (hooks === owned) this.room = null
            uninstall(owned)
            return Outcome.Failed(error.message ?: "join failed")
        }
        if (result != EosResult.Success) {
            LOGGER.warn("EOS refused the party voice room: {}", result)
            if (hooks === owned) this.room = null
            uninstall(owned)
            return if (result == EosResult.InvalidAuth) Outcome.Failed(INVALID_AUTH) else Outcome.Failed(result.toString())
        }
        room = token.roomName
        joined = true
        LOGGER.info("Joined party voice room {}", token.roomName)
        volumes.clear()
        receiving.clear()
        applySending()
        applyDeafen()
        if (dataChannel) onRoom { platform, user, room -> platform.rtc.data.updateSending(user, room, true) }
        PartyVoice.onRtcJoined()
        val reason = disconnected.await()
        uninstall(owned)
        if (hooks !== owned) return null
        joined = false
        room = null
        speaking.clear()
        present.clear()
        LOGGER.info("Left party voice room ({})", reason)
        return when (reason) {
            EosResult.Success -> if (partyId == null) null else Outcome.Left
            EosResult.InvalidAuth -> Outcome.Failed(INVALID_AUTH)
            else -> Outcome.Failed(reason.toString())
        }
    }

    private fun install(platform: EosPlatform, user: ProductUserId, room: String, disconnected: CompletableDeferred<EosResult>, owned: Hooks) {
        val rtc = platform.rtc
        val handles = owned.removals
        present.clear()
        val onDisconnect = rtc.addNotifyDisconnected(user, room) { info -> disconnected.complete(info.result) }
        if (EchoReference.enabled && !EchoReference.tapFailed) {
            runCatching {
                EosRenderTap.register(platform, user.raw, room) { samples, frames, channels, rate ->
                    EchoReference.eosRendered(samples, frames, channels, rate)
                }
            }.onSuccess { tap ->
                val tapToken = EchoReference.tapInstalled()
                handles += {
                    runCatching { tap.remove() }
                    EchoReference.tapRemoved(tapToken)
                }
            }.onFailure { error ->
                LOGGER.warn("Couldn't listen to EOS voice output for echo cancellation", error)
                EchoReference.failTap(error.message ?: error.javaClass.simpleName)
            }
        }
        handles += { it.rtc.removeNotifyDisconnected(onDisconnect) }
        val onStatus = rtc.addNotifyParticipantStatusChanged(user, room) { info ->
            val id = info.participantId.toStringValue()
            volumes.remove(id)
            receiving.remove(id)
            if (info.status == EosRtcParticipantStatus.Joined) {
                present.add(id)
            } else {
                present.remove(id)
                speaking.remove(id)
            }
        }
        handles += { it.rtc.removeNotifyParticipantStatusChanged(onStatus) }
        val onUpdate = rtc.audio.addNotifyParticipantUpdated(user, room) { info ->
            val id = info.participantId.toStringValue()
            if (info.speaking && info.audioStatus == EosRtcAudioStatus.Enabled) speaking.add(id) else speaking.remove(id)
        }
        handles += { it.rtc.audio.removeNotifyParticipantUpdated(onUpdate) }
        val onData = rtc.data.addNotifyDataReceived(user, room) { info ->
            val sender = info.sender.toStringValue()
            if (sender in present) VoicePackets.route(sender, info.data, VoiceTransport.Rtc)
        }
        handles += { it.rtc.data.removeNotifyDataReceived(onData) }
    }

    private fun uninstall(owned: Hooks?) {
        if (owned == null) return
        val bridge = bridge ?: return
        bridge.onTick { platform ->
            val removals = owned.removals.toList()
            owned.removals.clear()
            removals.forEach { remove -> runCatching { remove(platform) } }
        }
    }

    fun stop() {
        val party = partyId
        partyId = null
        val current = job
        job = null
        val bridge = bridge
        val room = room
        if (bridge != null && room != null) queueLeave(bridge, room)
        current?.cancel()
        joined = false
        uninstall(hooks)
        hooks = null
        this.room = null
        speaking.clear()
        volumes.clear()
        receiving.clear()
        present.clear()
        if (party != null) LOGGER.info("Stopped EOS party voice for party {}", party)
    }

    private fun queueLeave(bridge: EosSdkBridge, room: String) {
        val local = bridge.localUser ?: return
        bridge.onTick { platform -> platform.rtc.leaveRoom(ProductUserId.fromString(local.raw), room) }
    }

    private fun onRoom(block: (EosPlatform, ProductUserId, String) -> CompletableFuture<*>?) {
        val bridge = bridge ?: return
        val room = room ?: return
        val local = bridge.localUser ?: return
        if (!joined) return
        bridge.onTick { platform -> block(platform, ProductUserId.fromString(local.raw), room) }
    }

    fun setTransmit(enabled: Boolean) {
        if (transmit == enabled) return
        transmit = enabled
        applySending()
    }

    private fun applySending() {
        val status = if (transmit) EosRtcAudioStatus.Enabled else EosRtcAudioStatus.Disabled
        onRoom { platform, user, room -> platform.rtc.audio.updateSending(user, room, status) }
    }

    fun send(frame: ShortArray) {
        if (!joined || !transmit) return
        val chunks = (0 until frame.size / CHUNK_SAMPLES).map { index ->
            frame.copyOfRange(index * CHUNK_SAMPLES, (index + 1) * CHUNK_SAMPLES)
        }
        onRoom { platform, user, room ->
            for (chunk in chunks) {
                val result = platform.rtc.audio.sendAudio(user, room, chunk, PartyAudio.SAMPLE_RATE, 1)
                if (result != EosResult.Success) {
                    LOGGER.debug("EOS refused a voice buffer: {}", result)
                    break
                }
            }
            null
        }
    }

    fun sendData(packet: ByteArray) {
        if (!joined || !dataChannel) return
        onRoom { platform, user, room ->
            val result = platform.rtc.data.sendData(user, room, packet)
            if (result != EosResult.Success) LOGGER.debug("EOS refused a voice data packet: {}", result)
            null
        }
    }

    fun participants(): Set<String> = if (joined) present.toSet() else emptySet()

    fun setDeafened(value: Boolean) {
        if (deafened == value) return
        deafened = value
        applyDeafen()
    }

    private fun applyDeafen() {
        val volume = if (deafened) 0f else UNCHANGED
        onRoom { platform, user, room -> platform.rtc.audio.updateReceivingVolume(user, room, volume) }
    }

    fun apply(mix: Map<String, PeerMix>, outputGain: Float) {
        if (!joined) return
        val now = System.currentTimeMillis()
        mix.forEach { (puid, peer) ->
            if (puid !in present) return@forEach
            val receive = !peer.silenced
            if (receiving[puid] != receive) {
                receiving[puid] = receive
                onRoom { platform, user, room ->
                    platform.rtc.audio.updateReceiving(user, room, ProductUserId.fromString(puid), receive).whenComplete { result, _ ->
                        if (result != EosResult.Success) receiving.remove(puid, receive)
                    }
                }
            }
            val target = (UNCHANGED * peer.gain * outputGain).coerceIn(0f, 100f)
            val last = volumes[puid]
            if (last != null) {
                val close = target > 0f && abs(last.value - target) <= VOLUME_STEP
                if (last.value == target || close || now - last.at < VOLUME_INTERVAL_MS) return@forEach
            }
            val sent = Volume(target, now)
            volumes[puid] = sent
            onRoom { platform, user, room ->
                platform.rtc.audio.updateParticipantVolume(user, room, ProductUserId.fromString(puid), target).whenComplete { result, _ ->
                    if (result != EosResult.Success) volumes.remove(puid, sent)
                }
            }
        }
    }

    fun speaking(): Set<String> = speaking.toSet()

    suspend fun deviceCounts(): Pair<Int, Int>? {
        val bridge = P2PSessionManager.activeBridge ?: return null
        if (!bridge.rtcEnabled) return null
        return runSuspendCatching {
            bridge.callOnTick("EOS::RTCAudio::QueryInputDevicesInformation") { it.rtc.audio.queryInputDevicesInformation() }
            bridge.callOnTick("EOS::RTCAudio::QueryOutputDevicesInformation") { it.rtc.audio.queryOutputDevicesInformation() }
            bridge.callOnTick("EOS::RTCAudio::CountDevices") { platform ->
                CompletableFuture.completedFuture(platform.rtc.audio.getInputDevicesCount() to platform.rtc.audio.getOutputDevicesCount())
            }
        }.onFailure { LOGGER.warn("Could not list EOS voice devices", it) }.getOrNull()
    }

    suspend fun applyOutputDevice(output: String) {
        val bridge = bridge ?: P2PSessionManager.activeBridge ?: return
        if (!bridge.rtcEnabled) return
        val local = bridge.localUser ?: return
        runSuspendCatching {
            bridge.callOnTick("EOS::RTCAudio::QueryOutputDevicesInformation") { it.rtc.audio.queryOutputDevicesInformation() }
            bridge.callOnTick("EOS::RTCAudio::SetOutputDevice") { platform ->
                val audio = platform.rtc.audio
                val user = ProductUserId.fromString(local.raw)
                val outputId = (0 until audio.getOutputDevicesCount()).mapNotNull(audio::copyOutputDeviceInformationByIndex)
                    .firstOrNull { PartyAudio.deviceLabel(it.deviceName) == PartyAudio.deviceLabel(output) }?.deviceId
                audio.setOutputDeviceSettings(user, outputId)
            }
        }.onFailure { LOGGER.warn("Could not apply the party voice speaker", it) }
    }
}
