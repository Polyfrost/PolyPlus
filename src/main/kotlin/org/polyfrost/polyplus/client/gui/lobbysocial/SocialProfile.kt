@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.MenuEntry
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment
import org.polyfrost.polyplus.client.cosmetics.MojangSkin
import org.polyfrost.polyplus.client.cosmetics.MojangSkinService
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinLibrary
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinModel
import org.polyfrost.polyplus.client.gui.RasterImage
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.preview.PlayerPreview
import org.polyfrost.polyplus.client.gui.preview.PlayerPreviewSource
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.Activity
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.network.http.responses.Profile
import org.polyfrost.polyplus.client.network.http.responses.ProfileVisibility
import org.polyfrost.polyplus.client.network.http.responses.Pronoun
import org.polyfrost.polyplus.client.network.http.responses.RelationshipStatus
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.FriendLimits
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.ProfileLoad
import org.polyfrost.polyplus.client.social.ProfilesRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.time.Duration
import java.time.Instant
import java.util.UUID

private enum class ProfileView { Own, Full, Basic, Missing, Blocked, Loading, Failed }

private val StageHeight = 230.dp
private val MiniFace = 64.dp
private val ProfileMenuWidth = 220.dp
private const val STAGE_SHADOW = 0x59000000
private const val STAGE_SHADOW_STOP = 0.7f
private const val STAGE_SHADOW_Y = 0.88f
private const val STAGE_SHADOW_SQUASH = 1f / 3f
private const val SKIN_POLL_MILLIS = 200L
private const val SKIN_POLLS = 50
private const val MAX_MUTUAL_HEADS = 5
private val STACKED_ACTIONS_WIDTH = 360.dp
private val NowIcon = 36.dp
private const val NOW_TICK_MILLIS = 30_000L
private const val MINUTES_PER_HOUR = 60L
private const val FRONT_YAW = 225f
private const val STAGE_MODEL_SCALE = 0.475f
private const val STAGE_ANCHOR = 0.556f

@Composable
internal fun ProfileCard(state: SocialPageState, snapshot: SocialSnapshot, listed: SocialPerson, modifier: Modifier, chat: Boolean = false) {
    LaunchedEffect(listed.id) { ProfilesRepository.load(listed.id, force = true) }
    val profiles by ProfilesRepository.profiles.collectAsState()
    val closed by FriendsRepository.closedToRequests.collectAsState()
    val failedRequests by FriendsRepository.failedRequests.collectAsState()
    val load = profiles[ProfilesRepository.keyOf(listed.id)] ?: ProfileLoad.Loading
    val profile = (load as? ProfileLoad.Loaded)?.profile
    val resolved = profile?.name ?: PlayerNamesRepository.displayName(listed.id)
    val person = if (resolved == listed.name) listed else listed.copy(name = resolved)
    val own = PartyRepository.samePlayer(person.id, ChatIdentity.localId())
    val changes by FriendsRepository.relationshipChanges.collectAsState()
    FriendsRepository.blockedIds.collectAsState().value
    val listedFriend = snapshot.isFriend(person.id)
    val indexedFriend = FriendsRepository.isIndexedFriend(person.id)
    val serverFriend = key(person.id) {
        produceState(false, own, listedFriend, indexedFriend, changes) {
            if (own || listedFriend || indexedFriend) return@produceState
            SocialApi.relationship(person.id).onSuccess { value = it.relationship == RelationshipStatus.Friend }
        }.value
    }
    val friend = listedFriend || indexedFriend || serverFriend
    val view = when {
        own -> ProfileView.Own
        snapshot.isBlocked(person.id) || FriendsRepository.isBlocked(person.id) -> ProfileView.Blocked
        load is ProfileLoad.Loaded -> ProfileView.Full
        load == ProfileLoad.Hidden && friend -> ProfileView.Basic
        load == ProfileLoad.Hidden -> ProfileView.Missing
        load == ProfileLoad.Failed -> ProfileView.Failed
        else -> ProfileView.Loading
    }
    val palette = shellPalette()
    Column(modifier) {
        when (view) {
            ProfileView.Own, ProfileView.Full -> FullCard(state, snapshot, person, profile, friend, own, closed, chat)
            ProfileView.Basic -> MiniCard(person, false, { StatusText(person, profile) }, "lock", "${person.name} keeps their profile private.") {
                ShellButton("Message", { state.source.message(person) }, Modifier.weight(1f), kind = ShellButtonKind.Primary, icon = "message-chat-circle", center = true)
                partyInviteItem(person.id)?.let { invite ->
                    ShellButton(invite.label, invite.onClick, Modifier.weight(1f), enabled = invite.enabled, center = true)
                }
            }
            ProfileView.Missing -> MiniCard(
                person,
                true,
                { ShellLine("Profile not available", 13.sp, color = palette.sub, line = 18.sp) },
                null,
                "This player doesn't exist, or their profile is private.",
                "Couldn't send a friend request.".takeIf { person.id.lowercase() in failedRequests },
            ) {
                val block = blockMenuItem(state.source, person) { state.selected = null }
                ShellButton("Block", block.onClick, Modifier.weight(1f), icon = "slash-circle", center = true)
                ShellButton("Report", reportMenuItem(person.id).onClick, Modifier.weight(1f), icon = "flag", center = true)
            }
            ProfileView.Blocked -> MiniCard(person, true, { ShellLine("You blocked ${person.name}", 13.sp, color = palette.sub, line = 18.sp) }, null, "You can't see each other's profiles while ${person.name} is blocked.") {
                ShellButton("Unblock", { state.source.unblock(person) }, Modifier.weight(1f), center = true)
                ShellButton("Report", reportMenuItem(person.id).onClick, Modifier.weight(1f), icon = "flag", center = true)
            }
            ProfileView.Loading -> LoadingCard()
            ProfileView.Failed -> EmptyBlock("alert-circle", "Couldn't load this profile", "Check your connection, then try again.", Modifier.fillMaxSize()) {
                ShellButton("Try again", { ProfilesRepository.load(person.id, force = true) }, icon = "refresh-cw-01")
            }
        }
    }
}

@Composable
private fun ColumnScope.FullCard(state: SocialPageState, snapshot: SocialSnapshot, person: SocialPerson, profile: Profile?, friend: Boolean, own: Boolean, closed: Set<String>, chat: Boolean) {
    val palette = shellPalette()
    ProfileStage(person.id, own)
    val scroll = remember { ScrollState(0) }
    ScrollContainer(scroll, Modifier.fillMaxWidth().weight(1f), scrollbar = false) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(person.name, color = palette.text, style = shellText(20.sp, 26.sp, FontWeight.SemiBold), maxLines = 1, softWrap = false)
                    if (!chat && profile?.plus == true) ShellBadge("Plus", false)
                    if (!chat && profile?.staff == true) ShellBadge("Staff", true)
                }
                if (!chat) Pronoun.describe(profile?.pronouns.orEmpty())?.let { ShellLine(it, 14.sp, color = palette.sub, line = 20.sp) }
                StatusText(person, profile)
                nowPlaying(person, profile)?.let { NowPlaying(state, snapshot, person, it, friend && !own) }
                Column(Modifier.padding(top = 12.dp)) {
                    if (profile != null) ProfileFacts(snapshot, profile, friend && !own, person, chat)
                    if (own) SmallNote("info", "This is how others see you. Your activity only shows to friends.", Modifier.padding(top = 10.dp))
                }
            }
            val showMessage = friend && !own && !chattingWith(snapshot, person)
            val invite = if (friend && !own) partyInviteItem(person.id)?.takeIf { person.online } else null
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val narrow = maxWidth < STACKED_ACTIONS_WIDTH
                val stacked = showMessage && invite != null && narrow
                Column {
                    if (stacked) {
                        ShellButton("Message", { state.source.message(person) }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), kind = ShellButtonKind.Primary, icon = "message-chat-circle", center = true)
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (stacked) 8.dp else 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            own -> ShellButton("Edit profile", { SocialPageState.open(SocialDialog.EditProfile) }, Modifier.weight(1f), icon = "edit-02", center = true)
                            friend -> {
                                if (showMessage && !stacked) {
                                    ShellButton("Message", { state.source.message(person) }, Modifier.weight(1f), kind = ShellButtonKind.Primary, icon = "message-chat-circle", center = true)
                                }
                                invite?.let {
                                    ShellButton(it.label, it.onClick, Modifier.weight(1f), icon = "user-plus-01", enabled = it.enabled, center = true)
                                }
                                ProfileMenu(profileFriendItems(state, person))
                            }
                            else -> {
                                val request = snapshot.requestWith(person.id)
                                val notAccepting = request == null && (profile?.acceptsFriendRequests == false || FriendsRepository.isClosedToRequests(person.id, closed))
                                if (notAccepting) {
                                    ShellButton(FriendLimits.CLOSED_LABEL, {}, Modifier.weight(1f), icon = "slash-circle".takeUnless { narrow }, enabled = false, small = narrow, center = true)
                                } else {
                                    val item = friendshipMenuItem(state, snapshot, person)
                                    ShellButton(item.label, item.onClick, Modifier.weight(1f), kind = ShellButtonKind.Primary, icon = "user-plus-01", enabled = item.enabled, center = true)
                                }
                                ProfileMenu(personMenuItems(state, snapshot, person).filterNot { it.label == "View profile" })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun chattingWith(snapshot: SocialSnapshot, person: SocialPerson): Boolean {
    val active = SocialChatLink.active ?: return false
    return snapshot.allThreads.any { thread -> thread.id == active.id && !thread.group && thread.people.any { PartyRepository.samePlayer(it.id, person.id) } }
}

@Composable
private fun ProfileMenu(items: List<MenuEntry>) {
    if (items.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        SquareButton("dots-vertical", "More", { open = !open }, size = 34.dp, on = open)
        if (open) {
            EscapeCloses { open = false }
            Popup(rememberAnchoredPosition(Placement.BelowEnd, 4.dp), { open = false }, PopupProperties(focusable = true)) {
                ShellMenu(items, { open = false }, Modifier.width(ProfileMenuWidth))
            }
        }
    }
}

@Composable
private fun StatusText(person: SocialPerson, profile: Profile?) {
    val palette = shellPalette()
    val status = statusLine(person, profile)
    val presence = if (person.livePresence) person.presence else profile?.status ?: person.presence
    val color = when {
        status == "Offline" || status.startsWith("Offline · ") -> ShellOffline
        presence == PlayerStatus.Busy -> ShellBusy
        presence == PlayerStatus.Away -> ShellAway
        else -> ShellOnline
    }
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(PolyTheme.current.circleShape).background(color))
        ShellLine(status, 13.sp, color = palette.sub, line = 18.sp, maxLines = 2)
    }
}

private val SocialPerson.livePresence: Boolean
    get() = presenceKnown && presence != PlayerStatus.Unknown

private fun statusLine(person: SocialPerson, profile: Profile?): String {
    if (person.livePresence) return if (person.online) person.headline else offlineLine(person.lastSeenAt ?: profile?.lastSeenAt)
    (profile?.customStatus ?: person.customStatus?.takeIf { person.online })?.let { return it }
    val activity = profile?.activity?.takeUnless { it.kind == "menu" && (person.presence == PlayerStatus.Away || person.presence == PlayerStatus.Busy) }?.label
    if (person.presenceKnown) return if (person.online) activity ?: person.status else offlineLine(profile?.lastSeenAt ?: person.lastSeenAt)
    activity?.let { return it }
    return when (profile?.status) {
        PlayerStatus.Online -> "Online"
        PlayerStatus.Busy -> "Busy"
        PlayerStatus.Away -> "Away"
        PlayerStatus.Mobile -> "On mobile"
        else -> offlineLine(profile?.lastSeenAt)
    }
}

private fun offlineLine(lastSeenAt: String?): String {
    val ago = lastSeenAt?.let(::timeAgo)?.takeIf { it.isNotEmpty() } ?: return "Offline"
    return "Offline · last seen $ago"
}

private fun nowPlaying(person: SocialPerson, profile: Profile?): Activity? {
    val activity = (if (person.livePresence) person.nowPlaying else profile?.activity ?: person.nowPlaying) ?: return null
    if (person.presenceKnown && !person.online) return null
    if (activity.kind == null || activity.kind == "menu") return null
    return activity
}

@Composable
private fun NowPlaying(state: SocialPageState, snapshot: SocialSnapshot, person: SocialPerson, activity: Activity, friend: Boolean) {
    val palette = shellPalette()
    val elapsed by produceState(elapsedLabel(activity.startedAt), activity.startedAt) {
        while (true) {
            delay(NOW_TICK_MILLIS)
            value = elapsedLabel(activity.startedAt)
        }
    }
    val invite = if (friend && activity.joinable) snapshot.worlds.firstOrNull { !it.accepted && PartyRepository.samePlayer(it.host.id, person.id) } else null
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(PolyTheme.shape(10.dp)).background(palette.raise).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(NowIcon).clip(PolyTheme.shape(8.dp)).background(NowIconBackground), contentAlignment = Alignment.Center) {
            when {
                activity.kind == "multiplayer" -> RasterImage(SOCIAL_ASSETS + if (activity.name.equals("Hypixel", true)) "hypixel.png" else "server.png", Modifier.size(24.dp), ContentScale.Fit)
                else -> ShellIcon(SOCIAL_ASSETS + "minecraft-block.svg", palette.text, 20.dp)
            }
        }
        Column(Modifier.weight(1f)) {
            ShellLine(activity.name ?: activity.label, 13.sp, color = palette.text, weight = FontWeight.SemiBold, line = 17.sp)
            listOfNotNull(activity.detail, elapsed).takeIf { it.isNotEmpty() }?.let {
                ShellLine(it.joinToString(" · "), 12.sp, color = palette.sub, line = 16.sp)
            }
        }
        invite?.let { world -> ShellButton("Join", { state.source.join(world) }, kind = ShellButtonKind.Primary, small = true) }
    }
}

private val NowIconBackground = Color(0xFF0A0E11)

private fun elapsedLabel(startedAt: String?): String? {
    val minutes = startedAt?.let { runCatching { Duration.between(Instant.parse(it), Instant.now()).toMinutes() }.getOrNull() } ?: return null
    return when {
        minutes < 1 -> "Just started"
        minutes < MINUTES_PER_HOUR -> "$minutes min"
        minutes % MINUTES_PER_HOUR == 0L -> "${minutes / MINUTES_PER_HOUR} h"
        else -> "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
    }
}

@Composable
private fun ShellBadge(text: String, staff: Boolean) {
    val palette = shellPalette()
    val base = if (staff) ShellOnline else palette.accent
    Box(
        Modifier.height(20.dp).clip(PolyTheme.shape(5.dp)).background(base.copy(alpha = if (staff) 0.20f else 0.22f)).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        ShellLine(text, 11.sp, color = lerp(base, palette.text, if (staff) 0.4f else 0.45f), weight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileFacts(snapshot: SocialSnapshot, profile: Profile, friend: Boolean, person: SocialPerson, chat: Boolean) {
    val palette = shellPalette()
    if (chat) Pronoun.describe(profile.pronouns)?.let { KeyText("Pronouns", it) }
    if (!chat) profile.memberSince?.let(::sinceLabel)?.let { KeyText("Member since", it) }
    (profile.friendsSince?.let(::sinceLabel) ?: person.since.takeIf { friend })?.let { KeyText("Friends since", it) }
    if (!chat) profile.friendCount?.let { KeyText("Friends", it.toString()) }
    profile.mutualFriends?.takeIf { it.count > 0 }?.let { mutual ->
        KeyValue("Mutual friends") {
            HeadStack(mutual.heads.take(MAX_MUTUAL_HEADS), palette.main)
            ShellLine(mutual.count.toString(), 13.sp, color = palette.text, weight = FontWeight.Medium)
        }
    }
    val groups = if (chat) emptyList() else sharedGroups(snapshot, person, profile)
    if (groups.isNotEmpty()) KeyText("Groups together", groups.joinToString(", "))
    profile.discord?.let { name ->
        KeyValue("Discord") {
            ShellIcon("discord", ShellDiscord, 14.dp)
            ShellLine(name, 13.sp, color = palette.text, weight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ProfileStage(player: String, own: Boolean) {
    val palette = shellPalette()
    val skin = if (own) null else rememberPreviewSkin(player)
    Box(
        Modifier
            .fillMaxWidth()
            .height(StageHeight)
            .drawBehind {
                val center = Offset(size.width / 2f, size.height * STAGE_SHADOW_Y)
                scale(1f, STAGE_SHADOW_SQUASH, center) {
                    drawCircle(
                        Brush.radialGradient(0f to Color(STAGE_SHADOW), STAGE_SHADOW_STOP to Color.Transparent, center = center, radius = 120.dp.toPx()),
                        radius = 120.dp.toPx(),
                        center = center,
                    )
                }
            }
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        when {
            own -> PlayerPreview(Modifier.fillMaxSize(), PlayerPreviewSource.LocalLive, autoSpin = false, modelScale = STAGE_MODEL_SCALE, verticalAnchor = STAGE_ANCHOR, initialYaw = FRONT_YAW, live = true)
            skin != null -> PlayerPreview(
                Modifier.fillMaxSize(),
                PlayerPreviewSource.Override(CosmeticEquipment(), skin = skin),
                autoSpin = false,
                modelScale = STAGE_MODEL_SCALE,
                verticalAnchor = STAGE_ANCHOR,
                initialYaw = FRONT_YAW,
                previewKey = player,
                live = true,
            )
            else -> ShellHead(seedOf(player), 96.dp, Modifier.padding(bottom = 40.dp))
        }
    }
    HLine()
}

@Composable
private fun rememberPreviewSkin(player: String): PreviewSkin? {
    val uuid = remember(player) { runCatching { UUID.fromString(player) }.getOrNull() } ?: return null
    val skin by produceState<MojangSkin?>(null, uuid) {
        value = withContext(Dispatchers.IO) { MojangSkinService.profileSkin(uuid).getOrNull() }
    }
    val current = skin ?: return null
    val hash = current.textureHash ?: return null
    val texture by produceState(SkinLibrary.texture(hash, current.url), hash) {
        var polls = 0
        while (value == null && polls++ < SKIN_POLLS) {
            delay(SKIN_POLL_MILLIS)
            value = SkinLibrary.texture(hash, current.url)
        }
    }
    return texture?.let { PreviewSkin(it, current.model == SkinModel.Slim) }
}

@Composable
private fun MiniCard(
    person: SocialPerson,
    ghost: Boolean,
    line: @Composable () -> Unit,
    noteIcon: String?,
    note: String,
    error: String? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    val palette = shellPalette()
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ShellHead(person.seed, MiniFace, ghost = ghost)
            Column(Modifier.weight(1f)) {
                Text(person.name, color = palette.text, style = shellText(18.sp, 24.sp, FontWeight.SemiBold), maxLines = 1, softWrap = false)
                line()
            }
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            noteIcon?.let { ShellIcon(it, palette.sub, 14.dp, Modifier.padding(top = 2.dp)) }
            ShellLine(note, 13.sp, color = palette.sub, line = 19.sp, maxLines = 3)
        }
        error?.let { InlineNote("alert-circle", it, modifier = Modifier.padding(top = 14.dp)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable
private fun LoadingCard() {
    val palette = shellPalette()
    val block = palette.raise
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(MiniFace).clip(PolyTheme.shape(14.dp)).background(block))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(140.dp).height(16.dp).clip(PolyTheme.shape(4.dp)).background(block))
                Box(Modifier.width(90.dp).height(12.dp).clip(PolyTheme.shape(4.dp)).background(block))
            }
        }
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) {
                Row(Modifier.fillMaxWidth()) {
                    Box(Modifier.width(110.dp).height(12.dp).clip(PolyTheme.shape(4.dp)).background(block))
                    Box(Modifier.weight(1f))
                    Box(Modifier.width(70.dp).height(12.dp).clip(PolyTheme.shape(4.dp)).background(block))
                }
            }
        }
        Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(34.dp).clip(PolyTheme.shape(8.dp)).background(block))
            Box(Modifier.weight(1f).height(34.dp).clip(PolyTheme.shape(8.dp)).background(block))
        }
    }
}

@Composable
internal fun ProfilePreview(pronouns: List<String>, modifier: Modifier, visibility: ProfileVisibility = ProfileVisibility.Everyone, asFriend: Boolean = true) {
    val palette = shellPalette()
    val id = ChatIdentity.localId()
    LaunchedEffect(id) { ProfilesRepository.load(id) }
    val profiles by ProfilesRepository.profiles.collectAsState()
    val profile = (profiles[ProfilesRepository.keyOf(id)] as? ProfileLoad.Loaded)?.profile
    val name = profile?.name ?: ClientPlatform.localPlayerName()
    val seed = seedOf(id)
    Column(modifier) {
        if (!asFriend && visibility != ProfileVisibility.Everyone) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ShellHead(seed, MiniFace, ghost = true)
                    Column(Modifier.weight(1f)) {
                        Text(name, color = palette.text, style = shellText(18.sp, 24.sp, FontWeight.SemiBold), maxLines = 1, softWrap = false)
                        ShellLine("Profile not available", 13.sp, color = palette.sub, line = 18.sp)
                    }
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShellIcon("info", palette.sub, 14.dp, Modifier.padding(top = 2.dp))
                    ShellLine("Anyone who isn't your friend sees this, the same as for a name that doesn't exist.", 13.sp, color = palette.sub, line = 19.sp, maxLines = 3)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShellButton("Block", {}, Modifier.weight(1f), icon = "slash-circle", center = true)
                    ShellButton("Report", {}, Modifier.weight(1f), icon = "flag", center = true)
                }
            }
            return@Column
        }
        ProfileStage(id, true)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, color = palette.text, style = shellText(20.sp, 26.sp, FontWeight.SemiBold), maxLines = 1, softWrap = false)
                if (profile?.plus == true) ShellBadge("Plus", false)
                if (profile?.staff == true) ShellBadge("Staff", true)
            }
            ShellLine("Online", 13.sp, color = palette.sub, line = 18.sp)
            Column(Modifier.padding(top = 12.dp)) {
                Pronoun.describe(pronouns)?.let { KeyText("Pronouns", it) }
                profile?.memberSince?.let(::sinceLabel)?.let { KeyText("Member since", it) }
            }
        }
    }
}

private fun sharedGroups(snapshot: SocialSnapshot, person: SocialPerson, profile: Profile): List<String> {
    val named = profile.sharedGroups.mapNotNull { group -> group.name?.takeIf { it.isNotBlank() } }
    if (named.isNotEmpty()) return named
    return snapshot.allThreads.filter { thread -> thread.group && thread.people.any { PartyRepository.samePlayer(it.id, person.id) } }.map { it.title }
}
