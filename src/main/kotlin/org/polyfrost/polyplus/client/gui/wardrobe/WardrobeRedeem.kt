@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.wardrobe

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
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.A11y
import org.polyfrost.oneconfig.api.ui.v1.components.ControlSize
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.oneconfig.api.ui.v1.components.IconButton
import org.polyfrost.oneconfig.api.ui.v1.components.IconButtonStyle
import org.polyfrost.oneconfig.api.ui.v1.components.ScrollContainer
import org.polyfrost.oneconfig.api.ui.v1.components.SurfaceKind
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.TextField
import org.polyfrost.oneconfig.api.ui.v1.components.themedSurface
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.events.CouponCode
import org.polyfrost.polyplus.client.gui.events.rewardTitle
import org.polyfrost.polyplus.client.gui.events.shortDate
import org.polyfrost.polyplus.client.network.http.GiftCodesApi
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.EventReward
import org.polyfrost.polyplus.client.network.http.responses.RewardType
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.libs.ktor.client.plugins.ResponseException
import java.time.OffsetDateTime

private const val MIN_CODE_LENGTH = 4
private const val MAX_CODE_LENGTH = 32
private const val MAX_FIELD_LENGTH = 64

@Composable
internal fun RedeemCodePanel(onClose: () -> Unit, modifier: Modifier, framed: Boolean = true) {
    val theme = OneConfigTheme.current
    var code by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var granted by remember { mutableStateOf<List<EventGrant>?>(null) }

    fun submit() {
        if (working) return
        val entered = code.trim()
        val problem = when {
            entered.isEmpty() -> "Enter a code first."
            !looksLikeCode(entered) -> "Codes are 4 to 32 letters, numbers or dashes."
            else -> null
        }
        if (problem != null) {
            message = problem
            return
        }
        working = true
        message = null
        PolyPlusClient.SCOPE.launch {
            val result = GiftCodesApi.redeem(entered)
            if (result.getOrNull()?.any { it.cosmeticIds.isNotEmpty() || it.emoteIds.isNotEmpty() } == true) {
                PolyPlusClient.refreshCosmetics()
            }
            ClientPlatform.runOnMain {
                working = false
                result.fold(
                    onSuccess = {
                        granted = it
                        code = ""
                        A11y.announce("Code redeemed")
                    },
                    onFailure = { message = redeemFailure(it) },
                )
            }
        }
    }

    Column(
        modifier = modifier.then(if (framed) Modifier.themedSurface(SurfaceKind.Card, OneConfigTheme.shape(16.dp)).padding(16.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Redeem a code", Modifier.weight(1f), theme.textColor, theme.typography.heading)
            IconButton("close", "Close", onClose, style = IconButtonStyle.Framed, size = ControlSize.Compact, sound = null)
        }
        val rewards = granted
        if (rewards != null) {
            Text("Code redeemed", color = SocialSuccessText, style = theme.typography.body.copy(fontWeight = FontWeight.Medium))
            ScrollContainer(modifier = Modifier.weight(1f, fill = false), scrollbar = false) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rewards.forEach { RedeemedReward(it) }
                }
            }
            TextButton("Redeem another code", { granted = null }, style = ControlStyle.Secondary, fillWidth = true, sound = null)
        } else {
            Text("Enter a gift code to add its rewards to your account.", color = theme.textColorSecondary, style = theme.typography.small)
            TextField(
                value = code,
                onValueChange = {
                    code = it
                    message = null
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Gift code",
                enabled = !working,
                invalid = message != null,
                size = ControlSize.Compact,
                label = "Gift code",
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
    val theme = OneConfigTheme.current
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

private fun redeemFailure(error: Throwable): String = when ((error as? ResponseException)?.response?.status?.value) {
    400 -> "This code isn't active yet. Try again later."
    404 -> "That code doesn't exist. Check it for typos."
    409 -> "You've already redeemed this code."
    410 -> "This code has expired or run out."
    429 -> "Too many tries. Wait a few minutes and try again."
    else -> wardrobeFailure(error, "redeem that code")
}
