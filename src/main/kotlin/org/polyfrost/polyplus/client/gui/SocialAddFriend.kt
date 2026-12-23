@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogButtonLayout
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.events.CouponCode
import org.polyfrost.polyplus.client.gui.events.rememberNow
import org.polyfrost.polyplus.client.gui.events.span
import org.polyfrost.polyplus.client.network.http.PlayersApi
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.ReferralInfo
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.SocialErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.OffsetDateTime

@Composable
internal fun AddFriendDialog(onDismiss: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var referral by remember { mutableStateOf<ReferralInfo?>(null) }
    var missedCode by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        referral = withContext(Dispatchers.IO) { SocialApi.referral() }.getOrNull()
    }

    fun submit() {
        val name = username.trim()
        if (name.isEmpty() || sending) return
        sending = true
        error = null
        missedCode = null
        scope.launch {
            val id = withContext(Dispatchers.IO) { PlayersApi.lookupByUsername(name) }
                .getOrElse {
                    error = "Couldn't look up that player"
                    sending = false
                    return@launch
                }
            if (id == null) {
                if (looksLikeReferralCode(name)) missedCode = name else error = "No player found with that username"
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
                    SocialErrors.emit("Couldn't send friend request", it)
                    sending = false
                }
        }
    }

    ModalDialog(
        onDismiss = onDismiss,
        width = 400.dp,
        title = { DialogTitle("Add friend") },
        buttonLayout = DialogButtonLayout.Fill,
        buttons = {
            TextButton(text = "Cancel", icon = SOCIAL_ASSETS + "x-close.svg", onClick = onDismiss, modifier = Modifier.weight(1f), size = ControlSize.Large)
            TextButton(
                text = if (sending) "Sending…" else "Send request",
                icon = SOCIAL_ASSETS + "user-plus-01.svg",
                onClick = { submit() },
                modifier = Modifier.weight(1f),
                style = ControlStyle.Primary,
                enabled = username.isNotBlank() && !sending,
                size = ControlSize.Large,
            )
        },
    ) {
        Text("Enter a username to send a friend request", color = SocialTextSecondary, style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal))
        TextField(
            value = username,
            onValueChange = { username = it; error = null },
            size = ControlSize.Large,
            placeholder = "Username",
            leadingIcon = SOCIAL_ASSETS + "search-lg.svg",
            maxLength = 16,
            fontSize = 14.sp,
            onSubmit = { submit() },
        )
        val shownError = error ?: missedCode?.takeIf { it == username.trim() }?.let { referralCodeError(referral) }
        shownError?.let { Text(it, color = SocialDangerText, style = PolyTheme.current.typography.small) }
        referral?.let { ReferralSection(it, onDismiss) }
    }
}

@Composable
private fun ReferralSection(referral: ReferralInfo, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var redeeming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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
    val now = rememberNow(1_000L)
    if (referral.canRedeem(now)) {
        Text("Got a friend's referral code? Enter it here", color = SocialTextSecondary, style = label)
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
        referral.redeemUntil()?.let {
            Text("You have ${span(now, it)} left to use one.", color = SocialTextSecondary, style = PolyTheme.current.typography.small)
        }
    }
    Text("Your referral code", color = SocialTextSecondary, style = label)
    CouponCode(referral.code)
    Text(
        "Give this to a friend who is new to OneClient. They enter it here or under Redeem code in the Marketplace, in the first few days after they join.",
        color = SocialTextSecondary,
        style = PolyTheme.current.typography.small,
    )
    if (!referral.canRedeem(now)) {
        Text(
            if (referral.referredBy != null) "You already used a friend's referral code."
            else "You can only use a friend's referral code in the first few days after you join.",
            color = SocialTextSecondary,
            style = PolyTheme.current.typography.small,
        )
    }
}

internal val REFERRAL_CODE = Regex("[A-HJ-NP-Z2-9]{8}")

/** Lowercase needs a digit too, as plain eight letter words are more likely usernames. */
internal fun looksLikeReferralCode(name: String): Boolean =
    REFERRAL_CODE.matches(name) || (name.any(Char::isDigit) && REFERRAL_CODE.matches(name.uppercase()))

private fun referralCodeError(referral: ReferralInfo?): String = when {
    referral == null -> "No player found. That looks like a referral code, not a username"
    referral.canRedeem() -> "No player found. That looks like a referral code: enter it in the referral code field below"
    referral.referredBy != null -> "No player found. That looks like a referral code, but you already used one"
    else -> "No player found. That looks like a referral code, but you can only use one in the first few days after you join"
}

private fun ReferralInfo.redeemUntil(): Instant? =
    redeemableUntil?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }

internal fun ReferralInfo.canRedeem(now: Instant = Instant.now()): Boolean =
    referredBy == null && redeemUntil()?.isAfter(now) == true
