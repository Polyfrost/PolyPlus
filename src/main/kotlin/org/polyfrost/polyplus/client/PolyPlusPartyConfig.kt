package org.polyfrost.polyplus.client

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.gamesocial.SocialMenuSize
import org.polyfrost.polyplus.client.party.HostJoinPolicy
import org.polyfrost.polyplus.client.party.SceneSharing

object PolyPlusPartyConfig : Config(
    "${PolyPlusConstants.ID}-party.json",
    "Party (OneClient)",
    Category.OTHER,
) {
    @Transient
    private val LOGGER = LogManager.getLogger()

    @JvmStatic @Include
    var migratedFromSplitConfigs = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.party.partyShareServer",
        description = "polyplus.config.party.partyShareServer.description",
    )
    var partyShareServer = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.party.partyKeepOwnBackdrop",
        description = "polyplus.config.party.partyKeepOwnBackdrop.description",
    )
    var partyKeepOwnBackdrop = false

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.party.partySceneSharing",
        description = "polyplus.config.party.partySceneSharing.description",
        options = ["polyplus.config.option.ask", "polyplus.config.option.always", "polyplus.config.option.never"],
    )
    var partySceneSharing: SceneSharing = SceneSharing.ASK

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.party.partyHostJoin",
        description = "polyplus.config.party.partyHostJoin.description",
        options = ["polyplus.config.option.ask", "polyplus.config.option.always", "polyplus.config.option.never"],
    )
    var partyHostJoin: HostJoinPolicy = HostJoinPolicy.ASK

    @JvmStatic
    @Switch(
        title = "polyplus.config.party.partyPlayTogetherJoin",
        description = "polyplus.config.party.partyPlayTogetherJoin.description",
    )
    var partyPlayTogetherJoin = true

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.party.socialMenuSize",
        description = "polyplus.config.party.socialMenuSize.description",
        options = ["polyplus.config.option.small", "polyplus.config.option.medium", "polyplus.config.option.large"],
        subcategory = "polyplus.config.subcategory.socialMenu",
    )
    var socialMenuSize: SocialMenuSize = SocialMenuSize.MEDIUM

    @JvmStatic
    @Switch(
        title = "polyplus.config.party.pingsEnabled",
        description = "polyplus.config.party.pingsEnabled.description",
        subcategory = "polyplus.config.subcategory.pings",
    )
    var pingsEnabled = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.party.pingsShowOthers",
        description = "polyplus.config.party.pingsShowOthers.description",
        subcategory = "polyplus.config.subcategory.pings",
    )
    var pingsShowOthers = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.party.pingsSound",
        description = "polyplus.config.party.pingsSound.description",
        subcategory = "polyplus.config.subcategory.pings",
    )
    var pingsSound = true

    @JvmStatic
    @Slider(
        title = "polyplus.config.party.pingMarkerScale",
        description = "polyplus.config.party.pingMarkerScale.description",
        min = 50f,
        max = 200f,
        step = 5f,
        subcategory = "polyplus.config.subcategory.pings",
    )
    var pingMarkerScale = 100f

    @JvmStatic @Include
    var partySceneConsents = ""

    init {
        preload()
        migrateFromSplitConfigs()
    }

    private fun migrateFromSplitConfigs() {
        if (migratedFromSplitConfigs) return
        loadPolyPlusOptions("${PolyPlusConstants.ID}.json", "party", LOGGER, ::loadFrom)
        migratedFromSplitConfigs = true
        save()
    }
}
