package org.polyfrost.polyplus.client

import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.cosmetics.CosmeticSync
import org.polyfrost.polyplus.client.emotes.duo.DuoEmoteRequests
import org.polyfrost.polyplus.client.emotes.duo.DuoEmotes
import org.polyfrost.polyplus.client.nameplate.NameplateEffects
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.pets.PetPlay
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.UUID

object PolyPlusCosmeticsConfig : Config(
    "${PolyPlusConstants.ID}-cosmetics.json",
    "Cosmetics (OneClient)",
    Category.OTHER,
) {
    @Transient
    private val LOGGER = LogManager.getLogger()

    @JvmStatic @Include
    var migratedFromLegacyConfig = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.cosmetics.hideHeadCosmeticsWithHelmet",
        description = "polyplus.config.cosmetics.hideHeadCosmeticsWithHelmet.description",
    )
    var hideHeadCosmeticsWithHelmet = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.cosmetics.hideFeetCosmeticsWithBoots",
        description = "polyplus.config.cosmetics.hideFeetCosmeticsWithBoots.description",
    )
    var hideFeetCosmeticsWithBoots = true

    @JvmStatic @Include
    var capeOrder = ""

    @JvmStatic @Include
    var disabledCapeProviders = ""

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.cosmeticMotion",
        description = "polyplus.config.cosmetics.cosmeticMotion.description",
        options = ["polyplus.config.option.full", "polyplus.config.option.reduced", "polyplus.config.option.off"],
    )
    var cosmeticMotion: CosmeticMotion = CosmeticMotion.FULL

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.cosmeticSounds",
        description = "polyplus.config.cosmetics.cosmeticSounds.description",
        options = ["polyplus.config.option.off", "polyplus.config.option.own", "polyplus.config.option.everyone"],
    )
    var cosmeticSounds: CosmeticSounds = CosmeticSounds.OWN

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.cosmeticPhysics",
        description = "polyplus.config.cosmetics.cosmeticPhysics.description",
        options = ["polyplus.config.option.on", "polyplus.config.option.ownOnly", "polyplus.config.option.off"],
    )
    var cosmeticPhysics: CosmeticPhysics = CosmeticPhysics.ON

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.petPlay",
        description = "polyplus.config.cosmetics.petPlay.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.off"],
    )
    var petPlay: PetPlay = PetPlay.EVERYONE

    @JvmStatic @Include
    var petInteractions = true

    @JvmStatic @Include
    var migratedPetPlay = false

    @JvmStatic
    @Slider(
        title = "polyplus.config.cosmetics.cosmeticDetailDistance",
        description = "polyplus.config.cosmetics.cosmeticDetailDistance.description",
        min = 0f,
        max = 64f,
        step = 1f,
        subcategory = "polyplus.config.subcategory.detail",
    )
    var cosmeticDetailDistance = 24f

    @JvmStatic
    @Slider(
        title = "polyplus.config.cosmetics.cosmeticFullDetailPlayers",
        description = "polyplus.config.cosmetics.cosmeticFullDetailPlayers.description",
        min = 0f,
        max = 128f,
        step = 1f,
        subcategory = "polyplus.config.subcategory.detail",
    )
    var cosmeticFullDetailPlayers = 32f

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.capesVisibility",
        description = "polyplus.config.cosmetics.capesVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var capesVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.wingsVisibility",
        description = "polyplus.config.cosmetics.wingsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var wingsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.glovesVisibility",
        description = "polyplus.config.cosmetics.glovesVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var glovesVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.hatsVisibility",
        description = "polyplus.config.cosmetics.hatsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var hatsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.bootsVisibility",
        description = "polyplus.config.cosmetics.bootsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var bootsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.backsVisibility",
        description = "polyplus.config.cosmetics.backsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var backsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.tailsVisibility",
        description = "polyplus.config.cosmetics.tailsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var tailsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.shouldersVisibility",
        description = "polyplus.config.cosmetics.shouldersVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var shouldersVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.aurasVisibility",
        description = "polyplus.config.cosmetics.aurasVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var aurasVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.nameplatesVisibility",
        description = "polyplus.config.cosmetics.nameplatesVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var nameplatesVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.effectsVisibility",
        description = "polyplus.config.cosmetics.effectsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var effectsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.eventEffectsVisibility",
        description = "polyplus.config.cosmetics.eventEffectsVisibility.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.option.self", "polyplus.config.option.noOne"],
        subcategory = "polyplus.config.subcategory.visibility",
    )
    var eventEffectsVisibility: CosmeticVisibility = CosmeticVisibility.EVERYONE

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.nameplateEffects",
        description = "polyplus.config.cosmetics.nameplateEffects.description",
        options = ["polyplus.config.option.gpu", "polyplus.config.option.cpu", "polyplus.config.option.off"],
        subcategory = "polyplus.config.subcategory.nameplates",
    )
    var nameplateEffects: NameplateEffects = NameplateEffects.GPU

    @JvmStatic
    @Switch(
        title = "polyplus.config.cosmetics.nameplateAnimatedNames",
        description = "polyplus.config.cosmetics.nameplateAnimatedNames.description",
        subcategory = "polyplus.config.subcategory.nameplates",
    )
    var nameplateAnimatedNames = true

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.cosmetics.duoEmoteRequests",
        description = "polyplus.config.cosmetics.duoEmoteRequests.description",
        options = ["polyplus.config.option.everyone", "polyplus.config.option.friendsOnly", "polyplus.config.cosmetics.duoEmoteRequests.option.noOne"],
        subcategory = "polyplus.config.subcategory.emotes",
    )
    var duoEmoteRequests: DuoEmoteRequests = DuoEmoteRequests.EVERYONE

    @JvmStatic
    fun isVisible(slot: BodySlot, owner: UUID): Boolean = when (visibilityFor(slot)) {
        CosmeticVisibility.EVERYONE -> true
        CosmeticVisibility.FRIENDS -> isSelf(owner) || FriendsRepository.isFriend(owner)
        CosmeticVisibility.SELF -> isSelf(owner)
        CosmeticVisibility.NOBODY -> false
    }

    private fun visibilityFor(slot: BodySlot): CosmeticVisibility = when (slot) {
        BodySlot.Cape -> capesVisibility
        BodySlot.Wings -> wingsVisibility
        BodySlot.LeftHand, BodySlot.RightHand -> glovesVisibility
        BodySlot.Hat -> hatsVisibility
        BodySlot.Boots -> bootsVisibility
        BodySlot.Backpack -> backsVisibility
        BodySlot.Tail -> tailsVisibility
        BodySlot.Shoulder -> shouldersVisibility
        BodySlot.Aura -> aurasVisibility
        BodySlot.Nameplate -> nameplatesVisibility
        BodySlot.EffectA -> effectsVisibility
        BodySlot.EffectB -> eventEffectsVisibility
        BodySlot.Glasses, BodySlot.Pet, BodySlot.Unknown -> CosmeticVisibility.EVERYONE
    }

    private fun isSelf(owner: UUID): Boolean =
        owner == Minecraft.getInstance().player?.uuid ||
            runCatching { ClientPlatform.localPlayerUuid() }.getOrNull() == owner

    init {
        preload()
        migrateFromLegacyConfig()
        migratePetPlay()
        addCallback<DuoEmoteRequests>("duoEmoteRequests") { value ->
            DuoEmotes.onPrivacyPicked(value)
            false
        }
        addCallback<PetPlay>("petPlay") { value ->
            CosmeticSync.syncPetPreferences(value)
            false
        }
    }

    private fun migratePetPlay() {
        if (migratedPetPlay) return
        petPlay = PetPlay.ofSwitch(petInteractions)
        migratedPetPlay = true
        save()
    }

    private fun migrateFromLegacyConfig() {
        if (migratedFromLegacyConfig) return
        loadLegacyPolyPlusOptions("cosmetics", LOGGER, ::loadFrom)
        migratedFromLegacyConfig = true
        save()
    }
}
