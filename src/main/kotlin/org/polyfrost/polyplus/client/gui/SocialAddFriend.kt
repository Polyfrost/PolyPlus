@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.events.CouponCode
import org.polyfrost.polyplus.client.gui.lobbysocial.InlineNote
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButtonKind
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.gui.lobbysocial.shellText
import org.polyfrost.polyplus.client.network.http.PlayersApi
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.ReferralInfo
import org.polyfrost.polyplus.client.social.FriendLimits
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.SocialErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime

@Composable
internal fun AddFriendDialog(onDismiss: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun submit() {
        val name = username.trim()
        if (name.isEmpty() || sending || error != null) return
        sending = true
        scope.launch {
            val id = withContext(Dispatchers.IO) { PlayersApi.lookupByUsername(name) }
                .getOrElse {
                    error = "Couldn't look up that player. Check your connection, then try again."
                    sending = false
                    return@launch
                }
            if (id == null) {
                error = "No Minecraft player is called $name."
                sending = false
                return@launch
            }
            withContext(Dispatchers.IO) { SocialApi.sendRequest(id) }
                .onSuccess {
                    FriendsRepository.refreshAll()
                    SocialNotices.emit("Friend request sent to $name")
                    sending = false
                    onDismiss()
                }
                .onFailure {
                    if (FriendLimits.isClosed(it)) {
                        FriendsRepository.markClosedToRequests(id, true)
                        error = "$name isn't accepting friend requests."
                    } else {
                        error = FriendLimits.message(it, accepting = false, other = id) ?: "Couldn't send a friend request."
                    }
                    sending = false
                }
        }
    }

    val palette = shellPalette()
    ModalDialog(
        onDismiss = onDismiss,
        width = 460.dp,
        title = { DialogTitle("Add friend") },
        buttons = {
            ShellButton("Cancel", onDismiss)
            ShellButton(
                if (sending) "Sending…" else "Send request",
                ::submit,
                kind = ShellButtonKind.Primary,
                enabled = username.isNotBlank() && !sending && error == null,
            )
        },
    ) {
        Text("Enter their Minecraft name.", color = palette.sub, style = shellText(14.sp, 21.sp))
        val shape = PolyTheme.shape(8.dp)
        TextField(
            value = username,
            onValueChange = { username = it; error = null },
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.account)
                .border(1.dp, if (focused) palette.accent else palette.line, shape)
                .onFocusChanged { focused = it.hasFocus }
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .focusRequester(focus),
            placeholder = "Minecraft name",
            singleLine = true,
            maxLength = 16,
            framed = false,
            fontSize = 15.sp,
            onSubmit = { submit() },
        )
        error?.let { InlineNote("alert-circle", it) }
        ReferralSection(onDismiss)
    }
}

@Composable
private fun ReferralSection(onDismiss: () -> Unit) {
    var info by remember { mutableStateOf<ReferralInfo?>(null) }
    var code by remember { mutableStateOf("") }
    var redeeming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        info = withContext(Dispatchers.IO) { SocialApi.referral() }.getOrNull()
    }
    val referral = info ?: return

    fun redeem() {
        val entered = code.trim()
        if (entered.isEmpty() || redeeming) return
        redeeming = true
        scope.launch {
            withContext(Dispatchers.IO) { SocialApi.redeemReferral(entered) }
                .onSuccess {
                    FriendsRepository.refreshAll()
                    SocialNotices.emit("Referral code used")
                    onDismiss()
                }
                .onFailure { SocialErrors.emit("Couldn't use that referral code", it) }
            redeeming = false
        }
    }

    val label = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal)
    Text("Your referral code", color = SocialTextSecondary, style = label)
    CouponCode(referral.code)
    Text(
        "Give this to a friend who just got OneClient. They can enter it here for a few days after they first join.",
        color = SocialTextSecondary,
        style = PolyTheme.current.typography.small,
    )
    if (referral.canRedeem()) {
        Text("Got a friend's referral code?", color = SocialTextSecondary, style = label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = code,
                onValueChange = { code = it },
                modifier = Modifier.weight(1f),
                size = ControlSize.Large,
                placeholder = "Referral code",
                maxLength = 32,
                fontSize = 14.sp,
                onSubmit = { redeem() },
            )
            TextButton(
                text = if (redeeming) "Using…" else "Use",
                onClick = { redeem() },
                style = ControlStyle.Primary,
                enabled = code.isNotBlank() && !redeeming,
                size = ControlSize.Large,
            )
        }
    }
}

private fun ReferralInfo.canRedeem(): Boolean {
    if (referredBy != null) return false
    val until = redeemableUntil?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return false
    return OffsetDateTime.now().isBefore(until)
}
