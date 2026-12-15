@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.layout.height
import org.polyfrost.polyplus.client.gui.KitDangerColor
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Text
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.polyplus.client.gui.SocialSuccessColor
import org.polyfrost.polyplus.client.gui.lobbyshell.headShape
import org.polyfrost.polyplus.client.gui.gamesocial.SOUNDBOARD_ICON
import org.polyfrost.polyplus.client.gui.gamesocial.SoundboardSettings
import org.polyfrost.polyplus.client.gui.gamesocial.VoiceOptions
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.SocialNotices
import org.polyfrost.polyplus.client.gui.lobbyshell.popup
import org.polyfrost.polyplus.client.network.http.responses.Friend
import org.polyfrost.polyplus.client.network.http.responses.LocationKind
import org.polyfrost.polyplus.client.network.http.responses.MemberState
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PartyInvite
import org.polyfrost.polyplus.client.network.http.responses.PartyInvitePolicy
import org.polyfrost.polyplus.client.network.http.responses.PartyMember
import org.polyfrost.polyplus.client.network.http.responses.PartyVoiceMode
import org.polyfrost.polyplus.client.party.PartyAudio
import org.polyfrost.polyplus.client.party.PartyJoin
import org.polyfrost.polyplus.client.party.PartyPresence
import org.polyfrost.polyplus.client.party.PlayTogether
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.party.PartyScene
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.party.PartyVoiceSettings
import org.polyfrost.polyplus.client.party.LinkQuality
import org.polyfrost.polyplus.client.party.VoiceLink
import org.polyfrost.polyplus.client.party.VoiceLinks
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import kotlin.math.roundToInt
import org.polyfrost.polyplus.client.party.LeaderFollow
import org.polyfrost.design.ui.components.ChipDefaults
import org.polyfrost.design.ui.components.MenuItem
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons

internal val PartyPopoverWidth = 260.dp
private val MenuWidth = 280.dp
private val PickerWidth = 300.dp
private val PanelMenuWidth = 340.dp
private val PanelMenuHeight = 380.dp

private enum class PartyMenuPage { Main, Microphone, Speaker, Voice, Soundboard }
private val PartyCardWidth = 300.dp
private val PopoverGap = 14.dp
private const val PERCENT = 100f
private const val SLIDER_MAX_PERCENT = 200f
private const val SLIDER_STEP_PERCENT = 5f

internal object PartyIcons {
    const val MIC = SOCIAL_ASSETS + "microphone-01.svg"
    const val MIC_OFF = SOCIAL_ASSETS + "microphone-off-01.svg"
    const val HEADPHONES = SOCIAL_ASSETS + "headphones-02.svg"
    const val HEADPHONES_OFF = SOCIAL_ASSETS + "headphones-off-02.svg"
    const val INVITE = SOCIAL_ASSETS + "user-plus-01.svg"
    const val MORE = SOCIAL_ASSETS + "dots-vertical.svg"
    const val SETTINGS = SOCIAL_ASSETS + "settings-02.svg"
}

internal class PartyCell(
    val id: String,
    val name: String,
    val self: Boolean,
    val leader: Boolean,
    val member: PartyMember?,
    val state: MemberState?,
    val detail: String,
    val speaking: Boolean,
    val muted: Boolean,
    val link: VoiceLink? = null,
    val focusName: String = name,
)

internal fun locationLabel(state: MemberState?, online: Boolean): String {
    if (!online) return "Offline"
    val location = state?.location ?: return "Online"
    return when (location.kind) {
        LocationKind.Menu -> "In menu"
        LocationKind.Singleplayer -> "Singleplayer"
        LocationKind.Server -> location.display?.let { "On $it" } ?: "On a server"
        LocationKind.HostedWorld -> "In a hosted world"
        LocationKind.Unknown -> "Online"
    }
}

private fun voiceLabel(member: PartyMember?, state: MemberState?): String? {
    val voice = state?.voice ?: return null
    if (!voice.inVoice) return null
    return when {
        voice.micBlocked -> "Can't talk (mic blocked)"
        member?.voiceHardMuted == true -> "Muted by leader"
        voice.deafened -> "Deafened"
        voice.muted -> "Muted"
        else -> "In voice"
    }
}

@Composable
internal fun partyCells(party: Party): List<PartyCell> {
    val voice by PartyVoice.ui.collectAsState()
    val names by PlayerNamesRepository.names.collectAsState()
    val links by VoiceLinks.links.collectAsState()
    val self = PartyRepository.self(party)
    val selfState = PartyPresence.local.let {
        it.copy(voice = it.voice.copy(inVoice = voice.inVoice, muted = voice.muted, deafened = voice.deafened, micBlocked = voice.micBlocked))
    }
    val selfId = self?.player ?: PartyRepository.localId()
    val local = PartyCell(
        id = selfId,
        name = ClientPlatform.localPlayerDisplayName(),
        self = true,
        leader = PartyRepository.isSelf(party.leader),
        member = self,
        state = selfState,
        detail = voiceLabel(self, selfState) ?: "You",
        speaking = voice.talking,
        muted = voice.inVoice && (voice.muted || voice.deafened || voice.micBlocked),
        focusName = ClientPlatform.localPlayerName(),
    )
    val others = PartyRepository.others(party).map { member ->
        val state = member.state
        val link = member.eosProductUserId?.let { links[it] }.takeIf { voice.inVoice && state?.voice?.inVoice == true }
        val base = if (!member.online) "Offline" else voiceLabel(member, state) ?: locationLabel(state, true)
        PartyCell(
            id = member.player,
            name = names[member.player] ?: PlayerNamesRepository.nameOr(member.player),
            self = false,
            leader = PartyRepository.samePlayer(member.player, party.leader),
            member = member,
            state = state,
            detail = if (link != null && link.quality != LinkQuality.Good) "$base · ${linkLabel(link)}" else base,
            speaking = member.player in voice.speaking,
            muted = state?.voice?.let { it.inVoice && (it.muted || it.deafened || it.micBlocked) } == true || member.voiceHardMuted,
            link = link,
        )
    }
    return listOf(local) + others
}

@Composable
internal fun rememberAbove(alignEnd: Boolean = false): PopupPositionProvider =
    rememberAnchoredPosition(if (alignEnd) Placement.AboveEnd else Placement.AboveStart, PopoverGap)

private fun joinable(cell: PartyCell): String? {
    if (cell.self) return null
    val location = cell.state?.location ?: return null
    if (location.kind != LocationKind.Server) return null
    val display = location.display ?: return null
    if (location.key != null && location.key == PartyPresence.local.location.key) return null
    return display
}

internal fun memberJoinItem(host: SocialHost, cell: PartyCell, onClose: () -> Unit = {}): MenuAction? {
    LeaderFollow.hostedFor(cell.id)?.let { hosted ->
        return MenuAction(
            hosted.status ?: "Join ${cell.name}'s world",
            {
                onClose()
                LeaderFollow.joinHosted()
            },
            icon = SOCIAL_ASSETS + "log-in-04.svg",
            enabled = !hosted.busy,
        )
    }
    val address = joinable(cell) ?: return null
    return MenuAction(
        "Join ${cell.name}",
        {
            onClose()
            host.joinAddress(address)
        },
        icon = SOCIAL_ASSETS + "log-in-04.svg",
    )
}

internal fun memberMuteItem(cell: PartyCell): MenuAction? {
    if (cell.self) return null
    val mutedForMe = cell.id.lowercase() in PartyVoiceSettings.memberMutes
    return MenuAction(
        if (mutedForMe) "Unmute for me" else "Mute for me",
        { PartyVoiceSettings.toggleMute(cell.id) },
        icon = if (mutedForMe) PartyIcons.MIC else PartyIcons.MIC_OFF,
    )
}

internal fun linkLabel(link: VoiceLink): String = when (link.quality) {
    LinkQuality.Good -> "Good connection"
    LinkQuality.Fair -> "Unstable connection"
    LinkQuality.Poor -> "Bad connection"
}

internal fun memberSoundMuteItem(cell: PartyCell): MenuAction? {
    if (cell.self) return null
    val muted = PartyVoiceSettings.isSoundMuted(cell.id)
    return MenuAction(
        if (muted) "Unmute their sounds" else "Mute their sounds",
        { PartyVoiceSettings.toggleSoundMute(cell.id) },
        icon = if (muted) SOUNDS_ON_ICON else SOUNDS_OFF_ICON,
    )
}

private const val SOUNDS_ON_ICON = SOCIAL_ASSETS + "volume-max.svg"
private const val SOUNDS_OFF_ICON = SOCIAL_ASSETS + "volume-x.svg"

internal fun memberLeaderItems(party: Party, cell: PartyCell, onClose: () -> Unit = {}): List<MenuAction> {
    if (!PartyRepository.isLeader(party) || cell.self) return emptyList()
    val hardMuted = cell.member?.voiceHardMuted == true
    val soundsMuted = cell.member?.soundboardMuted == true
    return listOf(
        MenuAction(
            "Make leader",
            {
                onClose()
                PartyRepository.makeLeader(cell.id)
            },
        ),
        MenuAction(
            if (hardMuted) "Let them talk" else "Mute their voice for everyone",
            { PartyRepository.setHardMuted(cell.id, !hardMuted) },
        ),
        MenuAction(
            if (soundsMuted) "Let them play sounds" else "Mute their sounds for everyone",
            { PartyRepository.setSoundboardMuted(cell.id, !soundsMuted) },
        ),
        MenuAction(
            "Remove from party",
            {
                onClose()
                Confirm.ask("Remove ${cell.name}?", "They will be removed from the party.", "Remove", { PartyRepository.kick(cell.id) }, icon = LobbyIcons.CLOSE)
            },
            danger = true,
            dangerColor = KitDangerColor,
        ),
    )
}

internal fun memberSocialItems(cell: PartyCell): List<MenuAction> {
    if (cell.self) return emptyList()
    if (FriendsRepository.blocked.value.any { PartyRepository.samePlayer(it.player, cell.id) }) return emptyList()
    val friend = FriendsRepository.friends.value.any { PartyRepository.samePlayer(it.player, cell.id) }
    val requested = (FriendsRepository.incomingRequests.value + FriendsRepository.outgoingRequests.value).any { PartyRepository.samePlayer(it.player, cell.id) }
    val add = MenuAction(
        "Add friend",
        { FriendsRepository.sendRequest(cell.id) { SocialNotices.emit("Friend request sent to ${cell.name}") } },
        icon = PartyIcons.INVITE,
    ).takeUnless { friend || requested }
    return listOfNotNull(add, blockMenuItem(cell.name) { FriendsRepository.block(cell.id) })
}

internal fun memberMenuItems(host: SocialHost, party: Party, cell: PartyCell): List<MenuAction> =
    listOfNotNull(memberJoinItem(host, cell), memberMuteItem(cell), memberSoundMuteItem(cell)) + memberLeaderItems(party, cell) + memberSocialItems(cell)

internal fun partyInviteItem(
    friendId: String,
    party: Party? = PartyRepository.party.value,
    outgoing: List<PartyInvite> = PartyRepository.outgoingInvites.value,
): MenuAction? = when {
    party?.members?.any { PartyRepository.samePlayer(it.player, friendId) } == true -> MenuAction("In your party", {}, enabled = false)
    outgoing.any { PartyRepository.samePlayer(it.recipient, friendId) } -> MenuAction("Invited to party", {}, enabled = false)
    PartyRepository.canInvite(party) -> MenuAction("Invite to party", { PartyRepository.invite(friendId) }, icon = PartyIcons.INVITE)
    else -> null
}

@Composable
internal fun MemberPopoverContent(host: SocialHost, party: Party, cell: PartyCell, onClose: () -> Unit) {
    val theme = PolyTheme.current
    val join = memberJoinItem(host, cell, onClose)
    val mute = memberMuteItem(cell)
    val soundMute = memberSoundMuteItem(cell)
    val joinIcon = join?.icon
    val muteIcon = mute?.icon
    val leaderItems = memberLeaderItems(party, cell, onClose)
    Column(Modifier.width(PartyPopoverWidth).popup().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerHead(seedOf(cell.id), 38.dp, Modifier.then(if (cell.speaking) Modifier.border(1.dp, SocialSuccessColor, headShape(38.dp)) else Modifier), shape = headShape(38.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (cell.leader) "${cell.name} · Leader" else cell.name, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                Text(locationLabel(cell.state, cell.self || cell.member?.online == true), color = theme.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                voiceLabel(cell.member, cell.state)?.let { Text(it, color = theme.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) }
                cell.link?.let { link ->
                    val tint = when (link.quality) {
                        LinkQuality.Good -> theme.mutedText
                        LinkQuality.Fair -> theme.warning
                        LinkQuality.Poor -> theme.error
                    }
                    Text("${linkLabel(link)} · ${link.rttMillis} ms · ${link.lossPercent}% lost", color = tint, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }
            }
        }
        join?.let { OptionalIconTextButton(it.label, joinIcon, it.onClick, Modifier.fillMaxWidth(), ControlStyle.Primary, true) }
        mute?.let {
            MemberVolume(cell.id)
            OptionalIconTextButton(it.label, muteIcon, it.onClick, Modifier.fillMaxWidth(), ControlStyle.Secondary, true)
        }
        soundMute?.let {
            MemberSoundVolume(cell.id)
            OptionalIconTextButton(it.label, it.icon, it.onClick, Modifier.fillMaxWidth(), ControlStyle.Secondary, true)
        }
        if (leaderItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                leaderItems.forEach { item ->
                    MenuItem(item.label, item.onClick, size = MenuItemSize.Compact, enabled = item.enabled, danger = item.danger)
                }
            }
        }
    }
}

@Composable
private fun MemberSoundVolume(player: String) {
    val volume = PartyVoiceSettings.soundVolumes[player.lowercase()] ?: 1f
    VolumeRow(volume * PERCENT, label = "Sounds") { percent -> PartyVoiceSettings.setSoundVolume(player, percent / PERCENT) }
}

@Composable
private fun MemberVolume(player: String) {
    val volumes = PartyVoiceSettings.memberVolumes
    val volume = volumes[player.lowercase()] ?: 1f
    VolumeRow(volume * PERCENT) { percent -> PartyVoiceSettings.setVolume(player, percent / PERCENT) }
}

@Composable
private fun VolumeRow(
    percent: Float,
    modifier: Modifier = Modifier,
    label: String? = "Volume",
    onRelease: () -> Unit = {},
    onChange: (Float) -> Unit,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        label?.let { Text(it, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) }
        Slider(
            value = percent,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            range = 0f..SLIDER_MAX_PERCENT,
            step = SLIDER_STEP_PERCENT,
            onValueChangeFinished = onRelease,
        )
        Text("${percent.roundToInt()}%", style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
    }
}

@Composable
internal fun DeviceVolume(input: Boolean, modifier: Modifier = Modifier.padding(horizontal = 10.dp), label: String? = "Volume") {
    var percent by remember(input) { mutableStateOf(if (input) PartyVoiceSettings.inputVolume() else PartyVoiceSettings.outputVolume()) }
    VolumeRow(percent, modifier, label, PartyVoiceSettings::saveVolumes) { value ->
        percent = value
        if (input) PartyVoiceSettings.setInputVolume(value) else PartyVoiceSettings.setOutputVolume(value)
    }
}

@Composable
internal fun InvitePicker(party: Party?) {
    val friends by FriendsRepository.friends.collectAsState()
    val more by FriendsRepository.friendsPaging.hasMore.collectAsState()
    val loading by FriendsRepository.friendsPaging.loading.collectAsState()
    val outgoing by PartyRepository.outgoingInvites.collectAsState()
    val names by PlayerNamesRepository.names.collectAsState()
    val members = party?.members.orEmpty()
    val candidates = friends
        .filter { friend -> members.none { PartyRepository.samePlayer(it.player, friend.player) } }
        .sortedWith(compareByDescending<Friend> { it.online }.thenBy { (names[it.player] ?: it.player).lowercase() })
    Column(Modifier.width(PickerWidth).popup().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Invite to party", modifier = Modifier.weight(1f), style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            Text("${members.size.coerceAtLeast(1)} of ${PartyRepository.MAX_MEMBERS}", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
        if (candidates.isEmpty()) {
            Text("No friends to invite yet", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
        val paging = ListPaging(more, loading, friends.size, true, FriendsRepository.friendsPaging::loadMore)
        ScrollFade(Modifier, 6.dp, maxHeight = 280.dp, ink = PolyTheme.current.pageBackground, paging = paging) {
            candidates.forEach { friend ->
                val invite = outgoing.firstOrNull { PartyRepository.samePlayer(it.recipient, friend.player) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerHead(seedOf(friend.player), 28.dp, Modifier, shape = headShape(28.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(names[friend.player] ?: PlayerNamesRepository.nameOr(friend.player), style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        Text(if (friend.online) "Online" else "Offline", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                    if (invite != null) {
                        TextButton(text = "Cancel invite", onClick = { PartyRepository.cancel(invite) }, modifier = Modifier, size = ControlSize.Large)
                    } else {
                        TextButton(text = "Invite", onClick = { PartyRepository.invite(friend.player) }, modifier = Modifier, style = ControlStyle.Primary, size = ControlSize.Large)
                    }
                }
            }
        }
    }
}

@Composable
internal fun VoiceModeChips(party: Party) {
    val leader = PartyRepository.isLeader(party)
    val tabs = listOf(TabItem(PartyVoiceMode.Party, "Everyone"), TabItem(PartyVoiceMode.Proximity, "Proximity"))
    val selected = if (party.settings.voiceMode == PartyVoiceMode.Proximity) PartyVoiceMode.Proximity else PartyVoiceMode.Party
    TabRow(tabs, selected, { if (leader) PartyRepository.setVoiceMode(it) }, style = TabStyle.Chips, size = ChipDefaults.size, fill = false)
}

@Composable
private fun PartyMenuHeading(text: String) {
    Text(text, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
}

@Composable
internal fun PartyMenu(party: Party, onVoice: (() -> Unit)? = null, onClose: () -> Unit, bringHere: Boolean = false) {
    var page by remember { mutableStateOf(PartyMenuPage.Main) }
    val leader = PartyRepository.isLeader(party)
    val wide = page == PartyMenuPage.Voice || page == PartyMenuPage.Soundboard
    Column(Modifier.width(if (wide) PanelMenuWidth else MenuWidth).popup().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (page) {
            PartyMenuPage.Main -> Unit
            PartyMenuPage.Microphone, PartyMenuPage.Speaker -> {
                DevicePicker(input = page == PartyMenuPage.Microphone) { page = PartyMenuPage.Main }
                return@Column
            }
            PartyMenuPage.Voice -> {
                VoiceMenuPage { page = PartyMenuPage.Main }
                return@Column
            }
            PartyMenuPage.Soundboard -> {
                PartyMenuPanel("Soundboard", { page = PartyMenuPage.Main }) { SoundboardSettings(null) }
                return@Column
            }
        }
        PartyMenuHeading("Voice")
        VoiceModeChips(party)
        if (leader) {
            PartyMenuHeading("Who can invite")
            val tabs = listOf(TabItem(PartyInvitePolicy.Leader, "Only me"), TabItem(PartyInvitePolicy.Members, "Everyone"))
            val policy = if (party.settings.invitePolicy == PartyInvitePolicy.Members) PartyInvitePolicy.Members else PartyInvitePolicy.Leader
            TabRow(tabs, policy, { PartyRepository.setInvitePolicy(it) }, style = TabStyle.Chips, size = ChipDefaults.size, fill = false)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (bringHere && canBringPartyHere(party)) {
                MenuItem(
                    "Bring party here",
                    {
                        onClose()
                        PlayTogether.bringHere()
                    },
                    icon = SOCIAL_ASSETS + "users-01.svg",
                    size = MenuItemSize.Regular,
                )
            }
            if (onVoice != null) {
                MenuItem(
                    "Voice and devices",
                    {
                        onClose()
                        onVoice()
                    },
                    icon = PartyIcons.SETTINGS,
                    size = MenuItemSize.Regular,
                )
            } else {
                MenuItem("Microphone: ${PartyAudio.deviceLabel(PartyVoiceSettings.inputDevice()).ifBlank { "Default" }}", { page = PartyMenuPage.Microphone }, icon = PartyIcons.MIC, size = MenuItemSize.Regular)
                DeviceVolume(input = true)
                MenuItem("Speaker: ${PartyAudio.deviceLabel(PartyVoiceSettings.outputDevice()).ifBlank { "Default" }}", { page = PartyMenuPage.Speaker }, icon = PartyIcons.HEADPHONES, size = MenuItemSize.Regular)
                DeviceVolume(input = false)
                MenuItem("Voice settings", { page = PartyMenuPage.Voice }, icon = PartyIcons.SETTINGS, size = MenuItemSize.Regular)
                MenuItem("Soundboard", { page = PartyMenuPage.Soundboard }, icon = SOUNDBOARD_ICON, size = MenuItemSize.Regular)
            }
            MenuItem(
                "Leave party",
                {
                    onClose()
                    PartyRepository.leave()
                },
                icon = SOCIAL_ASSETS + "x-close.svg",
                size = MenuItemSize.Regular,
            )
            if (leader) {
                MenuItem(
                    "Disband party",
                    {
                        onClose()
                        Confirm.ask("Disband party?", "Everyone will be removed from the party.", "Disband", { PartyRepository.disband() }, icon = LobbyIcons.TRASH)
                    },
                    icon = SOCIAL_ASSETS + "trash-01.svg",
                    size = MenuItemSize.Regular,
                    danger = true,
                    dangerColor = KitDangerColor,
                )
            }
        }
    }
}

private fun canBringPartyHere(party: Party): Boolean {
    val here = PartyPresence.local.location
    if (!PartyRepository.isLeader(party) || here.kind != LocationKind.Server) return false
    if (PlayTogether.active?.let { it.stage != PlayTogether.Stage.DONE } == true) return false
    return PartyRepository.others(party).any { it.online && it.state?.location?.key != here.key }
}

@Composable
private fun VoiceMenuPage(onBack: () -> Unit) {
    val voice by PartyVoice.ui.collectAsState()
    DisposableEffect(Unit) { onDispose { PartyVoice.setMicTest(false) } }
    PartyMenuPanel("Voice settings", onBack) { VoiceOptions(voice, null) }
}

@Composable
private fun PartyMenuPanel(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    PartyMenuHeading(title)
    ScrollFade(Modifier, 12.dp, maxHeight = PanelMenuHeight, ink = PolyTheme.current.pageBackground, content = content)
    TextButton(text = "Back", onClick = onBack, modifier = Modifier.fillMaxWidth(), size = ControlSize.Large)
}

@Composable
private fun DevicePicker(input: Boolean, onBack: () -> Unit) {
    PartyMenuHeading(if (input) "Microphone" else "Speaker")
    DeviceOptions(input, onBack)
    TextButton(text = "Back", onClick = onBack, modifier = Modifier.fillMaxWidth(), size = ControlSize.Large)
}

@Composable
internal fun DeviceOptions(input: Boolean, onPicked: () -> Unit) {
    val options = remember(input) { if (input) PartyAudio.inputDevices() else PartyAudio.outputDevices() }
    val current = if (input) PartyVoiceSettings.inputDevice() else PartyVoiceSettings.outputDevice()
    ScrollFade(Modifier, 2.dp, maxHeight = 260.dp, ink = PolyTheme.current.pageBackground) {
        (listOf("") + options).forEach { option ->
            MenuItem(
                option.ifBlank { "Default" }.let(PartyAudio::deviceLabel),
                {
                    if (input) PartyVoiceSettings.setInputDevice(option) else PartyVoiceSettings.setOutputDevice(option)
                    onPicked()
                },
                size = MenuItemSize.Compact,
                selected = option == current,
            )
        }
    }
}

@Composable
internal fun PartyDialogs() {
    val voice by PartyVoice.ui.collectAsState()
    if (voice.noticeOpen) VoiceNoticeDialog()
    ConfirmLeaveDialog()
    LeaveWorldDialog()
    PartySceneConsent()
}

internal object PartyCardText {
    const val DISMISS = "Dismiss"
    const val JOIN = "Join"
    const val JOIN_PARTY = "Join party"
    const val DECLINE = "Decline"
    const val CHECKING = "Checking..."
    const val ALLOW = "Allow"
    const val DENY = "Deny"
    const val WANTS_TO_JOIN = "Wants to join your world"
    const val RESPOND = "Respond"

    fun needs(version: String?): String = version?.let { "Needs Minecraft $it" } ?: "Needs another Minecraft version"

    fun world(name: String): String = "$name's world"

    fun partySize(size: Int): String = "$size of ${PartyRepository.MAX_MEMBERS}"
}

@Composable
internal fun PartyCard(
    player: String,
    heading: String,
    caption: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    acceptLabel: String,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
    captionFirst: Boolean = false,
    acceptEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    warning: String? = null,
) {
    val frame = modifier
        .width(PartyCardWidth)
        .popup()
        .padding(12.dp)
    Column(frame, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerHead(seedOf(player), 34.dp, Modifier, shape = headShape(34.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (captionFirst) Text(caption, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                Text(heading, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                if (!captionFirst) Text(caption, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        }
        warning?.let { Text(it, color = SocialDangerText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(text = dismissLabel, onClick = onDismiss, modifier = Modifier.weight(1f), style = ControlStyle.Secondary, enabled = dismissEnabled, size = ControlSize.Large)
            TextButton(
                text = acceptLabel,
                icon = SOCIAL_ASSETS + "log-in-04.svg",
                onClick = onAccept,
                modifier = Modifier.weight(1f),
                style = ControlStyle.Primary,
                enabled = acceptEnabled,
                size = ControlSize.Large,
            )
        }
    }
}

@Composable
internal fun PartyInviteCard(invite: PartyInvite, modifier: Modifier = Modifier) {
    val names by PlayerNamesRepository.names.collectAsState()
    PartyCard(
        invite.sender,
        names[invite.sender] ?: PlayerNamesRepository.nameOr(invite.sender),
        "Party invite · ${PartyCardText.partySize(invite.partySize)}",
        PartyCardText.DECLINE,
        { PartyRepository.decline(invite) },
        PartyCardText.JOIN_PARTY,
        { PartyRepository.accept(invite) },
        modifier,
    )
}

@Composable
private fun ConfirmLeaveDialog() {
    val pending by PartyRepository.confirmLeave.collectAsState()
    val invite = pending ?: return
    val names by PlayerNamesRepository.names.collectAsState()
    val name = names[invite.sender] ?: PlayerNamesRepository.nameOr(invite.sender)
    ConfirmDialog(
        title = "You're already in a party",
        text = "Leave it and join $name's party?",
        confirmLabel = "Leave and join",
        onConfirm = { PartyRepository.confirmAccept(true) },
        onDismiss = { PartyRepository.confirmAccept(false) },
    )
}

private fun leaveWorldText(pending: PartyJoin.Pending): String = when (pending.here) {
    PartyJoin.Here.SINGLEPLAYER -> "Your world saves first, then you join ${pending.target}."
    PartyJoin.Here.HOSTING -> "Your world saves and closes for everyone in it, then you join ${pending.target}."
    PartyJoin.Here.SERVER -> pending.address?.let { "You leave $it and join ${pending.target}." } ?: "You leave this world and join ${pending.target}."
}

@Composable
private fun LeaveWorldDialog() {
    val pending = PartyJoin.pending ?: return
    val problem = pending.problem
    ModalDialog(
        PartyJoin::cancel,
        title = { DialogTitle(if (problem != null) "Can't join" else "Leave this world?") },
        buttons = {
            TextButton(text = if (problem != null) "Close" else "Cancel", onClick = PartyJoin::cancel)
            if (problem == null) {
                TextButton(
                    text = if (pending.ready) "Leave and join" else "Checking...",
                    onClick = PartyJoin::confirm,
                    style = ControlStyle.Primary,
                    enabled = pending.ready,
                )
            }
        },
    ) {
        Text(problem ?: leaveWorldText(pending), color = if (problem != null) SocialDangerText else PolyTheme.current.mutedText, style = PolyTheme.current.typography.body)
    }
}

@Composable
private fun VoiceNoticeDialog() {
    ConfirmDialog(
        title = "Party voice",
        text = "Voice goes through Epic Online Services. On Linux, and when that isn't available, it goes peer-to-peer through Epic relays. " +
            "Your microphone only turns on when you join voice.",
        confirmLabel = "Join voice",
        onConfirm = PartyVoice::acceptNotice,
        onDismiss = PartyVoice::dismissNotice,
        icon = PartyIcons.MIC,
    )
}

@Composable
internal fun PartyInvitePrompt(friendId: String, modifier: Modifier = Modifier, filled: Boolean = false) {
    val party by PartyRepository.party.collectAsState()
    val outgoing by PartyRepository.outgoingInvites.collectAsState()
    val item = partyInviteItem(friendId, party, outgoing)
    if (item == null) {
        Spacer(Modifier)
        return
    }
    OptionalIconTextButton(
        item.label,
        item.icon.takeUnless { filled },
        item.onClick,
        modifier,
        if (filled && item.enabled) ControlStyle.Primary else ControlStyle.Secondary,
        item.enabled,
    )
}

@Composable
private fun PartySceneConsent() {
    val entry = PartyScene.consentPrompt ?: return
    ConfirmDialog(
        title = "Share this scene?",
        text = "Show your party this spot from ${entry.label}? They'll see the blocks around it.",
        confirmLabel = "Share",
        onConfirm = { PartyScene.answerConsent(true) },
        onDismiss = { PartyScene.answerConsent(false) },
        dismissLabel = "Use a built-in scene",
    )
}

@Composable
private fun OptionalIconTextButton(text: String, icon: String?, onClick: () -> Unit, modifier: Modifier, style: ControlStyle, enabled: Boolean) {
    if (icon != null) {
        TextButton(text = text, icon = icon, onClick = onClick, modifier = modifier, style = style, enabled = enabled, size = ControlSize.Large)
    } else {
        TextButton(text = text, onClick = onClick, modifier = modifier, style = style, enabled = enabled, size = ControlSize.Large)
    }
}
