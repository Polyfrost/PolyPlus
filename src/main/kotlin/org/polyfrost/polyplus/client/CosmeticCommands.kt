package org.polyfrost.polyplus.client

import com.mojang.brigadier.Command
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticGroupView
import org.polyfrost.polyplus.client.cosmetics.CosmeticService
import org.polyfrost.polyplus.client.emotes.EmoteApi
import org.polyfrost.polyplus.client.emotes.duo.DuoEmotes
import org.polyfrost.polyplus.client.gui.wardrobe.CosmeticVariantUi
import org.polyfrost.polyplus.client.gui.wardrobe.variantChips
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.network.http.responses.CosmeticDefinition
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import kotlinx.coroutines.launch

object CosmeticCommands {
    private typealias Source = FabricClientCommandSource
    private typealias commands = PolyPlusCommands.commands

    fun build(): LiteralArgumentBuilder<Source> =
        commands.literal("cosmetics")
            .then(
                commands.literal("list")
                    .executes { list(it.source, ownedOnly = true) }
                    .then(commands.literal("all").executes { list(it.source, ownedOnly = false) }),
            )
            .then(commands.literal("active").executes { active(it.source) })
            .then(
                commands.literal("equip")
                    .then(
                        commands.literal("emote")
                            .then(
                                commands.argument("number", IntegerArgumentType.integer(1))
                                    .suggests { _, builder ->
                                        for (id in ownedEmoteIds().sorted()) {
                                            builder.suggest(id)
                                        }
                                        builder.buildFuture()
                                    }
                                    .executes { selectEmote(it.source, IntegerArgumentType.getInteger(it, "number")) },
                            ),
                    )
                    .then(
                        commands.argument("number", IntegerArgumentType.integer(1))
                            .suggests { _, builder ->
                                val owned = CosmeticCatalog.ownedCosmeticIds()
                                for (id in CosmeticCatalog.ownedCosmeticGroups().map { commandNumber(it, owned) }.sorted()) {
                                    builder.suggest(id)
                                }
                                builder.buildFuture()
                            }
                            .executes { equip(it.source, IntegerArgumentType.getInteger(it, "number"), variant = null) }
                            .then(
                                commands.argument("variant", StringArgumentType.greedyString())
                                    .suggests { ctx, builder ->
                                        val id = IntegerArgumentType.getInteger(ctx, "number")
                                        CosmeticCatalog.groupContaining(id)?.let { group ->
                                            for (chip in lockerChips(group, CosmeticCatalog.ownedCosmeticIds(), equippedIds())) {
                                                builder.suggest(chip.name)
                                            }
                                        }
                                        builder.buildFuture()
                                    }
                                    .executes {
                                        equip(
                                            it.source,
                                            IntegerArgumentType.getInteger(it, "number"),
                                            StringArgumentType.getString(it, "variant"),
                                        )
                                    },
                            ),
                    ),
            )
            .then(
                BodySlot.equippableSlots.fold(commands.literal("clear")) { node, slot ->
                    node.then(commands.literal(slot.serializedName).executes { clear(it.source, slot) })
                }.then(commands.literal("emote").executes { clearEmote(it.source) }),
            )
            .then(
                commands.literal("play")
                    .executes { play(it.source, cosmeticId = null) }
                    .then(
                        commands.argument("number", IntegerArgumentType.integer(1))
                            .suggests { _, builder ->
                                for (id in ownedEmoteIds().sorted()) {
                                    builder.suggest(id)
                                }
                                builder.buildFuture()
                            }
                            .executes { play(it.source, IntegerArgumentType.getInteger(it, "number")) },
                    ),
            )
            .then(commands.literal("stop").executes { stop(it.source) })

    private fun list(source: Source, ownedOnly: Boolean): Int {
        if (Minecraft.getInstance().player != null) {
            PolyPlusClient.refreshCosmeticsIfNeeded()
        }

        val ownedCosmetics = CosmeticCatalog.ownedCosmeticIds()
        val equipped = equippedIds()
        val groups = CosmeticCatalog.cosmeticGroupViews()
            .let { views ->
                if (ownedOnly) views.filter { group -> group.variants.any { it.id in ownedCosmetics } } else views
            }
            .sortedWith(compareBy({ it.type.ordinal }, { commandNumber(it, ownedCosmetics) }))

        val emotes = if (ownedOnly) {
            CosmeticCatalog.ownedEmoteIds().mapNotNull(CosmeticCatalog::getEmoteDefinition)
        } else {
            CosmeticCatalog.allEmoteDefinitions().toList()
        }.sortedBy(CosmeticDefinition::id)

        if (groups.isEmpty() && emotes.isEmpty()) {
            source.sendFeedback(
                (if (ownedOnly) {
                    Component.translatable("polyplus.command.cosmetics.lockerEmpty")
                } else {
                    Component.translatable("polyplus.command.cosmetics.catalogEmpty")
                }).withStyle(ChatFormatting.GRAY),
            )
            return Command.SINGLE_SUCCESS
        }

        if (groups.isNotEmpty()) {
            source.sendFeedback(
                (if (ownedOnly) {
                    Component.translatable("polyplus.command.cosmetics.yourCosmetics")
                } else {
                    Component.translatable("polyplus.command.cosmetics.allCosmetics")
                }).withStyle(ChatFormatting.GRAY),
            )
        }
        for (group in groups) {
            val typeLabel = group.type.name.lowercase()
            source.sendFeedback(
                Component.literal("#${commandNumber(group, ownedCosmetics)} ${group.name} ($typeLabel)")
                    .withStyle(ChatFormatting.GREEN),
            )
            val labels = if (ownedOnly) {
                lockerChips(group, ownedCosmetics, equipped).filter { chip -> chip.pieces.all { it in ownedCosmetics } }
            } else {
                variantChips(group)
            }.map { it.name }
            if (labels.size > 1) {
                source.sendFeedback(
                    Component.literal("  ${labels.joinToString(", ")}")
                        .withStyle(ChatFormatting.GRAY),
                )
            }
        }

        if (emotes.isNotEmpty()) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.emotesHeader")
                    .withStyle(ChatFormatting.GRAY),
            )
            for (emote in emotes) {
                source.sendFeedback(formatDefinition(emote))
            }
        }
        return Command.SINGLE_SUCCESS
    }

    private fun active(source: Source): Int {
        val active = CosmeticCatalog.localEquipped()
        val owned = CosmeticCatalog.ownedCosmeticIds()
        source.sendFeedback(Component.translatable("polyplus.command.cosmetics.activeHeader").withStyle(ChatFormatting.GRAY))
        for (slot in BodySlot.equippableSlots) {
            val id = active.equipped[slot]
            val definition = id?.let(CosmeticCatalog::getCosmeticDefinition)
            val value = when {
                id == null -> null
                definition == null -> I18n.get("polyplus.command.cosmetics.unknownCosmetic")
                else -> "${displayName(definition)} #${CosmeticCatalog.groupContaining(id)?.let { commandNumber(it, owned) } ?: id}"
            }
            source.sendFeedback(formatActiveSlot(slot.labelFor(definition), value))
        }
        val emote = CosmeticCatalog.selectedEmoteId()
        val emoteValue = emote?.let { id -> CosmeticCatalog.getEmoteDefinition(id)?.let { "${displayName(it)} #$id" } ?: I18n.get("polyplus.command.cosmetics.emoteNumber", id) }
        source.sendFeedback(formatActiveSlot(I18n.get("polyplus.command.cosmetics.selectedEmoteLabel"), emoteValue))
        return Command.SINGLE_SUCCESS
    }

    private fun equip(source: Source, number: Int, variant: String?): Int {
        PolyPlusClient.refreshCosmeticsIfNeeded()

        val group = CosmeticCatalog.groupContaining(number)
        if (group == null) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.noCosmetic", number)
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        val owned = CosmeticCatalog.ownedCosmeticIds()
        val target = when (val choice = equipChoice(group, number, variant, owned, equippedIds())) {
            is EquipChoice.Chosen -> choice.chip

            is EquipChoice.NotOwned -> {
                source.sendFeedback(
                    Component.translatable("polyplus.command.cosmetics.notOwnedVariant", choice.variant, group.name)
                        .withStyle(ChatFormatting.RED),
                )
                return Command.SINGLE_SUCCESS
            }

            is EquipChoice.NoSuchVariant -> {
                val options = choice.options.joinToString(", ")
                source.sendFeedback(
                    Component.translatable("polyplus.command.cosmetics.noVariant", group.name, "$variant", options)
                        .withStyle(ChatFormatting.RED),
                )
                return Command.SINGLE_SUCCESS
            }

            EquipChoice.Empty -> {
                source.sendFeedback(
                    Component.translatable("polyplus.command.cosmetics.noVariantToEquip", group.name)
                        .withStyle(ChatFormatting.RED),
                )
                return Command.SINGLE_SUCCESS
            }
        }

        val missing = target.pieces.count { it !in owned }
        if (missing > 0) {
            val message = if (missing < target.pieces.size) {
                Component.translatable("polyplus.command.cosmetics.onlyOneSide", group.name)
            } else {
                Component.translatable("polyplus.command.cosmetics.notInLocker", group.name)
            }
            source.sendFeedback(message.withStyle(ChatFormatting.RED))
            return Command.SINGLE_SUCCESS
        }

        val label = commandLabel(group, target)

        return announce(source, Component.translatable("polyplus.command.cosmetics.equipping", label), Component.translatable("polyplus.command.cosmetics.equipped", label), Component.translatable("polyplus.command.cosmetics.equipFailed", label)) {
            CosmeticService.awaitSkinChangeFor(if (target.sided) target.pieces else listOf(target.id))
            CosmeticService.equipQueue.run {
                if (target.sided) {
                    val members = group.variants.mapTo(HashSet()) { it.id }
                    val worn = CosmeticCatalog.localEquipped().equipped.filterValues { it in members }.keys
                    CosmeticService.equipPieces(target.pieces, worn)
                } else {
                    CosmeticService.equip(target.id)
                }
            }
        }
    }

    private fun commandLabel(group: CosmeticGroupView, chip: CosmeticVariantUi): String {
        val definition = CosmeticCatalog.getCosmeticDefinition(chip.artId)
        val name = definition?.groupName ?: group.name
        val finish = definition?.variantName?.takeIf { it != definition.groupName }
        val hand = when {
            chip.pieces.size > 1 -> I18n.get("polyplus.command.cosmetics.bothHands")
            chip.side == BodySlot.LeftHand -> I18n.get("polyplus.command.cosmetics.leftHand")
            chip.side == BodySlot.RightHand -> I18n.get("polyplus.command.cosmetics.rightHand")
            else -> null
        }
        val details = listOfNotNull(finish, hand)
        return if (details.isEmpty()) name else "$name (${details.joinToString(", ")})"
    }

    /** Reports progress and the outcome of the action on the main thread. */
    private fun announce(
        source: Source,
        pending: MutableComponent,
        success: MutableComponent,
        failure: MutableComponent,
        action: suspend () -> Result<Unit>,
    ): Int {
        source.sendFeedback(pending.copy().withStyle(ChatFormatting.GRAY))

        PolyPlusClient.SCOPE.launch {
            val result = runSuspendCatching { action().getOrThrow() }
            ClientPlatform.runOnMain {
                result.fold(
                    onSuccess = {
                        source.sendFeedback(success.copy().withStyle(ChatFormatting.GREEN))
                    },
                    onFailure = { error ->
                        source.sendFeedback(
                            Component.translatable("polyplus.command.failureWithError", failure, "${error.message}").withStyle(ChatFormatting.RED),
                        )
                    },
                )
            }
        }
        return Command.SINGLE_SUCCESS
    }

    private fun selectEmote(source: Source, emoteId: Int): Int {
        PolyPlusClient.refreshCosmeticsIfNeeded()
        val definition = CosmeticCatalog.getEmoteDefinition(emoteId)
        if (definition == null) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.noEmote", emoteId)
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }
        if (emoteId !in CosmeticCatalog.ownedEmoteIds()) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.notInLocker", displayName(definition))
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        CosmeticCatalog.setSelectedEmote(emoteId)
        source.sendFeedback(
            Component.translatable("polyplus.command.cosmetics.selectedEmote", displayName(definition))
                .withStyle(ChatFormatting.GREEN),
        )
        return Command.SINGLE_SUCCESS
    }

    private fun clear(source: Source, slot: BodySlot): Int {
        val equipped = CosmeticCatalog.localEquipped().equipped[slot]?.let(CosmeticCatalog::getCosmeticDefinition)
        val label = if (slot.namedByCatalogue) slot.labelFor(equipped) else slot.displayName.lowercase()
        return announce(
            source,
            Component.translatable("polyplus.command.cosmetics.clearing", label),
            Component.translatable("polyplus.command.cosmetics.cleared", label),
            Component.translatable("polyplus.command.cosmetics.clearFailed", label),
        ) {
            CosmeticService.equipQueue.run { CosmeticService.clearSlot(slot) }
        }
    }

    private fun clearEmote(source: Source): Int {
        CosmeticService.clearEmote()
        source.sendFeedback(
            Component.translatable("polyplus.command.cosmetics.clearedEmote")
                .withStyle(ChatFormatting.GREEN),
        )
        return Command.SINGLE_SUCCESS
    }

    private fun play(source: Source, cosmeticId: Int?): Int {
        val player = Minecraft.getInstance().player
        if (player == null) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.mustBeInWorldPlay")
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        val id = cosmeticId ?: CosmeticCatalog.selectedEmoteId()
        if (id == null) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.noEmotePicked")
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        if (id !in CosmeticCatalog.ownedEmoteIds()) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.emoteNotInLocker", id)
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        val definition = CosmeticCatalog.getEmoteDefinition(id)
        if (definition?.type != CosmeticType.Emote) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.emoteNotInCatalog", id)
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        val started = EmoteApi.playOwnedEmote(player, id)
        if (started) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.playingEmote", id)
                    .withStyle(ChatFormatting.GREEN),
            )
        } else {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.couldNotPlayEmote", id)
                    .withStyle(ChatFormatting.RED),
            )
        }
        return Command.SINGLE_SUCCESS
    }

    private fun stop(source: Source): Int {
        val player = Minecraft.getInstance().player
        if (player == null) {
            source.sendFeedback(
                Component.translatable("polyplus.command.cosmetics.mustBeInWorldStop")
                    .withStyle(ChatFormatting.RED),
            )
            return Command.SINGLE_SUCCESS
        }

        DuoEmotes.stopAll()
        CosmeticService.stopEmote()
        EmoteApi.stop(player)
        source.sendFeedback(
            Component.translatable("polyplus.command.cosmetics.stoppedEmote")
                .withStyle(ChatFormatting.GREEN),
        )
        return Command.SINGLE_SUCCESS
    }

    private fun equippedIds(): Set<Int> = CosmeticCatalog.localEquipped().ids().toHashSet()

    private fun formatDefinition(definition: CosmeticDefinition): Component =
        Component.literal("#${definition.id} ${displayName(definition)}")
            .withStyle(ChatFormatting.GREEN)

    private fun displayName(definition: CosmeticDefinition): String =
        if (definition.groupName == definition.variantName) definition.name else "${definition.groupName} (${definition.variantName})"

    private fun formatActiveSlot(label: String, value: String?): Component =
        Component.literal("  $label: ")
            .withStyle(ChatFormatting.GRAY)
            .append((if (value != null) Component.literal(value) else Component.translatable("polyplus.command.cosmetics.none")).withStyle(if (value != null) ChatFormatting.GREEN else ChatFormatting.DARK_GRAY))

    private fun ownedEmoteIds(): List<Int> =
        CosmeticCatalog.ownedEmoteIds()
            .mapNotNull(CosmeticCatalog::getEmoteDefinition)
            .map { it.id }
}
