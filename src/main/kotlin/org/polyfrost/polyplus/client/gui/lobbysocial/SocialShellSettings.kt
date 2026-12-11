@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.network.http.ProfileApi
import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.responses.FriendRequestsFrom
import org.polyfrost.polyplus.client.network.http.responses.GroupAddsFrom
import org.polyfrost.polyplus.client.network.http.responses.ProfileSettings
import org.polyfrost.polyplus.client.network.http.responses.ProfileVisibility
import org.polyfrost.polyplus.client.network.http.responses.Pronoun
import org.polyfrost.polyplus.client.network.http.socialFailure
import org.polyfrost.polyplus.client.party.VoiceProviderMode
import org.polyfrost.polyplus.client.party.VoiceProviders
import org.polyfrost.polyplus.client.social.DiscordLink
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.OwnProfileSettings
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.SocialSettingsRepository

private val PronounWidth = 150.dp
private val SelectMenuWidth = 200.dp
private val VisibilityMenuWidth = 300.dp
private val RequestsMenuWidth = 280.dp

private fun requestsFromDetail(from: FriendRequestsFrom): String = when (from) {
    FriendRequestsFrom.Everyone -> "Anyone with PolyPlus"
    FriendRequestsFrom.FriendsOfFriends -> "People who share a friend with you"
    FriendRequestsFrom.Nobody -> "You can still send requests"
}

private fun groupAddsDetail(from: GroupAddsFrom): String = when (from) {
    GroupAddsFrom.Friends -> "People on your friends list"
    GroupAddsFrom.FriendsOfFriends -> "Friends, and people who share a friend with you"
    GroupAddsFrom.Nobody -> "You can still make your own groups"
}

@Composable
internal fun PageScroll(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = remember { ScrollState(0) }
    ScrollContainer(scroll, modifier, scrollbar = false) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
    }
}

@Composable
internal fun SettingsGroup(title: String, modifier: Modifier = Modifier, count: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        SectionLabel(title, Modifier.padding(start = 2.dp, bottom = 8.dp), count)
        GroupCard(content = content)
    }
}

@Composable
internal fun <T> ShellSelect(
    selected: T,
    options: List<T>,
    label: (T) -> String,
    detail: ((T) -> String)? = null,
    menuWidth: Dp = SelectMenuWidth,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit = {},
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        SelectBox(label(selected), open, {
            if (!open) onOpen()
            open = !open
        }, modifier)
        if (open) {
            EscapeCloses { open = false }
            Popup(rememberAnchoredPosition(Placement.BelowEnd, 4.dp), { open = false }, PopupProperties(focusable = true)) {
                MenuCard(Modifier.width(menuWidth)) {
                    options.forEach { option ->
                        val on = option == selected
                        MenuRow(label(option), selected = on, detail = detail?.invoke(option), trailingIcon = "check".takeIf { on }, height = 34.dp) {
                            open = false
                            onSelect(option)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chevron(text: String? = null) {
    val palette = shellPalette()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        text?.let { ShellLine(it, 13.sp, color = palette.sub) }
        ShellIcon("chevron-right", palette.sub, 16.dp)
    }
}

@Composable
internal fun SettingsPage(state: SocialPageState, modifier: Modifier, onVoice: (() -> Unit)? = null) {
    val palette = shellPalette()
    val stored by SocialSettingsRepository.settings.collectAsState()
    val settings = stored ?: SocialSettingsRepository.current
    val muted by FriendsRepository.mutedFriends.collectAsState()
    var showMuted by remember { mutableStateOf(false) }
    var voice by remember { mutableStateOf(VoiceProviders.mode()) }
    LaunchedEffect(Unit) { SocialSettingsRepository.refresh() }
    Column(modifier.background(palette.main)) {
        TopBar { TopTitle("Social settings", null, Modifier.weight(1f)) }
        PageScroll(Modifier.fillMaxWidth().weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    SettingsGroup("Notifications") {
                        OptionRow("Friend online pop-ups", "A pop-up when a friend comes online.", true) {
                            Switch(settings.notifyFriendsOnline, { on -> SocialSettingsRepository.update { it.copy(notifyFriendsOnline = on) } }, stateLabel = false)
                        }
                        OptionRow("Only best friends", "Skip pop-ups for everyone else.", false) {
                            Switch(
                                settings.notifyBestFriendsOnly,
                                { on -> SocialSettingsRepository.update { it.copy(notifyBestFriendsOnly = on) } },
                                enabled = settings.notifyFriendsOnline,
                                stateLabel = false,
                            )
                        }
                        OptionRow("Muted friends", "No pop-ups from these friends.", false, { showMuted = !showMuted }) { Chevron(muted.size.toString()) }
                        if (showMuted) {
                            HLine()
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (muted.isEmpty()) ShellLine("No muted friends.", 13.sp, color = palette.sub)
                                muted.forEach { player ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ShellHead(seedOf(player), 24.dp)
                                        ShellLine(PlayerNamesRepository.displayName(player), 14.sp, Modifier.weight(1f), color = palette.text)
                                        ShellButton("Unmute", { FriendsRepository.setNotifyOnline(player, true) }, small = true)
                                    }
                                }
                            }
                        }
                    }
                    SettingsGroup("Privacy") {
                        OptionRow("Remember people I play with", "Shows them in Discover, and you in theirs.", true) {
                            Switch(settings.recordEncounters, { on -> SocialSettingsRepository.update { it.copy(recordEncounters = on) } }, stateLabel = false)
                        }
                        OptionRow("Who can send me friend requests", null, false) {
                            ShellSelect(settings.friendRequestsFrom, FriendRequestsFrom.entries.toList(), { it.label }, ::requestsFromDetail, RequestsMenuWidth) { from ->
                                SocialSettingsRepository.update { it.copy(friendRequestsFrom = from) }
                            }
                        }
                        OptionRow("Who can add you to group chats", null, false) {
                            ShellSelect(settings.groupAddsFrom, GroupAddsFrom.entries.toList(), { it.label }, ::groupAddsDetail, RequestsMenuWidth) { from ->
                                SocialSettingsRepository.update { it.copy(groupAddsFrom = from) }
                            }
                        }
                        OptionRow("Profile privacy", "Who sees your profile, friends and activity.", false, { state.showSection(SocialSection.EditProfile) }) { Chevron() }
                        OptionRow("Message privacy", "How your messages are stored.", false, { SocialPageState.open(SocialDialog.MessagesKept) }) { Chevron() }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShellIcon("info", palette.sub, 13.dp, Modifier.padding(top = 2.dp))
                        ShellLine("Groups you're already in stay. Party chat and support chats aren't affected.", 12.sp, Modifier.weight(1f), color = palette.sub, line = 16.sp, maxLines = 3)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    SettingsGroup("Voice") {
                        OptionRow("Voice provider", null, true) {
                            ShellSelect(voice, VoiceProviderMode.entries.toList(), { it.label }, { it.detail }, ProviderMenuWidth) { mode ->
                                voice = mode
                                VoiceProviders.setMode(mode)
                            }
                        }
                        VoiceProviderList(voice, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp))
                        if (onVoice != null) {
                            OptionRow("Voice and devices", "Microphone, speakers, noise suppression.", false, onVoice) { Chevron() }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface ProfileLoad {
    object Loading : ProfileLoad

    object Failed : ProfileLoad

    class Ready(val saved: ProfileSettings) : ProfileLoad
}

internal object ProfileDraft {
    var draft by mutableStateOf(ProfileSettings())
}

@Composable
internal fun EditProfilePage(state: SocialPageState, modifier: Modifier) {
    val palette = shellPalette()
    var load by remember { mutableStateOf<ProfileLoad>(ProfileLoad.Loading) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saveRetryAt by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(saveRetryAt) {
        if (saveRetryAt == 0L) return@LaunchedEffect
        delay(saveRetryAt - System.currentTimeMillis())
        saveRetryAt = 0L
        error = null
    }

    fun reload() {
        load = ProfileLoad.Loading
        scope.launch {
            withContext(Dispatchers.IO) { ProfileApi.ownSettings() }
                .onSuccess {
                    ProfileDraft.draft = it
                    load = ProfileLoad.Ready(it)
                }
                .onFailure { load = ProfileLoad.Failed }
        }
    }

    LaunchedEffect(Unit) { reload() }

    LaunchedEffect(Unit) {
        OwnProfileSettings.changes.collect { remote ->
            val ready = load as? ProfileLoad.Ready ?: return@collect
            if (ProfileDraft.draft == ready.saved) ProfileDraft.draft = remote
            load = ProfileLoad.Ready(remote)
        }
    }

    fun close() = state.showSection(SocialSection.Friends)

    fun save() {
        if (saving) return
        if ((load as? ProfileLoad.Ready)?.saved == ProfileDraft.draft) {
            close()
            return
        }
        saving = true
        error = null
        scope.launch {
            withContext(Dispatchers.IO) { ProfileApi.saveSettings(ProfileDraft.draft) }
                .onSuccess {
                    saving = false
                    load = ProfileLoad.Ready(ProfileDraft.draft)
                    close()
                }
                .onFailure { failure ->
                    saving = false
                    val parsed = failure.socialFailure()
                    if (SocialFailure.isRateLimited(parsed)) {
                        val minutes = parsed.minutesToWait()
                        saveRetryAt = parsed.retryAt()
                        error = "You can save your profile 10 times an hour." +
                            if (minutes != null) " Try again in $minutes ${if (minutes == 1L) "minute" else "minutes"}." else " Try again later."
                    } else {
                        error = "Couldn't save your profile. Try again in a moment."
                    }
                }
        }
    }

    val ready = load as? ProfileLoad.Ready
    val draft = ProfileDraft.draft
    Column(modifier.background(palette.main)) {
        TopBar {
            TopTitle("Edit profile", "What others see when they open your profile", Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShellButton("Cancel", ::close)
                ShellButton("Save", ::save, kind = ShellButtonKind.Primary, enabled = ready != null && !saving && saveRetryAt == 0L)
            }
        }
        PageScroll(Modifier.fillMaxWidth().weight(1f)) {
            when (load) {
                ProfileLoad.Loading -> ShellLine("Loading your profile...", 14.sp, color = palette.sub)
                ProfileLoad.Failed -> NoteBanner("alert-circle", "Couldn't load your profile.", NoteTone.Danger) {
                    ShellButton("Try again", ::reload, small = true)
                }
                is ProfileLoad.Ready -> ProfileFields(draft) { ProfileDraft.draft = it }
            }
            error?.let { InlineNote("alert-circle", it) }
        }
    }
}

@Composable
private fun ProfileFields(draft: ProfileSettings, onChange: (ProfileSettings) -> Unit) {
    val palette = shellPalette()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellLine("Pronouns", 14.sp, color = palette.text, weight = FontWeight.SemiBold)
        ShellLine("Pick any that fit, or none.", 12.sp, color = palette.faint, line = 16.sp)
        Pronoun.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { pronoun ->
                    val on = pronoun.key in draft.pronouns
                    ShellCheck(pronoun.label.takeIf { '/' in it } ?: pronoun.label.replaceFirstChar { it.uppercase() }, on, Modifier.width(PronounWidth)) {
                        val keys = if (on) draft.pronouns - pronoun.key else draft.pronouns + pronoun.key
                        onChange(draft.copy(pronouns = Pronoun.entries.map { it.key }.filter { it in keys }))
                    }
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellLine("Privacy", 14.sp, color = palette.text, weight = FontWeight.SemiBold)
        GroupCard {
            OptionRow("Who can see my profile", "Blocked players never can.", true) {
                ShellSelect(draft.visibility, ProfileVisibility.entries.toList(), { it.label }, { it.detail }, VisibilityMenuWidth) { onChange(draft.copy(visibility = it)) }
            }
            OptionRow("Who can see my friends", "Your friend count and mutual friends.", false) {
                ShellSelect(draft.friendListVisibility, ProfileVisibility.entries.toList(), { it.label }, { it.detail }, VisibilityMenuWidth) { onChange(draft.copy(friendListVisibility = it)) }
            }
            OptionRow("Show me in mutual friends", "Lets you show up on other people's profiles.", false) {
                Switch(draft.showInMutualFriends, { onChange(draft.copy(showInMutualFriends = it)) }, stateLabel = false)
            }
            OptionRow("Show what I'm playing", "Your server or world, to friends only.", false) {
                Switch(draft.showRecentActivity, { onChange(draft.copy(showRecentActivity = it)) }, stateLabel = false)
            }
            val discord by DiscordLink.state.collectAsState()
            LaunchedEffect(Unit) { if (!discord.loaded) DiscordLink.refresh() }
            val unlinked = discord.loaded && discord.link == null
            OptionRow("Show my Discord", if (unlinked) "Link a Discord account from your account menu first." else "Your linked Discord username.", false) {
                Switch(draft.showDiscord && !unlinked, { onChange(draft.copy(showDiscord = it)) }, enabled = !unlinked, stateLabel = false)
            }
        }
    }
}

@Composable
internal fun ShellCheck(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    content: (@Composable RowScope.() -> Unit)? = null,
    onToggle: () -> Unit,
) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(4.dp)
    Row(
        modifier
            .control(label, onToggle, A11yRole.Checkbox, checked = checked, shape = PolyTheme.shape(6.dp))
            .padding(horizontal = 2.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(shape)
                .background(if (checked) palette.accent else Color.Transparent)
                .border(1.5.dp, if (checked) palette.accent else palette.sub, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) ShellIcon("tick", Color.White, 11.dp)
        }
        if (content != null) content() else ShellLine(label, 14.sp, color = palette.text)
    }
}

@Composable
internal fun ProfilePreviewAside(modifier: Modifier) {
    var asFriend by remember { mutableStateOf(true) }
    val draft = ProfileDraft.draft
    AsideColumn(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Preview as", Modifier.weight(1f))
            PreviewAsSwitch(asFriend) { asFriend = it }
        }
        ProfilePreview(draft.pronouns, Modifier.fillMaxWidth(), draft.visibility, asFriend)
    }
}

@Composable
private fun PreviewAsSwitch(asFriend: Boolean, onChange: (Boolean) -> Unit) {
    ShellSegments(listOf(true to "A friend", false to "Anyone else"), asFriend, onChange)
}

@Composable
internal fun RecentInfoAside(modifier: Modifier) {
    val palette = shellPalette()
    val stored by SocialSettingsRepository.settings.collectAsState()
    val settings = stored ?: SocialSettingsRepository.current
    AsideColumn(modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShellLine("About this list", 18.sp, Modifier.padding(top = 4.dp), color = palette.text, weight = FontWeight.Bold, line = 24.sp)
            InfoNote("clock", "Someone shows up after 3 minutes near you, or 3 minutes in the same party or hosted world.")
            InfoNote("users-01", "Only PolyPlus players show up. It keeps your 100 most recent, and everyone from the last 30 days.")
            InfoNote("globe-01", "No server or location is saved. You show up in their list too.")
            InfoNote("slash-circle", "Blocked players never show up, either way.")
            GroupCard(Modifier.padding(top = 6.dp)) {
                OptionRow("Remember people I play with", "Off hides you from others and stops adding people.", true) {
                    Switch(settings.recordEncounters, { on -> SocialSettingsRepository.update { it.copy(recordEncounters = on) } }, stateLabel = false)
                }
            }
        }
    }
}

@Composable
private fun InfoNote(icon: String, text: String) {
    val palette = shellPalette()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShellIcon(icon, palette.sub, 14.dp, Modifier.padding(top = 1.dp))
        ShellLine(text, 12.sp, color = palette.sub, line = 17.sp, maxLines = 4)
    }
}

@Composable
internal fun ProfileAside(state: SocialPageState, snapshot: SocialSnapshot, person: SocialPerson, modifier: Modifier, chat: Boolean = false) {
    AsideColumn(modifier) {
        ProfileCard(state, snapshot, person, Modifier.fillMaxWidth().weight(1f), chat)
    }
}
