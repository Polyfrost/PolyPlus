@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.wardrobe

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.minecraft.resources.Identifier
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
import org.polyfrost.oneconfig.api.ui.v1.components.Badge
import org.polyfrost.oneconfig.api.ui.v1.components.BadgeStyle
import org.polyfrost.oneconfig.api.ui.v1.components.BadgeTone
import org.polyfrost.oneconfig.api.ui.v1.components.ControlSize
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.oneconfig.api.ui.v1.components.DialogTitle
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.ModalDialog
import org.polyfrost.oneconfig.api.ui.v1.components.ScrollContainer
import org.polyfrost.oneconfig.api.ui.v1.components.SurfaceKind
import org.polyfrost.oneconfig.api.ui.v1.components.Switch
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.TooltipBox
import org.polyfrost.oneconfig.api.ui.v1.components.TooltipPlacement
import org.polyfrost.oneconfig.api.ui.v1.components.rememberGridReorderState
import org.polyfrost.oneconfig.api.ui.v1.components.reorderContainer
import org.polyfrost.oneconfig.api.ui.v1.components.reorderAutoScroll
import org.polyfrost.oneconfig.api.ui.v1.components.reorderOverlay
import org.polyfrost.oneconfig.api.ui.v1.components.reorderableItem
import org.polyfrost.oneconfig.api.ui.v1.components.themedSurface
import org.polyfrost.oneconfig.api.ui.v1.components.withItemMoved
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CapeResolver
import org.polyfrost.polyplus.client.cosmetics.MojangCape
import org.polyfrost.polyplus.client.cosmetics.MojangCapeService
import org.polyfrost.polyplus.client.cosmetics.MojangCapeState
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.client.cosmetics.capes.CapeOrder
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeSources
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTarget
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTier
import org.polyfrost.polyplus.client.gui.lobbyshell.CustomizeKit
import org.polyfrost.polyplus.client.network.http.responses.CosmeticGroupKey
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.capes.CosmeticaCapeSource
import org.polyfrost.polyplus.compat.capes.OtherCapeModsSource
import org.polyfrost.polyplus.compat.capes.WynntilsCapes

private const val WINNER_POLL_MS = 500L
private const val MOD_CAPE_POLL_MS = 1_000L
private const val LOBBY_CAPE_COLUMNS = 2
private val CAPE_CARD_MIN_WIDTH = 160.dp
private val CAPE_CARD_GAP = 12.dp
private val ORDER_LIST_MAX_HEIGHT = 320.dp
private const val POLYPLUS_CONSENT = "PolyPlus capes need online services."
internal const val MOJANG_REJOIN_NOTE = "Others see changes after you rejoin."
private const val WYNNTILS_NOTE = "Wynntils draws this on Wynncraft."
private const val OTHER_EMPTY = "No cape from your other cape mods."

internal fun capeEntries(
    polyPlus: List<WardrobeEntry>,
    polyPlusEmpty: String,
    polyPlusCape: String?,
    mojangState: MojangCapeState,
    matches: (String) -> Boolean,
    online: Boolean,
    otherCape: Boolean,
): List<WardrobeEntry> = buildList {
    add(WardrobeEntry.CapeSummary(polyPlusCape))
    for (provider in CapeOrder.available()) {
        val hasCape = when (provider) {
            CapeProvider.POLYPLUS -> polyPlusCape != null
            CapeProvider.MOJANG -> (mojangState as? MojangCapeState.Loaded)?.capes?.any { it.active } == true
            CapeProvider.COSMETICA -> !CosmeticaCapeSource.signedIn() || CosmeticaCapeSource.owned().any { it.equipped }
            CapeProvider.OTHER -> otherCape
            else -> true
        }
        add(WardrobeEntry.CapeGroup(provider, hasCape, online))
        when (provider) {
            CapeProvider.POLYPLUS -> when {
                !online -> add(WardrobeEntry.Note(CONSENT_NOTE_ID, POLYPLUS_CONSENT))
                polyPlus.isEmpty() -> add(WardrobeEntry.Note("polyplus", polyPlusEmpty))
                else -> addAll(polyPlus)
            }
            CapeProvider.MOJANG -> when (mojangState) {
                MojangCapeState.Idle, MojangCapeState.Loading ->
                    add(WardrobeEntry.Note("minecraft", "Loading your Minecraft capes..."))
                is MojangCapeState.Unavailable -> add(WardrobeEntry.Note("minecraft", mojangState.reason))
                is MojangCapeState.Loaded -> {
                    val capes = mojangState.capes.filter { matches(it.name) }
                    when {
                        mojangState.capes.isEmpty() -> add(WardrobeEntry.Note("minecraft", "You don't own any Minecraft capes."))
                        capes.isEmpty() -> add(WardrobeEntry.Note("minecraft", "No Minecraft capes match your search."))
                        else -> capes.mapTo(this) { WardrobeEntry.Mojang(it) }
                    }
                }
            }
            CapeProvider.COSMETICA -> if (CosmeticaCapeSource.signedIn()) addCosmeticaCapes(matches) else add(WardrobeEntry.ModCape(provider))
            CapeProvider.OTHER -> add(if (otherCape) WardrobeEntry.ModCape(provider) else WardrobeEntry.Note("other", OTHER_EMPTY))
            else -> add(WardrobeEntry.ModCape(provider))
        }
    }
}

private fun MutableList<WardrobeEntry>.addCosmeticaCapes(matches: (String) -> Boolean) {
    CosmeticaCapeSource.refreshIfStale()
    val owned = CosmeticaCapeSource.owned()
    val capes = owned.filter { matches(it.name) }
    when {
        capes.isNotEmpty() -> capes.mapTo(this) { WardrobeEntry.SourceCape(it) }
        CosmeticaCapeSource.failed -> add(WardrobeEntry.Note("cosmetica", "Couldn't load your Cosmetica capes. Try again later."))
        !CosmeticaCapeSource.loaded() || CosmeticaCapeSource.loading -> add(WardrobeEntry.Note("cosmetica", "Loading your Cosmetica capes..."))
        owned.isEmpty() -> add(WardrobeEntry.Note("cosmetica", "None of your Cosmetica outfits has a cape yet."))
        else -> add(WardrobeEntry.Note("cosmetica", "No Cosmetica capes match your search."))
    }
}

@Composable
internal fun CapesPage(
    items: List<CosmeticUiItem>,
    online: Boolean,
    selection: WardrobeSelection?,
    variantPicks: Map<CosmeticGroupKey, Int>,
    status: String?,
    modifier: Modifier,
    onConsent: () -> Unit,
    onEquip: (CosmeticUiItem) -> Unit,
    onSelectItem: (CosmeticUiItem) -> Unit,
    onSelectVariant: (CosmeticGroupKey, Int) -> Unit,
    onSelectMojang: (MojangCape) -> Unit,
    onStatus: (String) -> Unit,
) {
    val mojangState = MojangCapeService.state
    val revision = CapeOrder.revision
    val otherCape = rememberLocalModCape(CapeProvider.OTHER) != null
    val entries = remember(items, mojangState, revision, online, otherCape) {
        val owned = items.filter { it.type == CosmeticType.Cape && it.owned }
        capeEntries(
            polyPlus = owned.map { WardrobeEntry.Owned(it) },
            polyPlusEmpty = "You don't own any PolyPlus capes yet.",
            polyPlusCape = owned.firstOrNull { it.equipped }?.let { capeName(it) },
            mojangState = mojangState,
            matches = { true },
            online = online,
            otherCape = otherCape,
        )
    }
    BoxWithConstraints(modifier) {
        val columns = ((maxWidth - CustomizeKit.Inset + CAPE_CARD_GAP) / (CAPE_CARD_MIN_WIDTH + CAPE_CARD_GAP)).toInt()
            .coerceAtLeast(LOBBY_CAPE_COLUMNS)
        Column(Modifier.fillMaxSize()) {
            WardrobeGrid(
                entries = entries,
                state = rememberLazyGridState(),
                ownedIds = emptySet(),
                cartKeys = emptySet(),
                selection = selection,
                variantPicks = variantPicks,
                storeVariantPicks = emptyMap(),
                mojangBusy = MojangCapeService.busy,
                modifier = Modifier.fillMaxWidth().weight(1f),
                coverFor = { null },
                onOwned = onEquip,
                onClickOwned = onSelectItem,
                onPreviewOwned = onSelectItem,
                onSelectVariant = onSelectVariant,
                onShop = {},
                onPickStoreVariant = { _, _ -> },
                onAddToCart = { _, _ -> },
                onBuyNow = { _, _ -> },
                onMojang = { cape ->
                    onSelectMojang(cape)
                    toggleMojangCape(cape, onStatus)
                },
                onPreviewMojang = onSelectMojang,
                onBundle = {},
                onBuyBundle = {},
                onLibraryAction = {},
                onSelectOutfit = {},
                onSelectSkin = {},
                onStatus = onStatus,
                columns = columns,
                onConsent = onConsent,
                scrollbarGutter = CustomizeKit.Inset,
            )
            if (status != null) {
                Box(Modifier.fillMaxWidth().padding(end = CustomizeKit.Inset).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Badge(status, overImage = true)
                }
            }
        }
    }
}

@Composable
internal fun rememberLocalCapeWinner(): CapeProvider? {
    val revision = CapeOrder.revision
    val winner by produceState(CapeResolver.localShowing(), revision) {
        while (true) {
            value = CapeResolver.localShowing()
            delay(WINNER_POLL_MS)
        }
    }
    return winner
}

@Composable
internal fun rememberModCapeName(provider: CapeProvider): String {
    val name by produceState(modCapeName(provider), provider) {
        while (true) {
            value = modCapeName(provider)
            delay(MOD_CAPE_POLL_MS)
        }
    }
    return name
}

@Composable
internal fun rememberLocalModCape(provider: CapeProvider): Identifier? {
    val texture by produceState(localModCape(provider), provider) {
        while (true) {
            value = localModCape(provider)
            delay(MOD_CAPE_POLL_MS)
        }
    }
    return texture
}

private fun localModCape(provider: CapeProvider): Identifier? {
    val source = CapeSources.of(provider)?.takeIf { it.available() } ?: return null
    if (provider == CapeProvider.WYNNTILS) return WynntilsCapes.localCape()
    return runCatching {
        val target = CapeTarget().apply {
            id = ClientPlatform.localPlayerUuid()
            name = ClientPlatform.localPlayerName()
            local = true
        }
        (source.capeFor(target) as? CapeLook.Texture)?.id
    }.getOrNull()
}

internal fun capeName(item: CosmeticUiItem, variantId: Int? = item.equippedVariantId): String {
    val variant = (item.variant(variantId) ?: item.variants.firstOrNull())?.name?.takeIf { it.isNotBlank() } ?: return item.name
    val generic = item.name.equals(item.type.displayName, ignoreCase = true)
    return if (generic || (!item.grouped && item.variants.size == 1)) variant else item.name
}

internal fun modCapeName(provider: CapeProvider): String =
    if (provider == CapeProvider.OTHER) OtherCapeModsSource.localLabel() ?: "Cape from another mod" else "${provider.displayName} cape"

internal fun modCapeNote(provider: CapeProvider, texture: Identifier?): String = when {
    provider == CapeProvider.WYNNTILS -> WYNNTILS_NOTE
    texture == null -> "No cape found for you."
    else -> "Only changes what you see."
}

internal fun hostOf(url: String): String = url.substringAfter("://").substringBefore('/')

internal class CapeEditor(val label: String, val icon: String)

internal fun capeEditor(provider: CapeProvider): CapeEditor? {
    val source = CapeSources.of(provider) ?: return null
    source.editLabel?.let { return CapeEditor(it, "settings") }
    return source.editUrl?.let { CapeEditor("Change on ${hostOf(it)}", "external-link") }
}

internal fun openCapeEditor(provider: CapeProvider, onStatus: (String) -> Unit) {
    val source = CapeSources.of(provider) ?: return
    PolyPlusClient.SCOPE.launch {
        val status = source.openEditor() ?: return@launch
        ClientPlatform.runOnMain { onStatus(status) }
    }
}

private fun sourceName(provider: CapeProvider): String =
    if (provider == CapeProvider.OTHER) "another cape mod" else provider.displayName

private fun whoSees(provider: CapeProvider): String = when (provider) {
    CapeProvider.MOJANG -> "Everyone sees this."
    CapeProvider.POLYPLUS -> "Players with PolyPlus see this."
    CapeProvider.OTHER -> "Players with that cape mod see this."
    CapeProvider.WYNNTILS -> "Players with Wynntils see this on Wynncraft."
    else -> "Players with ${provider.displayName} see this."
}

@Composable
internal fun ProviderBadge(provider: CapeProvider) {
    Badge(
        provider.displayName,
        Modifier.height(18.dp),
        style = BadgeStyle.Hairline,
        labelStyle = TextStyle(fontSize = 10.sp),
        contentPadding = PaddingValues(horizontal = 6.dp),
    )
}

@Composable
internal fun CapeCardNote(note: String) {
    val theme = OneConfigTheme.current
    Text(note, color = theme.textColorSecondary, style = theme.typography.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun CapeSummary(polyPlusCape: String?) {
    val theme = OneConfigTheme.current
    val winner = rememberLocalCapeWinner()
    val otherName = rememberModCapeName(CapeProvider.OTHER)
    var ordering by remember { mutableStateOf(false) }
    val name = when (winner) {
        null -> "No cape is showing"
        CapeProvider.POLYPLUS -> polyPlusCape ?: "PolyPlus cape"
        CapeProvider.MOJANG -> (MojangCapeService.state as? MojangCapeState.Loaded)?.capes?.firstOrNull { it.active }?.name ?: "Minecraft cape"
        CapeProvider.OTHER -> otherName
        else -> modCapeName(winner)
    }
    val detail = when {
        winner == null -> "Equip a cape below, or check your cape order."
        winner != CapeProvider.POLYPLUS && polyPlusCape != null && !CapeOrder.isEnabled(CapeProvider.POLYPLUS) ->
            "${whoSees(winner)} Players with PolyPlus still see your PolyPlus cape."
        else -> whoSees(winner)
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .themedSurface(SurfaceKind.Card, OneConfigTheme.shape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Showing on you", color = theme.textColorSecondary, style = theme.typography.caption, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    name,
                    Modifier.weight(1f, fill = false),
                    color = theme.textColor,
                    style = theme.typography.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (winner != null) ProviderBadge(winner)
            }
            Text(detail, color = theme.textColorSecondary, style = theme.typography.small)
        }
        TextButton("Cape order", "sort", { ordering = true }, sound = null)
    }
    if (ordering) CapeOrderSheet { ordering = false }
}

@Composable
internal fun CapeProviderHeading(provider: CapeProvider, hasCape: Boolean, online: Boolean, onStatus: (String) -> Unit) {
    val theme = OneConfigTheme.current
    val revision = CapeOrder.revision
    val winner = rememberLocalCapeWinner()
    val enabled = CapeOrder.isEnabled(provider)
    val order = remember(revision) { CapeOrder.order() }
    val editor = capeEditor(provider)
    val status = when {
        !enabled -> "Off in cape order"
        provider == CapeProvider.POLYPLUS -> if (online) "Signed in" else "Online services off"
        provider == CapeProvider.MOJANG -> when (MojangCapeService.state) {
            is MojangCapeState.Loaded -> "Signed in"
            is MojangCapeState.Unavailable -> "Unavailable"
            else -> "Loading"
        }
        provider == CapeProvider.COSMETICA -> if (CosmeticaCapeSource.signedIn()) "Signed in" else "Sign in to Cosmetica"
        else -> "Installed"
    }
    val hint = when {
        !enabled && provider == CapeProvider.MOJANG -> "Off in your cape order. Players without PolyPlus still see it."
        !enabled -> "Off in your cape order, so you won't see these capes."
        provider == CapeProvider.COSMETICA && !CosmeticaCapeSource.signedIn() ->
            "Cosmetica isn't signed in, so you can only show or hide its cape here."
        hasCape && winner != null && winner != provider && order.indexOf(winner) < order.indexOf(provider) ->
            "Your cape from ${sourceName(winner)} shows instead because it's higher in your cape order."
        else -> null
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(provider.displayName, Modifier, theme.textColor, theme.typography.label)
            InfoTip(if (provider == CapeProvider.MOJANG) "${whoSees(provider)} $MOJANG_REJOIN_NOTE" else whoSees(provider))
            Badge(
                status,
                Modifier.height(18.dp),
                tone = if (enabled) BadgeTone.Neutral else BadgeTone.Warning,
                labelStyle = TextStyle(fontSize = 10.sp),
                contentPadding = PaddingValues(horizontal = 6.dp),
            )
            if (enabled && winner == provider) {
                Badge(
                    "Showing",
                    Modifier.height(18.dp),
                    tone = BadgeTone.Accent,
                    labelStyle = TextStyle(fontSize = 10.sp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (editor != null) {
                TextButton(editor.label, editor.icon, { openCapeEditor(provider, onStatus) }, size = ControlSize.Compact, sound = null)
            }
        }
        if (hint != null) Text(hint, color = theme.textColorSecondary, style = theme.typography.small)
    }
}

@Composable
private fun CapeOrderSheet(onDismiss: () -> Unit) {
    val theme = OneConfigTheme.current
    val revision = CapeOrder.revision
    val winner = rememberLocalCapeWinner()
    val movable = remember(revision) { CapeOrder.available().filter { it != CapeProvider.POLYPLUS } }
    var dragged by remember { mutableStateOf<List<CapeProvider>?>(null) }
    val rows = dragged?.takeIf { it.size == movable.size } ?: movable
    val currentRows by rememberUpdatedState(rows)
    val listState = rememberLazyListState()
    val reorder = rememberGridReorderState(
        listState,
        { from, to -> currentRows.withItemMoved(from, to)?.let { dragged = it } },
        {
            dragged?.let(CapeOrder::setOrder)
            dragged = null
        },
        { null },
        {},
        axisLock = true,
        lift = false,
        sound = null,
        keyboardReorder = false,
    )
    ModalDialog(
        onDismiss = onDismiss,
        width = 420.dp,
        title = { DialogTitle("Cape order") },
        buttons = { TextButton(text = "Done", onClick = onDismiss, style = ControlStyle.Primary) },
        scrollBody = false,
    ) {
        Text(
            "Each player shows the cape from the first provider here that has one. Drag to change the order. PolyPlus always stays on top.",
            color = theme.textColorSecondary,
            style = theme.typography.small,
        )
        CapeOrderRow(CapeProvider.POLYPLUS, CapeOrder.isEnabled(CapeProvider.POLYPLUS), locked = true, showing = winner == CapeProvider.POLYPLUS)
        ScrollContainer(listState, Modifier.fillMaxWidth().heightIn(max = ORDER_LIST_MAX_HEIGHT), scrollbar = false) {
            Box(Modifier.fillMaxWidth().reorderContainer(reorder).reorderAutoScroll(reorder)) {
                LazyColumn(Modifier.fillMaxWidth(), listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(rows, key = { _, provider -> provider.id }) { index, provider ->
                        CapeOrderRow(
                            provider,
                            CapeOrder.isEnabled(provider),
                            locked = false,
                            showing = winner == provider,
                            modifier = Modifier.animateItem(placementSpec = Motion.itemPlacementSpec()),
                            drag = Modifier.reorderableItem(reorder, provider.id, index),
                        )
                    }
                }
                reorder.overlayKey?.let { key -> rows.firstOrNull { it.id == key } }?.let { provider ->
                    CapeOrderRow(provider, CapeOrder.isEnabled(provider), locked = false, showing = winner == provider, modifier = Modifier.reorderOverlay(reorder))
                }
            }
        }
    }
}

@Composable
private fun CapeOrderRow(
    provider: CapeProvider,
    enabled: Boolean,
    locked: Boolean,
    showing: Boolean,
    modifier: Modifier = Modifier,
    drag: Modifier = Modifier,
) {
    val theme = OneConfigTheme.current
    val viewOnly = CapeSources.of(provider)?.tier == CapeTier.VIEW_ONLY
    Row(
        modifier = modifier.then(drag).fillMaxWidth().height(48.dp)
            .themedSurface(SurfaceKind.Card, OneConfigTheme.shape(10.dp), glass = false)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(name = if (locked) "lock" else "dots-grid", contentDescription = null, modifier = Modifier.size(14.dp), tint = theme.textColorSecondary)
        Column(Modifier.weight(1f)) {
            Text(provider.displayName, color = theme.textColor, style = theme.typography.body, maxLines = 1)
            if (locked) Text("Always first", color = theme.textColorSecondary, style = theme.typography.caption, maxLines = 1)
            if (viewOnly) Text("Always on", color = theme.textColorSecondary, style = theme.typography.caption, maxLines = 1)
        }
        if (showing && enabled) {
            Badge(
                "Showing",
                Modifier.height(18.dp),
                tone = BadgeTone.Accent,
                labelStyle = TextStyle(fontSize = 10.sp),
                contentPadding = PaddingValues(horizontal = 6.dp),
            )
        }
        if (!viewOnly) Switch(enabled, { CapeOrder.setEnabled(provider, it) })
    }
}

@Composable
internal fun CapeGroupHeading(title: String, note: String) {
    val theme = OneConfigTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, Modifier, theme.textColor, theme.typography.label)
        InfoTip(note)
    }
}

@Composable
private fun InfoTip(text: String) {
    val theme = OneConfigTheme.current
    TooltipBox(text, Modifier.size(16.dp), TooltipPlacement.AboveStart) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            Icon(name = "info", contentDescription = null, modifier = Modifier.size(14.dp), tint = theme.textColorSecondary)
        }
    }
}

@Composable
internal fun CapeSectionNote(text: String) {
    val shape = OneConfigTheme.shape(16.dp)
    Box(
        modifier = Modifier.fillMaxWidth().height(57.dp)
            .clip(shape)
            .border(1.dp, OneConfigTheme.current.borderColor, shape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = OneConfigTheme.current.textColorSecondary, style = OneConfigTheme.current.typography.small)
    }
}
