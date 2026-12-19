@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.events

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.minecraft.client.Minecraft
//? if = 1.8.9 {
/*import net.minecraft.client.gui.screens.Screen
*///?}
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticStore
import org.polyfrost.polyplus.client.gui.SocialNotices
import org.polyfrost.polyplus.client.gui.rememberRemoteImage
import org.polyfrost.polyplus.client.gui.wardrobe.CosmeticThumbnail
import org.polyfrost.polyplus.client.gui.wardrobe.rememberCosmeticPreviewSource
import org.polyfrost.polyplus.client.network.http.responses.CosmeticStoreView
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.EventReward
import org.polyfrost.polyplus.client.network.http.responses.RewardType
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap

internal const val LOCK_ICON = "lock"
internal const val TICK_ICON = "tick"
internal const val TASK_ICON = "clipboard"
private const val STAR_ICON = "star"
private const val COPY_ICON = "copy"

private object RewardViews {
    private val views = ConcurrentHashMap<Int, CosmeticStoreView>()

    fun cached(id: Int): CosmeticStoreView? = views[id]

    suspend fun get(id: Int): CosmeticStoreView? = views[id] ?: withContext(Dispatchers.IO) {
        CosmeticStore.view(id).getOrNull()?.also { views[id] = it }
    }
}

@Composable
private fun rememberCosmeticView(id: Int): CosmeticStoreView? = key(id) {
    produceState(RewardViews.cached(id)) { if (value == null) value = RewardViews.get(id) }.value
}

@Composable
internal fun rewardTitle(reward: EventReward): String = when (reward.type) {
    RewardType.Cosmetic -> reward.cosmeticId?.let { id -> rememberCosmeticView(id)?.name ?: CosmeticCatalog.getDefinition(id)?.groupName } ?: "Cosmetic"
    RewardType.Coupon -> reward.name ?: reward.discountText()?.let { "${it.replaceFirstChar(Char::uppercaseChar)} coupon" } ?: "Coupon"
    RewardType.External -> reward.name ?: "Special reward"
    RewardType.Unknown -> "Reward"
}

@Composable
internal fun RewardArt(reward: EventReward?, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        when (reward?.type) {
            null, RewardType.Unknown -> Icon(LOCK_ICON, null, Modifier.size(20.dp), PolyTheme.current.mutedText)
            RewardType.Cosmetic -> reward.cosmeticId?.let { CosmeticArt(it, Modifier.fillMaxSize()) }
            RewardType.Coupon -> CouponArt(reward)
            RewardType.External -> ExternalArt(reward.previewUrl, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun CosmeticArt(id: Int, modifier: Modifier) {
    val view = rememberCosmeticView(id)
    val type = view?.type ?: CosmeticCatalog.getDefinition(id)?.type ?: CosmeticType.Unknown
    val (source, tick) = rememberCosmeticPreviewSource(id, type)
    CosmeticThumbnail(source, type, "event-$id-$tick", modifier, checker = false, coverAssetId = view?.coverAssetId, emoteId = id)
}

@Composable
private fun CouponArt(reward: EventReward) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            (reward.discountText() ?: "Discount").replaceFirstChar(Char::uppercaseChar),
            style = PolyTheme.current.typography.title.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Text("Marketplace coupon", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1)
    }
}

@Composable
private fun ExternalArt(url: String?, modifier: Modifier) {
    val image = rememberRemoteImage(url)
    if (image == null) {
        Box(modifier, contentAlignment = Alignment.Center) { Icon(STAR_ICON, null, Modifier.size(20.dp), PolyTheme.current.mutedText) }
        return
    }
    Image(image, null, modifier.padding(12.dp).clip(PolyTheme.shape(6.dp)), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
}

@Composable
internal fun RewardBlurb(reward: EventReward, modifier: Modifier = Modifier) {
    val text = when (reward.type) {
        RewardType.Cosmetic -> "Yours to keep. It goes straight to your wardrobe."

        RewardType.Coupon -> listOfNotNull(
            "A one-time code for the Marketplace.",
            reward.validDays?.let { "It works for ${plural(it.toLong(), "day")} after you claim it." },
        ).joinToString(" ")

        RewardType.External -> reward.message ?: "We'll get this one to you outside the game."

        RewardType.Unknown -> "Update PolyPlus to see this reward."
    }
    Text(text, modifier, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
}

@Composable
internal fun GrantDetails(grant: EventGrant, onWardrobe: () -> Unit, onMarketplace: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (grant.type) {
            RewardType.Cosmetic -> {
                Text("It's in your wardrobe now.", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
                TextButton("Open wardrobe", onWardrobe, Modifier.fillMaxWidth(), style = ControlStyle.Secondary, size = ControlSize.Large, fillWidth = true)
            }

            RewardType.Coupon -> {
                grant.code?.let { CouponCode(it) }
                val expiry = grant.expiresAt?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
                Text(
                    if (expiry != null) "Use it at checkout before ${shortDate(expiry)}." else "Use it at checkout. It doesn't expire.",
                    color = PolyTheme.current.mutedText,
                    style = PolyTheme.current.typography.small,
                )
                TextButton("Open Marketplace", onMarketplace, Modifier.fillMaxWidth(), style = ControlStyle.Secondary, size = ControlSize.Large, fillWidth = true)
            }

            RewardType.External -> Text(grant.message ?: "We'll get this one to you outside the game.", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)

            RewardType.Unknown -> Text("Claimed. Update PolyPlus to see what you got.", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
        }
    }
}

@Composable
internal fun CouponCode(code: String) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PolyTheme.current.componentBackground)
            .border(1.dp, PolyTheme.current.borderColor, shape)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(code, Modifier.weight(1f), style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        IconButton(COPY_ICON, "Copy code", { copyCode(code) }, Modifier.size(30.dp))
    }
}

internal fun copyCode(text: String) {
    val _ = runCatching {
        //? if > 1.8.9 {
        Minecraft.getInstance().keyboardHandler.setClipboard(text)
        //?} else {
        /*Screen.setClipboard(text)
        *///?}
    }
    ClientPlatform.runOnMain { SocialNotices.emit("Code copied") }
}
