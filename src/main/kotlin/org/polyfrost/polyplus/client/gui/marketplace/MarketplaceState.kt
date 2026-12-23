package org.polyfrost.polyplus.client.gui.marketplace

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.BillingService
import org.polyfrost.polyplus.client.cosmetics.BundleCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticStore
import org.polyfrost.polyplus.client.cosmetics.FeaturedItems
import org.polyfrost.polyplus.client.gui.preview.PreviewEmote
import org.polyfrost.polyplus.client.gui.preview.PreviewEmotes
import org.polyfrost.polyplus.client.gui.wardrobe.CartEntry
import org.polyfrost.polyplus.client.gui.wardrobe.CosmeticVariantUi
import org.polyfrost.polyplus.client.gui.wardrobe.WardrobeEntry
import org.polyfrost.polyplus.client.gui.wardrobe.WardrobeSelection
import org.polyfrost.polyplus.client.gui.wardrobe.WardrobeSort
import org.polyfrost.polyplus.client.gui.wardrobe.cartName
import org.polyfrost.polyplus.client.gui.wardrobe.checkoutFailureMessage
import org.polyfrost.polyplus.client.gui.wardrobe.checkoutSuccessMessage
import org.polyfrost.polyplus.client.gui.wardrobe.cosmeticCartKey
import org.polyfrost.polyplus.client.gui.wardrobe.cosmeticItems
import org.polyfrost.polyplus.client.gui.wardrobe.equip
import org.polyfrost.polyplus.client.gui.wardrobe.fullyOwned
import org.polyfrost.polyplus.client.gui.wardrobe.ownerOf
import org.polyfrost.polyplus.client.gui.wardrobe.selectedStoreVariant
import org.polyfrost.polyplus.client.gui.wardrobe.sortedFor
import org.polyfrost.polyplus.client.gui.wardrobe.toCartEntry
import org.polyfrost.polyplus.client.gui.wardrobe.unequip
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.network.http.responses.BundleInfo
import org.polyfrost.polyplus.client.network.http.responses.CosmeticStoreInfo
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType
import org.polyfrost.polyplus.client.utils.ClientPlatform

internal enum class MarketPhase { Loading, Ready, Failed }

internal enum class OwnershipFilter(val label: String) {
    All("All cosmetics"),
    Available("Not owned"),
    Owned("Owned"),
}

internal class MarketPiece(val info: CosmeticStoreInfo, val variantId: Int)

internal class MarketBundle(val info: BundleInfo, val label: String, val pieces: List<MarketPiece>)

/** One piece per item, since a bundle lists every colour of the items in it. */
internal fun bundlePieces(items: List<CosmeticStoreInfo>, ids: List<Int>): List<MarketPiece> =
    ids.mapNotNull { id -> items.firstOrNull { info -> info.variantList.any { it.id == id } }?.let { MarketPiece(it, id) } }
        .distinctBy { it.info.id }

internal val CosmeticType.pluralName: String
    get() = when (this) {
        CosmeticType.Aura, CosmeticType.Pet, CosmeticType.Emote -> "${displayName}s"
        else -> displayName
    }

internal fun String.titled(): String = replaceFirstChar { it.uppercase() }

private const val MAX_PAGES = 10
private const val NEW_ROW = 4
private const val NEW_LABEL = "New"
private const val FEATURED_LABEL = "Featured"
private const val MAX_BUNDLES = 8

internal object MarketplaceCart {
    val entries = mutableStateListOf<CartEntry>()
}

private object MarketplaceCatalog {
    var items: List<CosmeticStoreInfo>? = null
    var bundles: List<MarketBundle> = emptyList()
    var featured: List<CosmeticStoreInfo> = emptyList()
}

/** The store item to select the next time the Marketplace opens. */
internal object MarketplaceTarget {
    var itemId: Int? = null
}

internal class MarketplaceState {
    var phase by mutableStateOf(if (MarketplaceCatalog.items != null) MarketPhase.Ready else MarketPhase.Loading)
        private set
    var items by mutableStateOf(MarketplaceCatalog.items.orEmpty())
        private set
    var ownedIds by mutableStateOf(CosmeticCatalog.ownedIds())
        private set
    var look by mutableStateOf(CosmeticCatalog.localEquipped().equipped)
        private set
    var locker by mutableStateOf(cosmeticItems())
        private set
    var bundles by mutableStateOf(MarketplaceCatalog.bundles)
        private set
    var featured by mutableStateOf(MarketplaceCatalog.featured)
        private set
    var facing by mutableStateOf<CosmeticType?>(null)
        private set
    var selection by mutableStateOf<WardrobeSelection?>(null)
        private set
    var previewEmote by mutableStateOf<PreviewEmote?>(null)
        private set

    var query by mutableStateOf("")
    var theme by mutableStateOf<String?>(null)
    var ownership by mutableStateOf(OwnershipFilter.All)
    var sort by mutableStateOf(WardrobeSort.Popular)
    var notice by mutableStateOf<String?>(null)
    var showCart by mutableStateOf(false)
    var showRedeem by mutableStateOf(false)
    private var checkoutPending = false
    private var equipPending = false
    private var emote = CosmeticCatalog.selectedEmoteId()

    init {
        pruneOwned()
    }

    val variantPicks = mutableStateMapOf<Int, Int>()
    val fitting = mutableStateMapOf<BodySlot, MarketPiece>()
    val cart get() = MarketplaceCart.entries

    val activeFilters: Int
        get() = listOf(theme != null, ownership != OwnershipFilter.All, sort != WardrobeSort.Popular).count { it }

    val selectedItem: CosmeticStoreInfo?
        get() = (selection as? WardrobeSelection.Shop)?.let { picked -> items.firstOrNull { it.id == picked.infoId } }

    val selectedBundle: MarketBundle?
        get() = bundles.firstOrNull { selection == WardrobeSelection.Bundle(it.info.id) }

    val narrowed: Boolean
        get() = theme != null || ownership != OwnershipFilter.All || query.isNotBlank()

    val entries: List<WardrobeEntry> by derivedStateOf {
        val shown = visible()
        buildList {
            if (!narrowed && items.isNotEmpty()) {
                addFeaturedRow()
                addNewRow()
            }
            CosmeticType.entries.forEach { type -> addSection(type.pluralName, shown.filter { it.type == type }, type.serializedName) }
        }
    }

    private fun MutableList<WardrobeEntry>.addFeaturedRow() {
        val picks = featured.filter { !it.fullyOwned(ownedIds) }
        if (bundles.isEmpty() && picks.isEmpty()) return
        add(WardrobeEntry.Divider(FEATURED_LABEL, anchor = true))
        bundles.mapTo(this) { WardrobeEntry.Bundle(it.info) }
        addAll(shopEntries(picks, "featured"))
    }

    private fun MutableList<WardrobeEntry>.addNewRow() {
        add(WardrobeEntry.Divider(NEW_LABEL, anchor = true))
        addAll(shopEntries(items.sortedFor(WardrobeSort.Newest).take(NEW_ROW), "new"))
    }

    private fun MutableList<WardrobeEntry>.addSection(label: String, shown: List<CosmeticStoreInfo>, group: String) {
        if (shown.isEmpty()) return
        add(WardrobeEntry.Divider(label, anchor = true))
        addAll(shopEntries(shown, group))
    }

    private fun shopEntries(shown: List<CosmeticStoreInfo>, group: String): List<WardrobeEntry> = shown.map { WardrobeEntry.Shop(it, group) }

    fun themes(): List<String> =
        items.flatMap { it.tags.custom }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    suspend fun load() {
        val cached = MarketplaceCatalog.items != null
        if (!cached) phase = MarketPhase.Loading
        val fetched = fetchItems()
        if (fetched == null) {
            if (!cached) phase = MarketPhase.Failed
            return
        }
        coroutineScope {
            val liveBundles = async { liveBundles(fetched) }
            val picks = async { FeaturedItems.load() }
            MarketplaceCatalog.bundles = liveBundles.await()
            MarketplaceCatalog.featured = picks.await()
        }
        MarketplaceCatalog.items = fetched
        items = fetched
        bundles = MarketplaceCatalog.bundles
        featured = MarketplaceCatalog.featured
        syncPlayer()
        phase = MarketPhase.Ready
        val target = MarketplaceTarget.itemId
        MarketplaceTarget.itemId = null
        if (selection == null) items.firstOrNull { it.id == target }?.let(::select)
    }

    private suspend fun fetchItems(): List<CosmeticStoreInfo>? {
        val results = LinkedHashMap<Int, CosmeticStoreInfo>()
        var page = 1
        do {
            val response = CosmeticStore.search(page = page, perPage = CosmeticStore.MAX_PAGE_SIZE, sort = CosmeticStore.Sort.Popularity).getOrNull()
                ?: return null
            response.results.filter { it.type != CosmeticType.Unknown }.forEach { results.putIfAbsent(it.id, it) }
            page++
        } while (page <= response.pagination.totalPages && page <= MAX_PAGES)
        return results.values.toList()
    }

    private suspend fun liveBundles(items: List<CosmeticStoreInfo>): List<MarketBundle> =
        BundleCatalog.purchasable(MAX_BUNDLES).map { MarketBundle(it.info, "Bundle", bundlePieces(items, it.cosmetics + it.emotes)) }

    fun syncPlayer() {
        val owned = CosmeticCatalog.ownedIds()
        val worn = CosmeticCatalog.localEquipped().equipped
        val wornEmote = CosmeticCatalog.selectedEmoteId()
        val changed = owned != ownedIds || worn != look || wornEmote != emote
        if (owned != ownedIds) ownedIds = owned
        pruneOwned()
        if (worn != look) look = worn
        emote = wornEmote
        if (changed) locker = cosmeticItems()
    }

    fun isWorn(info: CosmeticStoreInfo, variant: CosmeticVariantUi): Boolean {
        val item = locker.ownerOf(variant.id) ?: return false
        return item.equipped && item.equippedCosmeticId in sameLabelIds(info, variant)
    }

    private fun sameLabelIds(info: CosmeticStoreInfo, variant: CosmeticVariantUi): Set<Int> =
        info.variantList.filter { (it.variantName ?: info.name) == variant.name }.mapTo(HashSet()) { it.id } + variant.id

    fun toggleEquip(info: CosmeticStoreInfo, variant: CosmeticVariantUi) {
        if (equipPending) return
        val item = locker.ownerOf(variant.id)
        if (item == null) {
            notice = "${info.name} isn't in your locker yet. Try again in a moment."
            return
        }
        equipPending = true
        val worn = isWorn(info, variant)
        notice = if (worn) "Unequipping ${item.name}..." else "Equipping ${item.name}..."
        val shown = fitting.filterValues { it.info.id == info.id && it.variantId == variant.id }
        val before = look
        val done: (String) -> Unit = { message ->
            equipPending = false
            notice = message
            syncPlayer()
            if (worn) {
                val ids = sameLabelIds(info, variant)
                val cleared = before.any { (slot, id) -> id in ids && look[slot] !in ids }
                if (cleared) shown.forEach { (slot, piece) -> if (look[slot] !in ids) fitting.remove(slot, piece) }
            }
        }
        if (worn) unequip(item, item.equippedVariantId, done) else equip(item, variant.id, done)
    }

    private fun pruneOwned() {
        val bought = ownedIds.mapTo(HashSet(), ::cosmeticCartKey)
        if (cart.any { it.key in bought }) cart.removeAll { it.key in bought }
    }

    private fun visible(): List<CosmeticStoreInfo> {
        val needle = query.trim()
        return items.filter { info ->
            val owned = info.fullyOwned(ownedIds)
            (theme == null || theme in info.tags.custom) &&
                (needle.isEmpty() || matches(info, needle)) &&
                when (ownership) {
                    OwnershipFilter.All -> true
                    OwnershipFilter.Available -> !owned
                    OwnershipFilter.Owned -> owned
                }
        }.sortedFor(sort)
    }

    private fun matches(info: CosmeticStoreInfo, needle: String): Boolean =
        info.name.contains(needle, ignoreCase = true) ||
            info.type.searchTerms.any { it.contains(needle, ignoreCase = true) } ||
            info.tags.all.any { it.contains(needle, ignoreCase = true) }

    fun clearFilters() {
        theme = null
        ownership = OwnershipFilter.All
        sort = WardrobeSort.Popular
    }

    fun clearSearch() {
        query = ""
        clearFilters()
    }

    fun variant(info: CosmeticStoreInfo): CosmeticVariantUi = selectedStoreVariant(info, variantPicks, ownedIds)

    fun select(info: CosmeticStoreInfo) {
        notice = null
        showCart = false
        showRedeem = false
        selection = WardrobeSelection.Shop(info.id)
        fitting.clear()
        previewEmote = null
        fit(info, variant(info).id)
    }

    fun selectBundle(target: BundleInfo) {
        val current = bundles.firstOrNull { it.info.id == target.id } ?: return
        notice = null
        showCart = false
        showRedeem = false
        selection = WardrobeSelection.Bundle(target.id)
        fitting.clear()
        previewEmote = null
        current.pieces.filter { it.info.type != CosmeticType.Emote }.forEach { fit(it.info, it.variantId) }
        current.pieces.firstOrNull { it.info.type == CosmeticType.Emote }?.let { previewEmote = PreviewEmote(it.variantId, PreviewEmotes.nextPlay()) }
    }

    fun pickVariant(infoId: Int, variantId: Int) {
        variantPicks[infoId] = variantId
        selectedItem?.takeIf { it.id == infoId }?.let { fit(it, variantId, refit = true) }
    }

    private fun fit(info: CosmeticStoreInfo, variantId: Int, refit: Boolean = false) {
        facing = info.type
        if (info.type == CosmeticType.Emote) {
            previewEmote = PreviewEmote(variantId, PreviewEmotes.nextPlay())
            return
        }
        val slot = CosmeticCatalog.getCosmeticDefinition(variantId)?.preferredSlot() ?: info.type.defaultSlot() ?: return
        if (refit) fitting.filterValues { it.info.id == info.id }.keys.forEach(fitting::remove)
        fitting[slot] = MarketPiece(info, variantId)
    }

    fun toggleCart() {
        showCart = !showCart
        showRedeem = false
    }

    fun toggleRedeem() {
        showRedeem = !showRedeem
        showCart = false
    }

    fun inCart(variantId: Int): Boolean = cart.any { it.key == cosmeticCartKey(variantId) }

    fun addToCart(info: CosmeticStoreInfo, variant: CosmeticVariantUi) {
        if (inCart(variant.id)) return
        val label = info.cartName(variant)
        PolyPlusClient.SCOPE.launch {
            val productId = CosmeticStore.view(variant.id).getOrNull()?.storeProductId
            ClientPlatform.runOnMain {
                if (productId.isNullOrBlank()) {
                    notice = "$label isn't purchasable yet."
                } else if (!inCart(variant.id)) {
                    cart += info.toCartEntry(variant, productId)
                }
            }
        }
    }

    fun buy(info: CosmeticStoreInfo, variant: CosmeticVariantUi) {
        if (checkoutPending) return
        val label = info.cartName(variant)
        variantPicks[info.id] = variant.id
        checkoutPending = true
        notice = "Opening checkout..."
        PolyPlusClient.SCOPE.launch {
            val productId = CosmeticStore.view(variant.id).getOrNull()?.storeProductId
            ClientPlatform.runOnMain {
                if (productId.isNullOrBlank()) {
                    checkoutPending = false
                    notice = "$label isn't purchasable yet."
                } else {
                    openCheckout(listOf(productId))
                }
            }
        }
    }

    fun buyBundle(target: BundleInfo) {
        val productId = target.storeProductId
        if (productId.isNullOrBlank()) notice = "${target.name} isn't purchasable yet." else if (!checkoutPending) openCheckout(listOf(productId))
    }

    fun checkout() {
        syncPlayer()
        val productIds = cart.mapNotNull { it.storeProductId }
        if (productIds.isEmpty()) notice = "Nothing purchasable in your cart yet." else if (!checkoutPending) openCheckout(productIds)
    }

    private fun openCheckout(productIds: List<String>) {
        checkoutPending = true
        notice = "Opening checkout..."
        PolyPlusClient.SCOPE.launch {
            val result = BillingService.checkoutAndOpen(productIds)
            ClientPlatform.runOnMain {
                checkoutPending = false
                notice = result.fold(onSuccess = ::checkoutSuccessMessage, onFailure = ::checkoutFailureMessage)
                if (result.getOrNull() == BillingService.CheckoutOutcome.Completed) cart.removeAll { it.storeProductId in productIds }
            }
        }
    }
}
