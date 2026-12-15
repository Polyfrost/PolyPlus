package org.polyfrost.polyplus.client.party

import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.VoiceProviderId
import org.polyfrost.polyplus.client.network.p2p.EosStatus
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager

enum class VoiceProviderChoice(val label: String, val detail: String, val first: VoiceProviderId?) {
    AUTOMATIC("Automatic", "Picks what works for the whole party", null),
    STANDARD("Standard", "Through Epic's servers. Works everywhere.", VoiceProviderId.EosRtc),
    DIRECT("Direct", "Player to player. Lower delay.", VoiceProviderId.EosP2p),
}

internal class VoiceCapabilities(
    val positional: Boolean,
    val stereo: Boolean,
    val mixesLocally: Boolean,
)

internal sealed interface VoiceAvailability {
    object Available : VoiceAvailability

    class Unavailable(val reason: String) : VoiceAvailability
}

internal class VoiceRoom(val partyId: String)

internal interface VoiceSession {
    val provider: VoiceProvider

    val running: Boolean

    val joined: Boolean

    fun participants(): Set<String>

    fun setMuted(muted: Boolean)

    fun setDeafened(deafened: Boolean)

    fun setParticipantGain(participant: String, gain: Float, pan: Float, silenced: Boolean)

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

internal object RtcVoiceProvider : VoiceProvider {
    override val id = VoiceProviderId.EosRtc

    override val capabilities = VoiceCapabilities(positional = true, stereo = false, mixesLocally = false)

    override fun availability(): VoiceAvailability =
        if (PartyVoice.rtcCapable()) VoiceAvailability.Available else VoiceAvailability.Unavailable("EOS voice isn't working on this computer right now")

    override fun join(room: VoiceRoom, onEnded: (RtcVoice.Outcome) -> Unit): VoiceSession {
        RtcVoice.start(room.partyId, onEnded)
        return Session
    }

    override fun shutdown() = RtcVoice.stop()

    private object Session : VoiceSession {
        private var next = HashMap<String, PeerMix>()

        override val provider: VoiceProvider get() = RtcVoiceProvider

        override val running: Boolean get() = RtcVoice.running

        override val joined: Boolean get() = RtcVoice.joined

        override fun participants(): Set<String> = RtcVoice.participants()

        override fun setMuted(muted: Boolean) = Unit

        override fun setDeafened(deafened: Boolean) = RtcVoice.setDeafened(deafened)

        override fun setParticipantGain(participant: String, gain: Float, pan: Float, silenced: Boolean) {
            next[participant] = PeerMix(gain, pan, silenced)
        }

        override fun applyMix(outputGain: Float, talkers: Set<String>) {
            val mix = next
            next = HashMap()
            RtcVoice.apply(mix, outputGain)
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

    override val capabilities = VoiceCapabilities(positional = true, stereo = true, mixesLocally = true)

    override fun availability(): VoiceAvailability =
        if (P2PSessionManager.status.value == EosStatus.Ready) VoiceAvailability.Available else VoiceAvailability.Unavailable("Peer-to-peer voice isn't ready yet")

    override fun join(room: VoiceRoom, onEnded: (RtcVoice.Outcome) -> Unit): VoiceSession {
        P2PSessionManager.setVoiceRelay(PolyPlusConfig.voiceHideIp)
        PartyMesh.start(room.partyId)
        return Session
    }

    override fun shutdown() {
        PartyMesh.stop()
        P2PSessionManager.setVoiceRelay(false)
    }

    private object Session : VoiceSession {
        private var next = HashMap<String, PeerMix>()
        private var muted = false
        private var deafened = false

        override val provider: VoiceProvider get() = MeshVoiceProvider

        override val running: Boolean get() = PartyMesh.running

        override val joined: Boolean get() = PartyMesh.running

        override fun participants(): Set<String> = PartyMesh.connected()

        override fun setMuted(muted: Boolean) {
            this.muted = muted
            PartyMesh.sendState(muted, deafened)
        }

        override fun setDeafened(deafened: Boolean) {
            this.deafened = deafened
            PartyMesh.deafened = deafened
            PartyMesh.sendState(muted, deafened)
        }

        override fun setParticipantGain(participant: String, gain: Float, pan: Float, silenced: Boolean) {
            next[participant] = PeerMix(gain, pan, silenced)
        }

        override fun applyMix(outputGain: Float, talkers: Set<String>) {
            PartyMesh.mix = next
            next = HashMap()
            PartyMesh.outputGain = outputGain
            PartyMesh.sync(talkers.associateWith { true })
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

internal object VoiceProviders {
    val all: List<VoiceProvider> = listOf(RtcVoiceProvider, MeshVoiceProvider)

    fun of(id: VoiceProviderId?): VoiceProvider? = all.firstOrNull { it.id == id }

    fun available(): List<VoiceProviderId> = all.filter { it.available() }.map { it.id }

    fun preference(choice: VoiceProviderChoice = PolyPlusConfig.voiceProvider): List<VoiceProviderId> {
        val first = choice.first ?: return emptyList()
        return listOf(first) + all.map { it.id }.filter { it != first }
    }

    fun partyProvider(party: Party): VoiceProviderId =
        party.voiceProvider?.takeIf { it != VoiceProviderId.Unknown }
            ?: VoiceProviderId.of(party.voice.transport)
            ?: VoiceProviderId.EosP2p

    fun choose(choice: VoiceProviderChoice) {
        if (PolyPlusConfig.voiceProvider == choice) return
        PolyPlusConfig.voiceProvider = choice
        PolyPlusConfig.save()
        PartyPresence.forceSend()
    }
}
