package org.polyfrost.polyplus.client.gui.wardrobe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticGroupView
import org.polyfrost.polyplus.client.cosmetics.CosmeticService
import org.polyfrost.polyplus.client.cosmetics.MojangCape
import org.polyfrost.polyplus.client.cosmetics.MojangCapeService
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeSources
import org.polyfrost.polyplus.client.cosmetics.capes.OwnedCape
import org.polyfrost.polyplus.client.cosmetics.colors.ColourSaves
import org.polyfrost.polyplus.client.cosmetics.outfits.OutfitInfo
import org.polyfrost.polyplus.client.cosmetics.outfits.OutfitLibrary
import org.polyfrost.polyplus.client.cosmetics.outfits.PlayerSkinInfo
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinLibrary
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinModel
import org.polyfrost.polyplus.client.emotes.EmoteWheelKeybind
import org.polyfrost.polyplus.client.emotes.EmoteWheels
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.network.http.responses.CosmeticDefinition
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.concurrent.atomic.AtomicBoolean

private val lookChangePending = AtomicBoolean(false)

internal var auraColorFailures by mutableIntStateOf(0)
    private set

private const val LOOK_CHANGE_BUSY = "Another change is still running. Try again in a moment."

private fun beginLookChange(): Boolean =
    !OutfitLibrary.busy && !SkinLibrary.busy && !MojangCapeService.busy && lookChangePending.compareAndSet(false, true)

private fun beginLookChange(onStatus: (String) -> Unit): Boolean =
    beginLookChange().also { if (!it) onStatus(LOOK_CHANGE_BUSY) }

internal fun toggleMojangCape(cape: MojangCape, onStatus: (String) -> Unit) {
    val source = CapeSources.managed(CapeProvider.MOJANG) ?: return
    if (!beginLookChange(onStatus)) return
    onStatus(if (cape.active) "Unequipping ${cape.name}..." else "Equipping ${cape.name}...")
    PolyPlusClient.SCOPE.launch {
        val result = try {
            if (cape.active) source.unequip() else source.equip(cape.id)
        } finally {
            lookChangePending.set(false)
        }
        ClientPlatform.runOnMain {
            onStatus(
                result.fold(
                    onSuccess = { if (cape.active) "Unequipped ${cape.name}. $MOJANG_REJOIN_NOTE" else "Equipped ${cape.name}. $MOJANG_REJOIN_NOTE" },
                    onFailure = MojangCapeService::failureMessage,
                ),
            )
        }
    }
}

internal fun toggleSourceCape(cape: OwnedCape, onStatus: (String) -> Unit) {
    val source = CapeSources.managed(cape.provider) ?: return
    if (!beginLookChange(onStatus)) return
    onStatus(if (cape.equipped) "Unequipping ${cape.name}..." else "Equipping ${cape.name}...")
    PolyPlusClient.SCOPE.launch {
        val result = try {
            if (cape.equipped) source.unequip() else source.equip(cape.id)
        } finally {
            lookChangePending.set(false)
        }
        ClientPlatform.runOnMain {
            onStatus(
                result.fold(
                    onSuccess = { if (cape.equipped) "Unequipped ${cape.name}." else "Equipped ${cape.name}." },
                    onFailure = { it.message ?: "Couldn't change your ${cape.provider.displayName} cape." },
                ),
            )
        }
    }
}

private fun <T> launchLibraryCall(
    onStatus: (String) -> Unit,
    pending: String?,
    call: suspend () -> Result<T>,
    failure: (Throwable) -> String,
    success: (T) -> String,
): Job {
    pending?.let(onStatus)
    return PolyPlusClient.SCOPE.launch {
        val result = call()
        ClientPlatform.runOnMain { onStatus(result.fold(onSuccess = success, onFailure = failure)) }
    }
}

private suspend fun <T> releasing(flag: AtomicBoolean, call: suspend () -> Result<T>): Result<T> =
    try {
        call()
    } finally {
        flag.set(false)
    }

internal fun wearOutfit(outfit: OutfitInfo, onStatus: (String) -> Unit) {
    if (!beginLookChange(onStatus)) return
    launchLibraryCall(
        onStatus,
        "Switching to ${outfit.name}...",
        { releasing(lookChangePending) { OutfitLibrary.apply(outfit.id) } },
        OutfitLibrary::failureMessage,
    ) { "Wearing ${it.name}." }
}

internal fun createOutfitFromCurrent(onStatus: (String) -> Unit) {
    if (!beginLookChange(onStatus)) return
    launchLibraryCall(
        onStatus,
        "Saving your current look...",
        { releasing(lookChangePending) { OutfitLibrary.createFromCurrent() } },
        OutfitLibrary::failureMessage,
    ) { "Saved ${it.name}." }
}

internal fun renameOutfit(outfit: OutfitInfo, name: String, onStatus: (String) -> Unit) {
    launchLibraryCall(
        onStatus,
        null,
        { OutfitLibrary.rename(outfit.id, name) },
        OutfitLibrary::failureMessage,
    ) { "Renamed ${outfit.name} to ${it.name}." }
}

internal fun toggleOutfitFavorite(outfit: OutfitInfo, onStatus: (String) -> Unit) {
    val favorite = !outfit.favorite
    launchLibraryCall(
        onStatus,
        null,
        { OutfitLibrary.setFavorite(outfit.id, favorite) },
        OutfitLibrary::failureMessage,
    ) { if (favorite) "Added ${it.name} to favourites." else "Removed ${it.name} from favourites." }
}

internal fun deleteOutfit(outfit: OutfitInfo, onStatus: (String) -> Unit) {
    launchLibraryCall(
        onStatus,
        "Deleting ${outfit.name}...",
        { OutfitLibrary.delete(outfit.id) },
        OutfitLibrary::failureMessage,
    ) { "Deleted ${outfit.name}." }
}

internal fun beginSkinChange(): Boolean = beginLookChange()

internal fun endSkinChange() = lookChangePending.set(false)

internal fun wearSkin(skin: PlayerSkinInfo, onStatus: (String) -> Unit) {
    if (!beginLookChange(onStatus)) return
    launchLibraryCall(
        onStatus,
        "Changing your skin to ${skin.name}...",
        { releasing(lookChangePending) { SkinLibrary.wear(skin.id) } },
        SkinLibrary::failureMessage,
    ) { "Wearing ${skin.name}." }
}

internal fun renameSkin(skin: PlayerSkinInfo, name: String, onStatus: (String) -> Unit) {
    launchLibraryCall(
        onStatus,
        null,
        { SkinLibrary.rename(skin.id, name) },
        SkinLibrary::failureMessage,
    ) { "Renamed ${skin.name} to ${it.name}." }
}

internal fun toggleSkinFavorite(skin: PlayerSkinInfo, onStatus: (String) -> Unit) {
    val favorite = !skin.favorite
    launchLibraryCall(
        onStatus,
        null,
        { SkinLibrary.setFavorite(skin.id, favorite) },
        SkinLibrary::failureMessage,
    ) { if (favorite) "Added ${it.name} to favourites." else "Removed ${it.name} from favourites." }
}

internal fun switchSkinModel(skin: PlayerSkinInfo, onStatus: (String) -> Unit) {
    val model = if (skin.model == SkinModel.Slim) SkinModel.Classic else SkinModel.Slim
    if (!beginLookChange(onStatus)) return
    launchLibraryCall(
        onStatus,
        null,
        { releasing(lookChangePending) { SkinLibrary.setModel(skin.id, model) } },
        SkinLibrary::failureMessage,
    ) { "${it.name} now uses ${if (it.model == SkinModel.Slim) "slim" else "classic"} arms." }
}

internal fun deleteSkin(skin: PlayerSkinInfo, onStatus: (String) -> Unit) {
    launchLibraryCall(
        onStatus,
        "Deleting ${skin.name}...",
        { SkinLibrary.delete(skin.id) },
        SkinLibrary::failureMessage,
    ) { "Deleted ${skin.name}." }
}

internal fun selectAuraColor(color: Int?, onStatus: (String) -> Unit): Boolean {
    val hold = ColourSaves.holdAura()
    if (hold == null) {
        onStatus(ColourSaves.STILL_SAVING)
        return false
    }
    launchLibraryCall(
        onStatus,
        if (color != null) "Updating aura color..." else "Clearing aura color...",
        { CosmeticService.setParticleColor(color, hold) },
        {
            auraColorFailures++
            colourFailureMessage(it, wardrobeFailure(it, "update your aura color"))
        },
    ) { if (color != null) "Aura color updated." else "Aura color cleared." }.invokeOnCompletion { hold.release() }
    return true
}

internal fun addEmoteToWheel(item: CosmeticUiItem, targetSlot: Int?, onStatus: (String) -> Unit) {
    val wheel = EmoteWheels.activeIndex
    val placed = if (targetSlot != null) {
        EmoteWheels.assign(wheel, targetSlot, item.groupId)
        targetSlot
    } else {
        EmoteWheels.addToFirstEmpty(wheel, item.groupId)
    }
    onStatus(
        if (placed == null) {
            "Wheel ${wheel + 1} is full. Pick a slot to replace."
        } else {
            "Added ${item.name} to wheel ${wheel + 1}."
        },
    )
}

internal fun emoteKeybindWarning(): String? = when {
    !EmoteWheelKeybind.isBound() && EmoteWheelKeybind.canBindController() ->
        "The emote wheel has no keyboard keybind. Unless it's bound in Controlify, it can't be opened in game."

    !EmoteWheelKeybind.isBound() -> "The emote wheel has no keybind yet, so it can't be opened in game."

    else -> EmoteWheelKeybind.conflictingKeybindNames().takeIf { it.isNotEmpty() }
        ?.let { "The emote wheel keybind is also used by ${it.joinToString()}." }
}

@Composable
internal fun rememberCosmeticItems(refreshKey: Int): List<CosmeticUiItem> =
    remember(refreshKey) { cosmeticItems() }

internal fun List<CosmeticUiItem>.ownerOf(variantId: Int): CosmeticUiItem? =
    firstOrNull { item -> item.owned && (variantId in item.memberIds || item.variants.any { variantId in it.pieces }) }

internal fun cosmeticItems(): List<CosmeticUiItem> {
    val ownedIds = CosmeticCatalog.ownedIds()
    val equippedBySlot = CosmeticCatalog.localEquipped().equipped
    val equippedIds = equippedBySlot.values.toSet()
    val selectedEmote = CosmeticCatalog.selectedEmoteId()

    val groupItems = CosmeticCatalog.cosmeticGroupViews()
        .sortedWith(compareBy<CosmeticGroupView> { it.type.ordinal }.thenBy { it.groupId })
        .map { group ->
            val shown = lockerVariants(group, ownedIds, equippedIds)
            val byLabel = variantsByLabel(shown)
            val chips = variantChips(byLabel)
            val equippedVariant = shown.variants.firstOrNull { it.id in equippedIds }
            val wornChipIds = shown.variants.filter { it.id in equippedIds }.mapNotNullTo(HashSet()) { byLabel[it.variantName to handSide(it)]?.id }
            val bothWorn = chips.firstOrNull { it.pieces.size > 1 && wornChipIds.containsAll(it.pieces) }
            CosmeticUiItem(
                groupId = group.groupId,
                grouped = group.grouped,
                type = group.type,
                name = group.name,
                collection = "${group.type.displayName} Collection",
                owned = shown.variants.any { it.id in ownedIds },
                equipped = equippedVariant != null,
                variants = chips,
                equippedVariantId = bothWorn?.id ?: equippedVariant?.let { byLabel[it.variantName to handSide(it)]?.id ?: it.id },
                equippedCosmeticId = equippedVariant?.id,
                memberIds = group.variants.mapTo(HashSet()) { it.id },
            )
        }

    val emoteItems = CosmeticCatalog.allEmoteDefinitions()
        .sortedBy { it.id }
        .map { emote ->
            CosmeticUiItem(
                groupId = emote.id,
                type = CosmeticType.Emote,
                name = emote.name,
                collection = "${CosmeticType.Emote.displayName} Collection",
                owned = emote.id in ownedIds,
                equipped = selectedEmote == emote.id,
                variants = listOf(CosmeticVariantUi(emote.id, emote.name)),
                equippedVariantId = if (selectedEmote == emote.id) emote.id else null,
            )
        }

    return groupItems + emoteItems
}

internal fun lockerVariants(group: CosmeticGroupView, owned: Set<Int>, equipped: Set<Int>): CosmeticGroupView {
    if (group.variants.none { it.id in owned }) return group
    return group.copy(variants = group.variants.filter { it.id in owned || it.id in equipped })
}

private fun variantsByLabel(group: CosmeticGroupView): Map<Pair<String, BodySlot?>, CosmeticVariantUi> {
    val byLabel = LinkedHashMap<Pair<String, BodySlot?>, CosmeticVariantUi>()
    for (variant in group.variants) {
        val side = handSide(variant)
        val _ = byLabel.getOrPut(variant.variantName to side) {
            CosmeticVariantUi(variant.id, variant.variantName, side = side)
        }
    }
    return byLabel
}

private fun variantChips(byLabel: Map<Pair<String, BodySlot?>, CosmeticVariantUi>): List<CosmeticVariantUi> =
    withBothChips(byLabel.values.map { it.withSideLabel(byLabel.keys) })

internal fun variantChips(group: CosmeticGroupView): List<CosmeticVariantUi> = variantChips(variantsByLabel(group))

private fun handSide(variant: CosmeticDefinition): BodySlot? = when {
    variant.allowsSlot(BodySlot.LeftHand) == variant.allowsSlot(BodySlot.RightHand) -> null
    variant.allowsSlot(BodySlot.LeftHand) -> BodySlot.LeftHand
    else -> BodySlot.RightHand
}

private fun CosmeticVariantUi.withSideLabel(labels: Set<Pair<String, BodySlot?>>): CosmeticVariantUi {
    val side = side ?: return this
    val other = if (side == BodySlot.LeftHand) BodySlot.RightHand else BodySlot.LeftHand
    if (name to other !in labels) return this
    return copy(name = if (side == BodySlot.LeftHand) "Left $name" else "Right $name")
}

private fun withoutSide(name: String): String =
    name.split(' ')
        .filterNot { it.equals("left", ignoreCase = true) || it.equals("right", ignoreCase = true) }
        .joinToString(" ")

private fun withBothChips(chips: List<CosmeticVariantUi>): List<CosmeticVariantUi> {
    if (chips.none { it.side != null }) return chips
    val result = ArrayList<CosmeticVariantUi>(chips.size + chips.size / 2)
    val doneFinishes = HashSet<String>()
    for (chip in chips) {
        if (chip.side == null) {
            result += chip
            continue
        }
        val finish = withoutSide(chip.name)
        if (!doneFinishes.add(finish)) continue
        val left = chips.firstOrNull { it.side == BodySlot.LeftHand && withoutSide(it.name) == finish }
        val right = chips.firstOrNull { it.side == BodySlot.RightHand && withoutSide(it.name) == finish }
        listOfNotNull(left, right).forEach { result += it }
        if (left != null && right != null) {
            result += CosmeticVariantUi(
                id = -left.id,
                name = if (finish.isEmpty()) "Both" else "Both $finish",
                pieces = listOf(left.id, right.id),
            )
        }
    }
    return result
}

private fun wornGroupSlots(item: CosmeticUiItem): List<BodySlot> {
    val groupIds = item.memberIds + listOfNotNull(item.equippedCosmeticId)
    return CosmeticCatalog.localEquipped().equipped.entries.filter { it.value in groupIds }.map { it.key }
}

internal fun equip(item: CosmeticUiItem, variantId: Int, onComplete: (String) -> Unit) {
    if (!item.owned) {
        onComplete("${item.name} is not in your locker.")
        return
    }
    if (item.type != CosmeticType.Emote && coloursSaving(item)) {
        onComplete(ColourSaves.STILL_SAVING)
        return
    }
    val ticket = ColourSaves.ticket()

    PolyPlusClient.SCOPE.launch {
        val wanted = item.variant(variantId)
        if (item.type != CosmeticType.Emote) {
            CosmeticService.awaitSkinChangeFor(if (wanted != null && wanted.sided) wanted.pieces else listOf(variantId))
        }
        val result = CosmeticService.equipQueue.run {
            val variant = item.variant(variantId)
            when {
                item.type == CosmeticType.Emote -> CosmeticService.equipEmote(variantId)
                variant != null && variant.sided -> CosmeticService.equipPieces(variant.pieces, wornGroupSlots(item), ticket)
                else -> CosmeticService.equip(variantId, colourTicket = ticket)
            }
        }
        ClientPlatform.runOnMain {
            onComplete(
                result.fold(
                    onSuccess = { "Equipped ${item.name}." },
                    onFailure = { wardrobeFailure(it, "equip ${item.name}") },
                ),
            )
        }
    }
}

internal fun unequip(item: CosmeticUiItem, variantId: Int? = null, onComplete: (String) -> Unit) {
    PolyPlusClient.SCOPE.launch {
        val result = CosmeticService.equipQueue.run {
            val side = item.variant(variantId)?.side
            if (item.type == CosmeticType.Emote) {
                CosmeticService.clearEmote()
            } else if (side != null && side in wornGroupSlots(item)) {
                CosmeticService.clearSlot(side)
            } else {
                val groupIds = CosmeticCatalog.cosmeticGroupViews()
                    .firstOrNull { it.key == item.key }
                    ?.variants?.mapTo(HashSet()) { it.id }
                    .orEmpty() + listOfNotNull(item.equippedCosmeticId)
                val slots = CosmeticCatalog.localEquipped().equipped.entries
                    .filter { it.value in groupIds }
                    .map { it.key }
                CosmeticService.clearSlots(slots)
            }
        }
        ClientPlatform.runOnMain {
            onComplete(
                result.fold(
                    onSuccess = { "Unequipped ${item.name}." },
                    onFailure = { wardrobeFailure(it, "unequip ${item.name}") },
                ),
            )
        }
    }
}
