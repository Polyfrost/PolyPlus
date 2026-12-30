package org.polyfrost.polyplus.client

import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.polyplus.PolyPlusConstants

object PolyPlusScreensConfig : Config(
    "${PolyPlusConstants.ID}-screens.json",
    "Screens (OneClient)",
    Category.OTHER,
) {
    @JvmStatic
    @Switch(
        title = "polyplus.config.screens.customSettings",
        description = "polyplus.config.screens.customSettings.description",
        subcategory = "polyplus.config.subcategory.screens",
    )
    var customSettings = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.screens.customWorlds",
        description = "polyplus.config.screens.customWorlds.description",
        subcategory = "polyplus.config.subcategory.screens",
    )
    var customWorlds = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.screens.customConnecting",
        description = "polyplus.config.screens.customConnecting.description",
        subcategory = "polyplus.config.subcategory.screens",
    )
    var customConnecting = true

    @JvmStatic
    //? if > 1.8.9 {
    @Switch(
        title = "polyplus.config.screens.customRealms",
        description = "polyplus.config.screens.customRealms.description",
        subcategory = "polyplus.config.subcategory.screens",
    )
    //?} else {
    /*@Include
    *///?}
    var customRealms = true

    @JvmStatic
    //? if = 1.8.9 {
    /*@Switch(
        title = "polyplus.config.screens.modernOptionsLayout",
        description = "polyplus.config.screens.modernOptionsLayout.description",
        subcategory = "polyplus.config.subcategory.screens",
    )
    *///?} else {
    @Include
    //?}
    var modernOptionsLayout = true

    @JvmStatic @Include
    var onboardingAsked = false

    @JvmStatic @Include
    var vanillaHintShows = 0

    init {
        preload()
    }
}
