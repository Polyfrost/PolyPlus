@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.Card
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.ProfilePreview
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialDialog
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialPageState
import org.polyfrost.polyplus.client.gui.lobbysocial.VoiceProviderList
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
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.OwnProfileSettings
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.SocialSettingsRepository
import org.polyfrost.polyplus.client.social.DiscordLink

private val SettingControlWidth = 200.dp
private val PreviewWidth = 200.dp

@Composable
private fun SettingSection(title: String, eyebrow: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title, eyebrow = eyebrow, contentPadding = PaddingValues(0.dp))
        content()
    }
}

@Composable
private fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), border = CardBorder.Solid, hoverGlow = false) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingRow(title: String, detail: String?, first: Boolean = false, onClick: (() -> Unit)? = null, control: @Composable () -> Unit) {
    if (!first) Divider()
    val clickable = onClick?.let { Modifier.selectableRow(false, it, title, role = A11yRole.Button) } ?: Modifier
    Row(
        Modifier.fillMaxWidth().then(clickable).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = PolyTheme.current.typography.label)
            detail?.let { Text(it, color = SocialTextSecondary, style = PolyTheme.current.typography.small) }
        }
        control()
    }
}

@Composable
private fun SettingLinkRow(title: String, detail: String?, value: String? = null, open: Boolean = false, onClick: () -> Unit) {
    SettingRow(title, detail, onClick = onClick) {
        value?.let { Text(it, color = SocialTextSecondary, style = PolyTheme.current.typography.small) }
        LobbyIcon(if (open) "chevron-up" else "chevron-right", SocialTextSecondary, 16.dp)
    }
}

@Composable
internal fun SocialSettingsDialog(onDismiss: () -> Unit) {
    val stored by SocialSettingsRepository.settings.collectAsState()
    val settings = stored ?: SocialSettingsRepository.current
    val muted by FriendsRepository.mutedFriends.collectAsState()
    var showMuted by remember { mutableStateOf(false) }
    var voice by remember { mutableStateOf(VoiceProviders.mode()) }
    LaunchedEffect(Unit) { SocialSettingsRepository.refresh() }

    ModalDialog(
        onDismiss,
        width = 560.dp,
        title = { DialogTitle("Social settings") },
        buttons = { TextButton(text = "Done", onClick = onDismiss, style = ControlStyle.Primary, size = ControlSize.Large) },
    ) {
        SettingSection("Notifications") {
            SettingCard {
                SettingRow("Friend online pop-ups", "A pop-up when a friend comes online.", first = true) {
                    Switch(settings.notifyFriendsOnline, { on -> SocialSettingsRepository.update { it.copy(notifyFriendsOnline = on) } }, stateLabel = false)
                }
                SettingRow("Only best friends", "Skip pop-ups for everyone else.") {
                    Switch(
                        settings.notifyBestFriendsOnly,
                        { on -> SocialSettingsRepository.update { it.copy(notifyBestFriendsOnly = on) } },
                        enabled = settings.notifyFriendsOnline,
                        stateLabel = false,
                    )
                }
                SettingLinkRow("Muted friends", "No pop-ups from these friends.", muted.size.toString(), showMuted) { showMuted = !showMuted }
                if (showMuted) {
                    Divider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (muted.isEmpty()) {
                            Text("No muted friends.", color = SocialTextSecondary, style = PolyTheme.current.typography.small)
                        }
                        muted.forEach { player ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SocialAvatar(player, 24.dp)
                                Text(PlayerNamesRepository.displayName(player), modifier = Modifier.weight(1f))
                                TextButton(text = "Unmute", onClick = { FriendsRepository.setNotifyOnline(player, true) }, size = ControlSize.Compact)
                            }
                        }
                    }
                }
            }
        }
        SettingSection("Privacy") {
            SettingCard {
                SettingRow("Remember people I play with", "Shows them in Recently played with, and you in theirs.", first = true) {
                    Switch(settings.recordEncounters, { on -> SocialSettingsRepository.update { it.copy(recordEncounters = on) } }, stateLabel = false)
                }
                SettingRow("Who can send me friend requests", null) {
                    Select(
                        selected = settings.friendRequestsFrom,
                        options = FriendRequestsFrom.entries.toList(),
                        onSelect = { from -> SocialSettingsRepository.update { it.copy(friendRequestsFrom = from) } },
                        modifier = Modifier.width(SettingControlWidth),
                        label = { it.label },
                    )
                }
                SettingRow("Who can add you to group chats", "Groups you're already in stay. Party chat and support chats aren't affected.") {
                    Select(
                        selected = settings.groupAddsFrom,
                        options = GroupAddsFrom.entries.toList(),
                        onSelect = { from -> SocialSettingsRepository.update { it.copy(groupAddsFrom = from) } },
                        modifier = Modifier.width(SettingControlWidth),
                        label = { it.label },
                    )
                }
                SettingLinkRow("Profile privacy", "Who sees your profile, friends and activity.") { SocialPageState.open(SocialDialog.EditProfile) }
                SettingLinkRow("Message privacy", "How your messages are stored.") { SocialPageState.open(SocialDialog.MessagesKept) }
            }
        }
        SettingSection("Voice") {
            SettingCard {
                SettingRow("Voice provider", voice.detail, first = true) {
                    Select(
                        selected = voice,
                        options = VoiceProviderMode.entries.toList(),
                        onSelect = { mode ->
                            voice = mode
                            VoiceProviders.setMode(mode)
                        },
                        modifier = Modifier.width(SettingControlWidth),
                        label = { it.label },
                    )
                }
                VoiceProviderList(voice, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp))
            }
        }
    }
}

private sealed interface ProfileEditState {
    object Loading : ProfileEditState

    object LoadFailed : ProfileEditState

    class Ready(val saved: ProfileSettings) : ProfileEditState
}

@Composable
internal fun EditProfileDialog(onDismiss: () -> Unit) {
    var state by remember { mutableStateOf<ProfileEditState>(ProfileEditState.Loading) }
    var draft by remember { mutableStateOf(ProfileSettings()) }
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

    fun load() {
        state = ProfileEditState.Loading
        scope.launch {
            withContext(Dispatchers.IO) { ProfileApi.ownSettings() }
                .onSuccess {
                    draft = it
                    state = ProfileEditState.Ready(it)
                }
                .onFailure { state = ProfileEditState.LoadFailed }
        }
    }

    LaunchedEffect(Unit) { load() }

    LaunchedEffect(Unit) {
        OwnProfileSettings.changes.collect { remote ->
            val ready = state as? ProfileEditState.Ready ?: return@collect
            if (draft == ready.saved) draft = remote
            state = ProfileEditState.Ready(remote)
        }
    }

    fun save() {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            withContext(Dispatchers.IO) { ProfileApi.saveSettings(draft) }
                .onSuccess {
                    saving = false
                    onDismiss()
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

    val ready = state as? ProfileEditState.Ready
    ModalDialog(
        onDismiss,
        width = 780.dp,
        title = { DialogTitle("Edit profile") },
        buttons = {
            TextButton(text = "Cancel", onClick = onDismiss, size = ControlSize.Large)
            TextButton(
                text = "Save",
                onClick = ::save,
                style = ControlStyle.Primary,
                enabled = ready != null && draft != ready.saved && !saving && saveRetryAt == 0L,
                size = ControlSize.Large,
            )
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("What others see when they open your profile", color = SocialTextSecondary)
                when (state) {
                    ProfileEditState.Loading -> Text("Loading your profile...", color = SocialTextSecondary)
                    ProfileEditState.LoadFailed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Couldn't load your profile.", color = SocialDangerText, modifier = Modifier.weight(1f))
                        TextButton(text = "Try again", onClick = ::load, size = ControlSize.Compact)
                    }
                    is ProfileEditState.Ready -> ProfileEditFields(draft) { draft = it }
                }
                error?.let { Text(it, color = SocialDangerText, style = PolyTheme.current.typography.small) }
            }
            ProfilePreview(draft.pronouns, Modifier.width(PreviewWidth))
        }
    }
}

@Composable
private fun ProfileEditFields(draft: ProfileSettings, onChange: (ProfileSettings) -> Unit) {
    SettingSection("Pronouns", eyebrow = false) {
        Text("Pick any that fit, or none.", color = SocialTextSecondary, style = PolyTheme.current.typography.small)
        Pronoun.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { pronoun ->
                    Checkbox(
                        checked = pronoun.key in draft.pronouns,
                        onCheckedChange = { on ->
                            val keys = if (on) draft.pronouns + pronoun.key else draft.pronouns - pronoun.key
                            onChange(draft.copy(pronouns = Pronoun.entries.map { it.key }.filter { it in keys }))
                        },
                        modifier = Modifier.weight(1f).height(28.dp),
                        label = pronoun.label,
                    )
                }
            }
        }
    }
    SettingSection("Privacy", eyebrow = false) {
        SettingCard {
            SettingRow("Who can see my profile", "Blocked players never can.", first = true) {
                VisibilitySelect(draft.visibility) { onChange(draft.copy(visibility = it)) }
            }
            SettingRow("Who can see my friends", "Your friend count and mutual friends.") {
                VisibilitySelect(draft.friendListVisibility) { onChange(draft.copy(friendListVisibility = it)) }
            }
            SettingRow("Show me in mutual friends", "Lets you show up on other people's profiles.") {
                Switch(draft.showInMutualFriends, { onChange(draft.copy(showInMutualFriends = it)) }, stateLabel = false)
            }
            SettingRow("Show what I'm playing", "Your server or world, to friends only.") {
                Switch(draft.showRecentActivity, { onChange(draft.copy(showRecentActivity = it)) }, stateLabel = false)
            }
            val discord by DiscordLink.state.collectAsState()
            LaunchedEffect(Unit) { if (!discord.loaded) DiscordLink.refresh() }
            val unlinked = discord.loaded && discord.link == null
            SettingRow("Show my Discord", if (unlinked) "Link a Discord account from your account menu first." else "Your linked Discord username.") {
                Switch(draft.showDiscord && !unlinked, { onChange(draft.copy(showDiscord = it)) }, enabled = !unlinked, stateLabel = false)
            }
        }
    }
}

@Composable
private fun VisibilitySelect(selected: ProfileVisibility, onSelect: (ProfileVisibility) -> Unit) {
    Select(
        selected = selected,
        options = ProfileVisibility.entries.toList(),
        onSelect = onSelect,
        modifier = Modifier.width(SettingControlWidth),
        label = { it.label },
    )
}
