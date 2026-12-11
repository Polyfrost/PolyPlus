@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.gamesocial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.USE_VOICE_HERE
import org.polyfrost.polyplus.client.gui.lobbysocial.NoteBanner
import org.polyfrost.polyplus.client.gui.lobbysocial.NoteTone
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyIcons
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellBusy
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButtonKind
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellLine
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.network.http.responses.MemberVoice
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.VoiceProviderId
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.party.VoiceProviders
import org.polyfrost.polyplus.client.social.PlayerNamesRepository

private enum class VoiceState { Failed, Elsewhere, CantJoin, Different }

@Composable
internal fun VoiceStates(party: Party, modifier: Modifier = Modifier) {
    val voice by PartyVoice.ui.collectAsState()
    val names by PlayerNamesRepository.names.collectAsState()
    val different = if (voice.inVoice && !voice.connectFailed) differentProviderNote(party, names) else null
    val state = when {
        voice.inVoice && voice.connectFailed -> VoiceState.Failed
        !voice.inVoice && voice.elsewhere -> VoiceState.Elsewhere
        !voice.inVoice && voice.cantJoin -> VoiceState.CantJoin
        different != null -> VoiceState.Different
        else -> return
    }
    val palette = shellPalette()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (state) {
            VoiceState.Failed -> {
                val provider = VoiceProviders.label(VoiceProviderId.of(voice.transport) ?: VoiceProviders.partyProvider(party))
                VoiceStatusLine(ShellBusy, "Couldn't connect to voice", "$provider · ${waitingText(voice.waiting)}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShellButton("Try again", PartyVoice::retryConnect, kind = ShellButtonKind.Primary, icon = "refresh-cw-01")
                    ShellButton("Leave voice", PartyVoice::leave)
                }
                VoiceNote("Party chat keeps working while voice is down.")
            }
            VoiceState.Elsewhere -> {
                VoiceStatusLine(palette.sub, "Voice is active in another client", "Your other game joined voice last")
                ShellButton(USE_VOICE_HERE, PartyVoice::join)
            }
            VoiceState.CantJoin -> NoteBanner(PartyIcons.MIC_OFF, "Your game can't use the voice your party is on. Party chat still works.", NoteTone.Danger)
            VoiceState.Different -> VoiceNote(different.orEmpty())
        }
    }
}

@Composable
private fun VoiceStatusLine(color: Color, title: String, detail: String) {
    val palette = shellPalette()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(8.dp).clip(PolyTheme.current.circleShape).background(color))
        Column {
            ShellLine(title, 14.sp, color = color, weight = FontWeight.SemiBold, line = 19.sp)
            ShellLine(detail, 12.sp, color = palette.sub, line = 16.sp)
        }
    }
}

@Composable
private fun VoiceNote(text: String) {
    val palette = shellPalette()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellIcon("info", palette.sub, 14.dp, Modifier.padding(top = 1.dp))
        ShellLine(text, 12.sp, color = palette.sub, line = 17.sp, maxLines = 4)
    }
}

private fun waitingText(count: Int): String = if (count == 1) "1 person waiting" else "$count people waiting"

private fun supported(voice: MemberVoice?): List<VoiceProviderId> {
    if (voice == null) return emptyList()
    if (voice.providers.isNotEmpty()) return voice.providers
    return voice.capabilities.mapNotNull { VoiceProviderId.of(it) }.ifEmpty { listOf(VoiceProviderId.EosP2p) }
}

private fun differentProviderNote(party: Party, names: Map<String, String>): String? {
    val selfLeads = PartyRepository.isLeader(party)
    val ranked = if (selfLeads) VoiceProviders.preference() else party.member(party.leader)?.state?.voice?.preference.orEmpty()
    val first = ranked.firstOrNull() ?: return null
    val current = VoiceProviders.partyProvider(party)
    if (first == current) return null
    fun name(player: String) = names[player] ?: PlayerNamesRepository.nameOr(player)
    val selfBlocked = first !in VoiceProviders.available()
    val others = PartyRepository.others(party)
        .filter { member -> member.online && member.state?.voice?.inVoice == true && first !in supported(member.state?.voice) }
        .map { it.player }
    val ranker = if (selfLeads) "You" else name(party.leader)
    val who = when {
        selfBlocked && others.isEmpty() -> "your game can't use it"
        !selfBlocked && others.size == 1 -> "${name(others[0])}'s game can't use it"
        else -> "not everyone in voice can use it"
    }
    return "$ranker ranked ${VoiceProviders.label(first)} first, but $who. Your party is on ${VoiceProviders.label(current)} so everyone in voice can talk."
}
