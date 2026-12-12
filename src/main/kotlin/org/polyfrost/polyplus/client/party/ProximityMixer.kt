package org.polyfrost.polyplus.client.party

import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PartyMember
import org.polyfrost.polyplus.client.party.soundboard.SoundboardStream

internal object ProximityMixer {
    fun mix(party: Party, others: List<PartyMember>, session: VoiceSession?, deafened: Boolean, outputGain: Float) {
        val gains = PartyProximity.gains(party, PartyPresence.local.location.key)
        val locallyMixed = session?.provider?.capabilities?.mixesLocally == true
        if (session != null) {
            for (member in others) {
                if (member.eosProductUserId == null) continue
                val player = member.uuid() ?: continue
                val proximity = gains[member.player]
                val gain = (proximity?.gain ?: 1f) * PartyVoiceSettings.volumeOf(member.player)
                val silenced = PartyVoiceSettings.isMuted(member.player) || (locallyMixed && member.voiceHardMuted)
                session.setParticipantGain(player, gain, proximity?.pan, silenced)
            }
        }
        val othersGain = PartyVoiceSettings.soundboardOthers() / 100f
        val soundMix = HashMap<String, PeerMix>()
        for (member in others) {
            val puid = member.eosProductUserId ?: continue
            val proximity = gains[member.player]
            val gain = (proximity?.gain ?: 1f) * PartyVoiceSettings.soundVolumeOf(member.player) * othersGain
            val silenced = member.soundboardMuted || PartyVoiceSettings.isSoundMuted(member.player)
            soundMix[puid] = PeerMix(gain, proximity?.pan ?: 0f, silenced)
        }
        SoundboardStream.mix = soundMix
        SoundboardStream.deafened = deafened
        SoundboardStream.outputGain = outputGain
    }
}
