@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.wardrobe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.SurfaceKind
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.themedSurface
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment
import org.polyfrost.polyplus.client.cosmetics.colors.ColourSaves
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.preview.PlayerPreview
import org.polyfrost.polyplus.client.gui.preview.PlayerPreviewSource
import org.polyfrost.polyplus.client.gui.preview.PreviewEmote
import org.polyfrost.polyplus.client.gui.preview.PreviewEmotes
import org.polyfrost.polyplus.client.gui.preview.PreviewRotation
import org.polyfrost.polyplus.client.network.http.responses.BundleInfo
import org.polyfrost.polyplus.client.social.DiscordLink
import org.polyfrost.polyplus.client.network.http.responses.CosmeticStoreInfo
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType

@Composable
internal fun PriceLabel(basePrice: Float?, finalPrice: Float?, discounted: Boolean) {
    val theme = PolyTheme.current
    when {
        finalPrice == null -> Text("—", color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.body)
        finalPrice <= 0f -> Text("FREE", color = SocialSuccessText, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium))
        discounted && basePrice != null -> {
            Text(money(basePrice), color = SocialDangerText, style = PolyTheme.current.typography.body.copy(fontSize = 10.sp, textDecoration = TextDecoration.LineThrough))
            Spacer(Modifier.width(4.dp))
            Text(money(finalPrice), color = SocialSuccessText, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium))
        }
        else -> Text(money(finalPrice), color = PolyTheme.current.textColor, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium))
    }
}

@Composable
internal fun PriceLabel(info: CosmeticStoreInfo) {
    if (info.unlockedByDiscord) {
        Text("FREE WITH DISCORD", color = SocialSuccessText, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium))
    } else {
        PriceLabel(info.basePrice, info.finalPrice, info.discounted)
    }
}

/** Where an unowned Discord-unlocked cosmetic stands in the link flow. */
internal enum class DiscordUnlock { Offline, Checking, Unlocking, Waiting, Ready }

@Composable
internal fun discordUnlock(): DiscordUnlock {
    val state by DiscordLink.state.collectAsState()
    val online = DiscordLink.available()
    // Every Discord-unlock card calls this, so only the first one loads; explicit refreshes elsewhere stay uncached.
    LaunchedEffect(online) { if (online && !DiscordLink.state.value.loaded) DiscordLink.refresh() }
    return when {
        !online -> DiscordUnlock.Offline
        !state.loaded -> DiscordUnlock.Checking
        state.link != null -> DiscordUnlock.Unlocking
        state.waiting -> DiscordUnlock.Waiting
        else -> DiscordUnlock.Ready
    }
}

internal fun DiscordUnlock.act() = when (this) {
    DiscordUnlock.Waiting -> DiscordLink.cancelLink()
    DiscordUnlock.Ready -> DiscordLink.startLink()
    else -> Unit
}

/** Shown instead of the buy buttons for a cosmetic that linking Discord unlocks. */
@Composable
internal fun LinkDiscordToUnlock(size: ControlSize) {
    val step = discordUnlock()
    val hint = when (step) {
        DiscordUnlock.Offline -> "Turn on online services to link Discord."
        DiscordUnlock.Checking -> "Checking Discord link..."
        DiscordUnlock.Unlocking -> "Unlocking..."
        else -> null
    }
    when {
        hint != null -> Text(hint, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
        step == DiscordUnlock.Waiting -> TextButton("Cancel linking", step::act, size = size, sound = null)
        else -> TextButton("Link Discord to unlock", step::act, style = ControlStyle.Primary, size = size, sound = null)
    }
}

@Composable
internal fun PriceLabel(entry: CartEntry) = PriceLabel(entry.basePrice, entry.finalPrice, entry.discounted)

@Composable
private fun CartPanel(
    items: List<CartEntry>,
    status: String?,
    modifier: Modifier,
    onRemove: (String) -> Unit,
    onCheckout: () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (items.isEmpty()) {
            EmptyState("Your cart is empty.", Modifier.fillMaxSize())
            return@Column
        }
        val list = rememberLazyListState()
        ScrollContainer(list, Modifier.weight(1f), scrollbar = false) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = list,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.key }) { item ->
                    CartRow(item = item, onRemove = { onRemove(item.key) })
                }
            }
        }

        val subtotal = items.sumOf { (it.basePrice ?: it.finalPrice ?: 0f).toDouble() }.toFloat()
        val total = items.sumOf { (it.finalPrice ?: it.basePrice ?: 0f).toDouble() }.toFloat()
        val discount = (subtotal - total).coerceAtLeast(0f)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RowTotals("Subtotal", money(subtotal), PolyTheme.current.textColor)
            if (discount > 0f) {
                RowTotals("Discounts", "-${money(discount)}", SocialSuccessText)
            }
            RowTotals("Total", if (total <= 0f) "FREE" else money(total), PolyTheme.current.textColor, large = true)
        }
        if (status != null) {
            Text(status, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        TextButton(
            text = "Checkout ${items.size} item${if (items.size == 1) "" else "s"}",
            icon = "assets/polyplus/ico/shopping-cart/0.svg",
            onClick = onCheckout,
            modifier = Modifier.fillMaxWidth(),
            style = ControlStyle.Primary,
            size = ControlSize.Large,
        )
    }
}

@Composable
private fun CartRow(item: CartEntry, onRemove: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(81.dp)
            .themedSurface(SurfaceKind.Card, PolyTheme.shape(12.dp), glass = false),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CoverThumbnail(item.coverAssetId, Modifier.size(58.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, color = PolyTheme.current.textColor, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                item.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PriceLabel(item)
                    if (item.discounted) Text("SAVE ${item.discountRate}%", color = SocialSuccessText, style = PolyTheme.current.typography.small, maxLines = 1, softWrap = false)
                }
            }
        }
        IconButton(icon = "trash", contentDescription = "Remove", onClick = onRemove, modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp))
    }
}

@Composable
private fun RowTotals(label: String, value: String, color: Color, large: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = PolyTheme.current.textColor, style = PolyTheme.current.typography.body.copy(fontSize = if (large) 16.sp else 12.sp, fontWeight = if (large) FontWeight.Medium else FontWeight.Normal))
        Text(value, color = color, style = PolyTheme.current.typography.body.copy(fontSize = if (large) 18.sp else 12.sp, fontWeight = if (large) FontWeight.Medium else FontWeight.Normal))
    }
}

@Composable
internal fun StoreDetailPanel(
    info: CosmeticStoreInfo?,
    variant: CosmeticVariantUi?,
    status: String?,
    ownedIds: Set<Int>,
    inCart: Boolean,
    onSelectVariant: (Int) -> Unit,
    onAddToCart: (CosmeticStoreInfo, CosmeticVariantUi) -> Unit,
    onBuyNow: (CosmeticStoreInfo, CosmeticVariantUi) -> Unit,
    modifier: Modifier,
    rotation: PreviewRotation? = null,
    onResetRotation: () -> Unit = {},
) {
    val tryInfo = rememberTryInfo(variant?.pieces)
    val tryOn = rememberTryOn(variant?.id)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(330.dp)
                .themedSurface(SurfaceKind.Card, PolyTheme.shape(12.dp), glass = false),
        ) {
            if (info == null || variant == null) {
                EmptyState("Select a cosmetic to preview it.", Modifier.fillMaxSize())
            } else {
                val (source, _) = rememberCosmeticPreviewSource(variant.id, info.type)
                val emoteId = variant.id.takeIf { info.type == CosmeticType.Emote }
                EnsureEmoteLoaded(emoteId)
                val loading = remember(emoteId) { PlayerPreviewSource.Override(CosmeticEquipment(), emote = emoteId?.let { PreviewEmote(it, PreviewEmotes.nextPlay()) }) }
                val fades = info.type != CosmeticType.Boots
                PlayerPreview(
                    Modifier.align(Alignment.Center).fillMaxWidth().height(330.dp),
                    source = source ?: loading,
                    autoSpin = false,
                    bottomFadeFraction = if (fades) STORE_PREVIEW_FADE_FRACTION else 0f,
                    verticalAnchor = when (info.type) {
                        CosmeticType.Hat -> 0.70f
                        CosmeticType.Boots -> 0.44f
                        else -> 0.56f
                    },
                    initialYaw = FRONT_YAW_DEG,
                    previewKey = "store-detail-${variant.id}",
                    live = true,
                    rotation = rotation,
                    tryOn = tryOn,
                )
                OwnershipBadge(variant.id in ownedIds, info.createdAt, Modifier.padding(12.dp))
                ResetRotationButton(rotation, onResetRotation)
                TryOnBar(tryInfo, tryOn, Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .themedSurface(SurfaceKind.Card, PolyTheme.shape(12.dp), glass = false),
        ) {
            if (info == null || variant == null) {
                EmptyState("Browse the store to buy individual cosmetics.", Modifier.fillMaxSize())
            } else {
                val variants = info.uiVariants()
                Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val scroll = rememberScrollState()
                    ScrollContainer(scroll, Modifier.weight(1f, fill = false), scrollbar = false) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(info.type.displayName, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
                            Text(info.name, color = PolyTheme.current.textColor, style = PolyTheme.current.typography.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                            Row(verticalAlignment = Alignment.CenterVertically) { PriceLabel(info) }
                            if (variants.size > 1) {
                                VariantPicker(
                                    variants = variants,
                                    selectedVariantId = variant.id,
                                    onSelect = onSelectVariant,
                                    ownedVariantIds = ownedIds,
                                )
                            }
                            StoreColours(variant, variant.id in ownedIds)
                            TryOnLines(tryInfo)
                            if (info.tags.all.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (tag in info.tags.all.take(4)) {
                                        Badge(tag.replaceFirstChar { it.uppercase() })
                                    }
                                }
                            }
                            info.description?.takeIf { it.isNotBlank() }?.let {
                                Text(it, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
                            }
                        }
                    }
                    if (status != null) {
                        Text(status, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
                    }
                    if (variant.id in ownedIds) {
                        Text(
                            "You already own this cosmetic.",
                            color = PolyTheme.current.textColorSecondary,
                            style = PolyTheme.current.typography.small,
                        )
                    } else if (info.unlockedByDiscord) {
                        LinkDiscordToUnlock(ControlSize.Regular)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                if (inCart) "In cart" else "Add to cart",
                                "assets/polyplus/ico/shopping-cart/0.svg",
                                { if (!inCart) onAddToCart(info, variant) },
                                sound = null,
                            )
                            TextButton(
                                "Buy now",
                                "assets/polyplus/ico/shopping-bag.svg",
                                { onBuyNow(info, variant) },
                                style = ControlStyle.Primary,
                                sound = null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StoreColours(variant: CosmeticVariantUi, owned: Boolean) {
    val colours = rememberCustomColours(variant.pieces, owned = true) ?: return
    val theme = PolyTheme.current
    val message = ColourSaves.noteFor(colours.ids)
    if (!colours.editing) {
        message?.let { Text(it, color = theme.textColorSecondary, style = theme.typography.small) }
        TextButton(
            if (colours.saving) "Saving..." else "Try your own colors",
            onClick = {
                ColourSaves.note(colours.ids, null)
                colours.open()
            },
            size = ControlSize.Compact,
            sound = null,
            enabled = !colours.saving,
        )
        return
    }
    val ready = colours.ready
    LaunchedEffect(ready) { colours.refreshDraft() }
    Column(
        modifier = Modifier.fillMaxWidth()
            .themedSurface(SurfaceKind.Field, PolyTheme.shape(12.dp), glass = false)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Your colors", color = theme.textColorSecondary, style = theme.typography.small)
        SlotList(colours)
        if (!owned) Text("Buy it to keep your colors.", color = theme.textColorSecondary, style = theme.typography.small)
        message?.let { Text(it, color = theme.textColorSecondary, style = theme.typography.small) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (owned) SaveColoursButton(colours, ready) {}
            TextButton(text = "Close", onClick = { colours.close() }, size = ControlSize.Compact, sound = null)
            TextButton(text = "Start over", onClick = { colours.resetDraft() }, size = ControlSize.Compact, sound = null, enabled = !colours.saving)
        }
    }
}

internal fun money(amount: Float, currency: String? = null): String {
    val formatted = String.format(Locale.ROOT, "%.2f", amount)
    return if (currency == null || currency.equals("usd", ignoreCase = true)) "$$formatted" else "$formatted ${currency.uppercase()}"
}

@Composable
internal fun WardrobeCartPane(
    cart: List<CartEntry>,
    status: String?,
    onClose: () -> Unit,
    onRemove: (String) -> Unit,
    onCheckout: () -> Unit,
    framed: Boolean = true,
) {
    Column(
        modifier = Modifier.fillMaxSize().then(if (framed) Modifier.themedSurface(SurfaceKind.Card, PolyTheme.shape(16.dp)) else Modifier).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cart", Modifier.weight(1f), PolyTheme.current.textColor, PolyTheme.current.typography.title)
            IconButton(icon = "close", contentDescription = "Close", onClick = onClose)
        }
        CartPanel(items = cart, status = status, modifier = Modifier.weight(1f).fillMaxWidth(), onRemove = onRemove, onCheckout = onCheckout)
    }
}

@Composable
internal fun BundleDetailPanel(bundle: BundleInfo, status: String?, onBuy: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.themedSurface(SurfaceKind.Card, PolyTheme.shape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CoverThumbnail(bundle.assetId, Modifier.fillMaxWidth().height(200.dp))
        Text("Bundle", color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
        Text(bundle.name, color = PolyTheme.current.textColor, style = PolyTheme.current.typography.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
        Row(verticalAlignment = Alignment.CenterVertically) { PriceLabel(bundle.basePrice, bundle.finalPrice, bundle.discounted) }
        bundle.description?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
        }
        Spacer(Modifier.weight(1f))
        if (status != null) {
            Text(status, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
        }
        TextButton("Buy now", "assets/polyplus/ico/shopping-bag.svg", onBuy, style = ControlStyle.Primary, sound = null)
    }
}
