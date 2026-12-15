@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.layout.height
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.minecraft.client.resources.language.I18n
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.polyplus.client.gui.SocialToastHost
import org.polyfrost.polyplus.client.gui.lobbyshell.ConsentStep
import org.polyfrost.polyplus.client.gui.lobbyshell.ConsentWidth
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.PageScrim
import org.polyfrost.polyplus.client.gui.lobbyshell.centerColumn
import org.polyfrost.polyplus.client.network.http.PolyAuthorization
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.social.SocialJump
import org.polyfrost.polyplus.client.social.SocialJumps
import org.polyfrost.polyplus.privacy.PrivacyConsent
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.LoadState
import org.polyfrost.design.ui.components.ToastDefaults

internal enum class SocialAvailability { Ready, Connecting, SignedOut, Declined }

private const val CONNECT_GRACE_MILLIS = 4000L
private const val POLL_MILLIS = 500L

private fun liveAvailability(deadline: Long): SocialAvailability = when {
    !PrivacyConsent.allowsOnlineServices() -> SocialAvailability.Declined
    PolyConnection.isConnected -> SocialAvailability.Ready
    System.currentTimeMillis() < deadline -> SocialAvailability.Connecting
    else -> SocialAvailability.SignedOut
}

@Composable
internal fun rememberAvailability(): SocialAvailability {
    val availability by produceState(liveAvailability(System.currentTimeMillis() + CONNECT_GRACE_MILLIS)) {
        var deadline = System.currentTimeMillis() + CONNECT_GRACE_MILLIS
        while (true) {
            value = liveAvailability(deadline)
            if (value == SocialAvailability.Ready || value == SocialAvailability.Declined) deadline = System.currentTimeMillis() + CONNECT_GRACE_MILLIS
            delay(POLL_MILLIS)
        }
    }
    return availability
}

internal enum class ShellLink {
    Live,
    Reconnecting,
    Offline,
    Reconnected,
    SignInLimited,
    ;

    val stale: Boolean get() = this == Reconnecting || this == Offline || this == SignInLimited
}

internal val LocalShellLink = staticCompositionLocalOf { ShellLink.Live }

private const val RECONNECTED_MILLIS = 3000L

@Composable
internal fun rememberShellLink(availability: SocialAvailability, reached: Boolean): ShellLink {
    val paused = rememberSignInPaused()
    var dropped by remember { mutableStateOf(false) }
    var reconnected by remember { mutableStateOf(false) }
    LaunchedEffect(availability, reached) {
        if (!reached) return@LaunchedEffect
        if (availability == SocialAvailability.Ready) {
            if (dropped) {
                dropped = false
                reconnected = true
                delay(RECONNECTED_MILLIS)
                reconnected = false
            }
        } else if (availability != SocialAvailability.Declined) {
            reconnected = false
            dropped = true
        }
    }
    return when {
        availability == SocialAvailability.Connecting -> ShellLink.Reconnecting
        availability == SocialAvailability.SignedOut -> if (paused) ShellLink.SignInLimited else ShellLink.Offline
        reconnected -> ShellLink.Reconnected
        else -> ShellLink.Live
    }
}

@Composable
internal fun rememberSignInPaused(): Boolean {
    val paused by produceState(PolyAuthorization.isMojangLimited()) {
        while (true) {
            value = PolyAuthorization.isMojangLimited()
            delay(POLL_MILLIS)
        }
    }
    return paused
}

@Composable
internal fun rememberSocialPageState(): SocialPageState {
    val source = remember { LiveSocialSource() }
    val state = remember(source) { SocialPageState(source) }
    LaunchedEffect(source) { source.refresh() }
    DisposableEffect(Unit) { onDispose { state.dialog = null } }
    val jump = SocialJumps.pending
    LaunchedEffect(jump) {
        when (val next = SocialJumps.take()) {
            is SocialJump.Chat -> source.openDirect(next.player)
            is SocialJump.Profile -> state.showProfile(next.player)
            is SocialJump.OnlineFriends -> {
                state.showSection(SocialSection.Friends)
                state.arrivals = next.arrivals
                state.friendFilter = FriendFilter.Online
                state.showFriends = FriendFilter.Online
            }
            null -> Unit
        }
    }
    return state
}

@Composable
internal fun SocialDialogHost(state: SocialPageState) {
    state.dialog?.let { dialog -> state.source.Dialog(dialog) { state.dialog = null } }
}

@Composable
internal fun SocialPage(onBack: () -> Unit, onSwitchAccount: (() -> Unit)? = null) {
    val state = rememberSocialPageState()
    val availability = rememberAvailability()
    var reached by remember { mutableStateOf(false) }
    LaunchedEffect(availability) { if (availability == SocialAvailability.Ready) reached = true }
    val link = rememberShellLink(availability, reached)
    DisposableEffect(Unit) { onDispose { LobbySocialLayout.playShown = true } }
    Box(Modifier.fillMaxSize()) {
        PageScrim()
        if (reached && availability != SocialAvailability.Declined) {
            CompositionLocalProvider(LocalShellLink provides link) {
                LobbySocialPanels(state, state.source.snapshot(), link.stale, onSwitchAccount)
            }
        } else {
            BlockedMessage(availability, state.source, onBack, centerColumn())
        }
        SocialToastHost(Modifier.padding(top = LobbyLayout.Top - ToastDefaults.margin, end = LobbyLayout.Margin - ToastDefaults.margin), alignment = Alignment.TopEnd)
        SocialDialogHost(state)
    }
}

@Composable
internal fun BlockedMessage(availability: SocialAvailability, source: SocialSource, onBack: () -> Unit, modifier: Modifier) {
    val signInPaused = rememberSignInPaused()
    Box(modifier, contentAlignment = Alignment.Center) {
        when (availability) {
            SocialAvailability.Declined -> ConsentStep("Friends, messages and hosted worlds need online services.", Modifier.width(ConsentWidth), onBack) { }
            SocialAvailability.SignedOut -> EmptyState(
                if (signInPaused) I18n.get("polyplus.signIn.limited.title") else "Not signed in",
                Modifier.width(ConsentWidth).socialSurface(),
                text = if (signInPaused) {
                    I18n.get("polyplus.signIn.limited")
                } else {
                    "Friends, messages and hosted worlds need a signed-in Minecraft account and a connection to OneClient."
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "Back", onClick = onBack, modifier = Modifier, size = ControlSize.Large)
                    TextButton(
                        text = "Try again",
                        icon = LobbyIcons.REFRESH,
                        onClick = {
                            PolyConnection.reconnect()
                            source.refresh()
                        },
                        modifier = Modifier,
                        style = ControlStyle.Primary,
                        enabled = true,
                        size = ControlSize.Large,
                    )
                }
            }
            else -> EmptyState("Connecting", Modifier.width(ConsentWidth).socialSurface(), state = LoadState.Loading)
        }
    }
}
