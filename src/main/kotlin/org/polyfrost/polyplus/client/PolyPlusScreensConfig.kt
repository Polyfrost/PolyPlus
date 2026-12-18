package org.polyfrost.polyplus.client

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Tree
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
        title = "Settings",
        description = "Uses OneClient's settings, controls and resource packs pages.",
        subcategory = "Screens",
    )
    var customSettings = false

    @JvmStatic
    @Switch(
        title = "Create and edit world",
        description = "Uses OneClient's screens for making and editing worlds.",
        subcategory = "Screens",
    )
    var customWorlds = true

    @JvmStatic
    @Switch(
        title = "Connecting",
        description = "Uses OneClient's screens while joining and leaving servers and worlds.",
        subcategory = "Screens",
    )
    var customConnecting = true

    @JvmStatic
    @Switch(
        title = "Hide server address",
        description = "Hides server addresses while joining and in server lists. Same as hideServerAddress in options.txt.",
        subcategory = "Privacy",
    )
    var hideServerAddress = false

    @JvmStatic
    fun applyHideServerAddress(hide: Boolean) {
        hideServerAddress = hide
        val options = Minecraft.getInstance().options ?: return
        if (options.hideServerAddress == hide) return
        options.hideServerAddress = hide
        options.save()
    }

    @JvmStatic
    //? if > 1.8.9 {
    @Switch(
        title = "Realms",
        description = "Uses OneClient's Realms screens.",
        subcategory = "Screens",
    )
    //?} else {
    /*@Include
    *///?}
    var customRealms = true

    @JvmStatic
    //? if = 1.8.9 {
    /*@Switch(
        title = "Modern Options layout",
        description = "Lays out the vanilla Options screen like newer versions do. Turn it off to keep it centered like 1.8.9.",
        subcategory = "Screens",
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
        addCallback<Boolean>("hideServerAddress") {
            if (!ConfigManager.isRebindingProfiles()) applyHideServerAddress(it)
            false
        }
    }

    override fun onInitialized(tree: Tree) {
        Minecraft.getInstance()?.options?.let { hideServerAddress = it.hideServerAddress }
    }
}
