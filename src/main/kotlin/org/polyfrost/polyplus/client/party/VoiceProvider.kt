package org.polyfrost.polyplus.client.party

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.eos.EosNativeSupport
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PartyMember
import org.polyfrost.polyplus.client.network.http.responses.VoiceProviderId
import org.polyfrost.polyplus.client.network.p2p.EosStatus
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import java.util.UUID

enum class VoiceProviderChoice(val first: VoiceProviderId?) {
    AUTOMATIC(null),
    STANDARD(VoiceProviderId.EosRtc),
    DIRECT(VoiceProviderId.EosP2p),
}

enum class VoiceProviderMode(val label: String, val detail: String) {
    AUTOMATIC("Automatic", "Picks what works for the whole party"),
    MY_ORDER("My order", "Ranks the providers you have"),
}

internal class VoiceCapabilities(
    val positional: Boolean,
    val maxParticipants: Int,
    val platforms: Set<String>,
    val needsAccountLink: Boolean,
    val e2ee: Boolean,
    val mixesLocally: Boolean,
)

internal sealed interface VoiceAvailability {
    object Available : VoiceAvailability

    class Unavailable(val reason: String) : VoiceAvailability
}

internal data class VoiceParticipant(val player: UUID?, val productUserId: String)

internal class VoiceRoom(val partyId: String) {
    private var roster: List<PartyMember>? = null
    private var byPlayer: Map<UUID, String> = emptyMap()
    private var byProductUser: Map<String, UUID> = emptyMap()

    fun productUserOf(player: UUID): String? {
        refresh()
        return byPlayer[player]
    }

    fun playerOf(productUser: String): UUID? {
        refresh()
        return byProductUser[productUser]
    }

    private fun refresh() {
        val members = PartyRepository.party.value?.takeIf { it.id == partyId }?.members
        if (members === roster) return
        roster = members
        val players = HashMap<UUID, String>()
        members?.forEach { member ->
            val puid = member.eosProductUserId ?: return@forEach
            val player = member.uuid() ?: return@forEach
            players[player] = puid
        }
        byPlayer = players
        byProductUser = players.entries.associate { (player, puid) -> puid to player }
    }
}

internal fun PartyMember.uuid(): UUID? = runCatching { UUID.fromString(player) }.getOrNull()

internal interface VoiceSession {
    val provider: VoiceProvider

    val running: Boolean

    val joined: Boolean

    val participants: StateFlow<List<VoiceParticipant>>

    fun setMuted(muted: Boolean)

    fun setDeafened(deafened: Boolean)

    fun setParticipantGain(player: UUID, gain: Float, pan: Float?, silenced: Boolean = false)

    fun applyMix(outputGain: Float, talkers: Set<String>)

    fun capture(frame: ShortArray, silence: ShortArray, talk: Boolean)

    fun stopTransmit()

    fun speaking(): Set<String>

    fun soundReady(): Boolean

    fun restartAudio(room: VoiceRoom)

    fun leave()
}

internal interface VoiceProvider {
    val id: VoiceProviderId

    val capabilities: VoiceCapabilities

    fun availability(): VoiceAvailability

    fun join(room: VoiceRoom, onEnded: (RtcVoice.Outcome) -> Unit): VoiceSession

    fun shutdown()
}

internal fun VoiceProvider.available(): Boolean = availability() == VoiceAvailability.Available

private val DESKTOP = setOf("windows", "macos", "linux")

private class ParticipantTracker {
    private val _participants = MutableStateFlow<List<VoiceParticipant>>(emptyList())
    val participants = _participants.asStateFlow()

    var room: VoiceRoom? = null
    private var last: Set<String> = emptySet()

    fun update(present: Set<String>) {
        if (present == last && _participants.value.none { it.player == null }) return
        last = present
        val current = room
        val next = present.map { VoiceParticipant(current?.playerOf(it), it) }
        if (next != _participants.value) _participants.value = next
    }

    fun clear() {
        last = emptySet()
        room = null
        _participants.value = emptyList()
    }
}

private class GainTargets {
    private var next = HashMap<String, PeerMix>()

    fun set(room: VoiceRoom?, player: UUID, gain: Float, pan: Float?, silenced: Boolean) {
        val puid = room?.productUserOf(player) ?: return
        next[puid] = PeerMix(gain, pan ?: 0f, silenced)
    }

    fun take(): HashMap<String, PeerMix> {
        val mix = next
        next = HashMap()
        return mix
    }
}

internal object RtcVoiceProvider : VoiceProvider {
    override val id = VoiceProviderId.EosRtc

    override val capabilities = VoiceCapabilities(
        positional = true,
        maxParticipants = PartyRepository.MAX_MEMBERS,
        platforms = DESKTOP,
        needsAccountLink = false,
        e2ee = false,
        mixesLocally = false,
    )

    override fun availability(): VoiceAvailability = PartyVoice.rtcAvailability()

    override fun join(room: VoiceRoom, onEnded: (RtcVoice.Outcome) -> Unit): VoiceSession {
        Session.tracker.room = room
        RtcVoice.start(room.partyId, onEnded)
        return Session
    }

    override fun shutdown() {
        RtcVoice.stop()
        Session.tracker.clear()
    }

    private object Session : VoiceSession {
        val tracker = ParticipantTracker()
        private val gains = GainTargets()

        override val provider: VoiceProvider get() = RtcVoiceProvider

        override val running: Boolean get() = RtcVoice.running

        override val joined: Boolean get() = RtcVoice.joined

        override val participants: StateFlow<List<VoiceParticipant>> get() = tracker.participants

        override fun setMuted(muted: Boolean) = Unit

        override fun setDeafened(deafened: Boolean) = RtcVoice.setDeafened(deafened)

        override fun setParticipantGain(player: UUID, gain: Float, pan: Float?, silenced: Boolean) {
            gains.set(tracker.room, player, gain, pan, silenced)
        }

        override fun applyMix(outputGain: Float, talkers: Set<String>) {
            RtcVoice.apply(gains.take(), outputGain)
            tracker.update(RtcVoice.participants())
        }

        override fun capture(frame: ShortArray, silence: ShortArray, talk: Boolean) {
            RtcVoice.setTransmit(talk)
            if (talk) RtcVoice.send(frame)
        }

        override fun stopTransmit() = RtcVoice.setTransmit(false)

        override fun speaking(): Set<String> = RtcVoice.speaking()

        override fun soundReady(): Boolean = RtcVoice.dataReady

        override fun restartAudio(room: VoiceRoom) {
            PolyPlusClient.SCOPE.launch { RtcVoice.applyOutputDevice(PartyVoiceSettings.outputDevice()) }
        }

        override fun leave() = shutdown()
    }
}

internal object MeshVoiceProvider : VoiceProvider {
    override val id = VoiceProviderId.EosP2p

    override val capabilities = VoiceCapabilities(
        positional = true,
        maxParticipants = PartyRepository.MAX_MEMBERS,
        platforms = DESKTOP,
        needsAccountLink = false,
        e2ee = false,
        mixesLocally = true,
    )

    override fun availability(): VoiceAvailability = eosAvailability()

    fun eosAvailability(): VoiceAvailability = when (P2PSessionManager.status.value) {
        EosStatus.Ready -> VoiceAvailability.Available
        EosStatus.Connecting -> VoiceAvailability.Unavailable("Still starting up")
        is EosStatus.Failed -> VoiceAvailability.Unavailable(
            if (EosNativeSupport.unsupportedReason != null) "Your processor isn't supported" else "Not available right now",
        )
    }

    override fun join(room: VoiceRoom, onEnded: (RtcVoice.Outcome) -> Unit): VoiceSession {
        Session.tracker.room = room
        P2PSessionManager.setVoiceRelay(PolyPlusConfig.voiceHideIp)
        PartyMesh.start(room.partyId)
        return Session
    }

    override fun shutdown() {
        PartyMesh.stop()
        P2PSessionManager.setVoiceRelay(false)
        Session.tracker.clear()
    }

    private object Session : VoiceSession {
        val tracker = ParticipantTracker()
        private val gains = GainTargets()
        private var muted = false
        private var deafened = false

        override val provider: VoiceProvider get() = MeshVoiceProvider

        override val running: Boolean get() = PartyMesh.running

        override val joined: Boolean get() = PartyMesh.running

        override val participants: StateFlow<List<VoiceParticipant>> get() = tracker.participants

        override fun setMuted(muted: Boolean) {
            this.muted = muted
            PartyMesh.sendState(muted, deafened)
        }

        override fun setDeafened(deafened: Boolean) {
            this.deafened = deafened
            PartyMesh.deafened = deafened
            PartyMesh.sendState(muted, deafened)
        }

        override fun setParticipantGain(player: UUID, gain: Float, pan: Float?, silenced: Boolean) {
            gains.set(tracker.room, player, gain, pan, silenced)
        }

        override fun applyMix(outputGain: Float, talkers: Set<String>) {
            PartyMesh.mix = gains.take()
            PartyMesh.outputGain = outputGain
            PartyMesh.sync(talkers.associateWith { true })
            tracker.update(PartyMesh.connected())
        }

        override fun capture(frame: ShortArray, silence: ShortArray, talk: Boolean) {
            PartyMesh.onCapture(if (talk) frame else silence, talk)
        }

        override fun stopTransmit() = Unit

        override fun speaking(): Set<String> = PartyMesh.speaking()

        override fun soundReady(): Boolean = PartyMesh.hasListeners()

        override fun restartAudio(room: VoiceRoom) {
            PartyMesh.stop()
            PartyMesh.start(room.partyId)
        }

        override fun leave() = shutdown()
    }
}

internal class VoiceProviderOption(
    val id: VoiceProviderId,
    val label: String,
    val detail: String,
    val availability: VoiceAvailability,
) {
    val available: Boolean get() = availability == VoiceAvailability.Available
}

internal object VoiceProviders {
    private const val NOT_YET = "Not available yet"

    val all: List<VoiceProvider> = listOf(RtcVoiceProvider, MeshVoiceProvider)

    private var orderSource: String? = null
    private var orderCache: List<VoiceProviderId> = emptyList()

    fun of(id: VoiceProviderId?): VoiceProvider? = all.firstOrNull { it.id == id }

    fun available(): List<VoiceProviderId> = all.filter { it.available() }.map { it.id }

    fun label(id: VoiceProviderId?): String = when (id) {
        VoiceProviderId.EosRtc -> "Standard"
        VoiceProviderId.EosP2p -> "Direct"
        VoiceProviderId.Discord -> "Discord"
        else -> "Voice"
    }

    private fun detail(id: VoiceProviderId): String = when (id) {
        VoiceProviderId.EosRtc -> "Through Epic's servers. Works everywhere."
        VoiceProviderId.EosP2p -> "Player to player. Lower delay."
        else -> ""
    }

    fun option(id: VoiceProviderId): VoiceProviderOption {
        val provider = of(id)
        val availability = provider?.availability() ?: VoiceAvailability.Unavailable(NOT_YET)
        val detail = (availability as? VoiceAvailability.Unavailable)?.reason ?: detail(id)
        return VoiceProviderOption(id, label(id), detail, availability)
    }

    fun options(): List<VoiceProviderOption> = (order() + VoiceProviderId.Discord).map(::option)

    fun mode(): VoiceProviderMode {
        migrateLegacy()
        return PolyPlusConfig.voiceProviderMode
    }

    fun order(): List<VoiceProviderId> {
        migrateLegacy()
        val source = PolyPlusConfig.voiceProviderOrder
        if (source == orderSource) return orderCache
        val known = all.map { it.id }
        val stored = source.split(',').mapNotNull { name -> known.firstOrNull { it.serializedName == name.trim() } }.distinct()
        val order = stored + known.filter { it !in stored }
        orderSource = source
        orderCache = order
        return order
    }

    fun preference(): List<VoiceProviderId> {
        if (mode() == VoiceProviderMode.AUTOMATIC) return emptyList()
        return order().filter { of(it)?.available() == true }
    }

    fun setMode(mode: VoiceProviderMode) {
        if (mode() == mode) return
        PolyPlusConfig.voiceProviderMode = mode
        PolyPlusConfig.save()
        PartyPresence.forceSend()
    }

    fun setOrder(order: List<VoiceProviderId>) {
        val known = all.map { it.id }
        val next = order.filter { it in known }.distinct().let { it + known.filter { id -> id !in it } }
        if (next == order()) return
        PolyPlusConfig.voiceProviderOrder = next.joinToString(",") { it.serializedName }
        PolyPlusConfig.save()
        PartyPresence.forceSend()
    }

    fun partyProvider(party: Party): VoiceProviderId =
        party.voiceProvider?.takeIf { it != VoiceProviderId.Unknown }
            ?: VoiceProviderId.of(party.voice.transport)
            ?: VoiceProviderId.EosP2p

    private fun migrateLegacy() {
        val first = PolyPlusConfig.voiceProvider.first ?: return
        PolyPlusConfig.voiceProviderMode = VoiceProviderMode.MY_ORDER
        PolyPlusConfig.voiceProviderOrder = (listOf(first) + all.map { it.id }.filter { it != first }).joinToString(",") { it.serializedName }
        PolyPlusConfig.voiceProvider = VoiceProviderChoice.AUTOMATIC
        PolyPlusConfig.save()
    }
}
