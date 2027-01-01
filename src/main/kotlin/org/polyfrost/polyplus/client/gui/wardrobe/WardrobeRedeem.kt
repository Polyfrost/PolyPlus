@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.wardrobe

import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.polyfrost.design.ui.a11y.A11y
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SurfaceKind
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.themedSurface
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.events.EventsRepository
import org.polyfrost.polyplus.client.gui.REFERRAL_CODE
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.events.CouponCode
import org.polyfrost.polyplus.client.gui.events.rewardTitle
import org.polyfrost.polyplus.client.gui.events.shortDate
import org.polyfrost.polyplus.client.network.http.GiftCodesApi
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.EventReward
import org.polyfrost.polyplus.client.network.http.responses.RewardType
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.toUserMessage
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.libs.ktor.client.plugins.ResponseException
import java.time.OffsetDateTime
import java.util.UUID

private const val MIN_CODE_LENGTH = 4
private const val MAX_CODE_LENGTH = 32
private const val MAX_FIELD_LENGTH = 64
private const val TOO_MANY_TRIES = "Too many tries. Wait a few minutes and try again."

@Composable
internal fun RedeemCodePanel(onClose: () -> Unit, modifier: Modifier, framed: Boolean = true) {
    val theme = PolyTheme.current
    var code by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var granted by remember { mutableStateOf<List<EventGrant>?>(null) }
    var referred by remember { mutableStateOf(false) }

    fun submit() {
        if (working) return
        val entered = code.trim()
        val problem = when {
            entered.isEmpty() -> "Enter a code first."
            isOwnCoupon(entered) -> "That's a discount code. Use it at checkout when you buy something."
            !looksLikeCode(entered) -> "Codes are 4 to 32 letters, numbers or dashes."
            else -> null
        }
        if (problem != null) {
            message = problem
            return
        }
        working = true
        message = null
        val account = ClientPlatform.localPlayerUuid()
        PolyPlusClient.SCOPE.launch {
            val result = redeemCode(entered, account)
            ClientPlatform.runOnMain {
                working = false
                result.fold(
                    onSuccess = {
                        granted = it
                        referred = it == null
                        code = ""
                        A11y.announce(if (it == null) "Referral code used" else "Code redeemed")
                    },
                    onFailure = { message = it.message },
                )
            }
        }
    }

    Column(
        modifier = modifier.then(if (framed) Modifier.themedSurface(SurfaceKind.Card, PolyTheme.shape(16.dp)).padding(16.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Redeem a code", Modifier.weight(1f), theme.textColor, theme.typography.heading)
            IconButton("close", "Close", onClose, style = IconButtonStyle.Framed, size = ControlSize.Compact, sound = null)
        }
        val rewards = granted
        if (referred) {
            Text("Referral code used", color = SocialSuccessText, style = theme.typography.body.copy(fontWeight = FontWeight.Medium))
            Text("You and your friend are now friends on OneClient.", color = theme.textColorSecondary, style = theme.typography.small)
            TextButton("Redeem another code", { referred = false }, style = ControlStyle.Secondary, fillWidth = true, sound = null)
        } else if (rewards != null) {
            Text("Code redeemed", color = SocialSuccessText, style = theme.typography.body.copy(fontWeight = FontWeight.Medium))
            ScrollContainer(modifier = Modifier.weight(1f, fill = false), scrollbar = false) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rewards.forEach { RedeemedReward(it) }
                }
            }
            TextButton("Redeem another code", { granted = null }, style = ControlStyle.Secondary, fillWidth = true, sound = null)
        } else {
            Text("Enter a gift code or a friend's referral code. Use discount codes at checkout.", color = theme.textColorSecondary, style = theme.typography.small)
            TextField(
                value = code,
                onValueChange = {
                    code = it
                    message = null
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Code",
                enabled = !working,
                invalid = message != null,
                size = ControlSize.Compact,
                label = "Gift or referral code",
                maxLength = MAX_FIELD_LENGTH,
                onSubmit = { submit() },
            )
            message?.let { Text(it, color = theme.textColorSecondary, style = theme.typography.small) }
            TextButton(
                if (working) "Redeeming..." else "Redeem",
                { submit() },
                style = ControlStyle.Primary,
                enabled = !working,
                fillWidth = true,
                sound = null,
            )
        }
    }
}

@Composable
private fun RedeemedReward(grant: EventGrant) {
    val theme = PolyTheme.current
    val titleStyle = theme.typography.body.copy(fontWeight = FontWeight.Medium)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (grant.type) {
            RewardType.Cosmetic -> {
                val id = grant.cosmeticIds.firstOrNull() ?: grant.emoteIds.firstOrNull()
                Text(id?.let { rewardTitle(EventReward(RewardType.Cosmetic, cosmeticId = it)) } ?: "Cosmetic", color = theme.textColor, style = titleStyle)
                Text("It's in your wardrobe now.", color = theme.textColorSecondary, style = theme.typography.small)
            }

            RewardType.Coupon -> {
                Text("Coupon", color = theme.textColor, style = titleStyle)
                grant.code?.let { CouponCode(it) }
                val expiry = grant.expiresAt?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
                Text(
                    if (expiry != null) "Use it at checkout before ${shortDate(expiry)}." else "Use it at checkout. It doesn't expire.",
                    color = theme.textColorSecondary,
                    style = theme.typography.small,
                )
            }

            RewardType.External -> {
                Text(grant.name ?: "Special reward", color = theme.textColor, style = titleStyle)
                Text(grant.message ?: "We'll get this one to you outside the game.", color = theme.textColorSecondary, style = theme.typography.small)
            }

            RewardType.Unknown -> Text("Update PolyPlus to see what you got.", color = theme.textColorSecondary, style = theme.typography.small)
        }
    }
}

private fun looksLikeCode(code: String): Boolean =
    code.length in MIN_CODE_LENGTH..MAX_CODE_LENGTH && code.all { (it in 'a'..'z') || (it in 'A'..'Z') || (it in '0'..'9') || it == '-' }

private fun isOwnCoupon(code: String): Boolean = EventsRepository.events.any { event ->
    event.slots.any { it.granted?.type == RewardType.Coupon && it.granted.code.equals(code, ignoreCase = true) }
}

private fun Throwable.status(): Int? = (this as? ResponseException)?.response?.status?.value

/** What a gift code granted, or null when [code] was a referral code. A failure's message is ready to show. */
private suspend fun redeemCode(code: String, account: UUID): Result<List<EventGrant>?> {
    fun failed(message: String) = Result.failure<List<EventGrant>?>(IllegalStateException(message))

    // Referral first: an unknown gift code counts towards a lockout shared by everyone on the same address.
    val referral = code.uppercase().takeIf(REFERRAL_CODE::matches)?.let { SocialApi.redeemReferral(it) }
    if (referral?.isSuccess == true) {
        FriendsRepository.refreshAll()
        return Result.success(null)
    }
    val referralError = referral?.exceptionOrNull()
    // A conflict means the code does belong to a player.
    if (referralError?.status() == 409) return failed(referralFailure(referralError))
    if (ClientPlatform.localPlayerUuid() != account) return failed("You switched accounts. Try the code again.")

    return GiftCodesApi.redeem(code).fold(
        onSuccess = { grants ->
            if (grants.any { it.cosmeticIds.isNotEmpty() || it.emoteIds.isNotEmpty() }) PolyPlusClient.refreshCosmetics()
            Result.success(grants)
        },
        onFailure = {
            val isReferral = it.status() == 404 && referralError != null && referralError.status() != 404
            failed(if (isReferral) "${referralFailure(referralError)} Use discount codes at checkout." else redeemFailure(it))
        },
    )
}

private fun referralFailure(error: Throwable): String = when (error.status()) {
    // The server checks this before the code, so it may be a mistyped gift code.
    403 -> "That isn't a gift code. If it's a referral code, you can only use one in the first few days after you join."

    429 -> TOO_MANY_TRIES

    else -> error.toUserMessage("Couldn't use that referral code. Try again later.")
}

private fun redeemFailure(error: Throwable): String = when (error.status()) {
    400 -> "This code isn't active yet. Try again later."
    404 -> "That isn't a gift or referral code. Check it for typos, or use it at checkout if it's a discount code."
    409 -> "You've already redeemed this code."
    410 -> "This code has expired or run out."
    429 -> TOO_MANY_TRIES
    else -> wardrobeFailure(error, "redeem that code")
}
