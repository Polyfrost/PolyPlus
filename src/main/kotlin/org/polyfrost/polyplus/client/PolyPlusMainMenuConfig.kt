package org.polyfrost.polyplus.client

import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.Property.Display
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.MainMenuBackground
import org.polyfrost.polyplus.client.gui.MenuPanorama
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.utils.ClientPlatform

//? if >= 1.21.11 {
import org.polyfrost.polyplus.client.gui.panorama.CustomPanorama
//?}

private const val MAIN_MENU_FPS_HEADROOM = 60
private const val FALLBACK_MONITOR_REFRESH_RATE = 60
private const val VANILLA_MAIN_MENU_FPS_LIMIT = 60
private const val MAX_CUSTOM_MAIN_MENU_FPS_LIMIT = 260f

object PolyPlusMainMenuConfig : Config(
    "${PolyPlusConstants.ID}-mainmenu.json",
    "Main Menu (OneClient)",
    Category.OTHER,
) {
    @Transient
    private val LOGGER = LogManager.getLogger()

    @JvmStatic @Include
    var migratedFromLegacyConfig = false

    @JvmStatic @Include
    var lastSeenNewsMillis = 0L

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.mainMenu.mainMenu",
        description = "polyplus.config.mainMenu.mainMenu.description",
        options = ["polyplus.config.option.lobby", "polyplus.config.option.oneClientV1", "polyplus.config.option.vanilla"],
    )
    var mainMenu: MainMenuChoice = MainMenuChoice.LOBBY

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuQuickplay",
        description = "polyplus.config.mainMenu.hideMainMenuQuickplay.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuQuickplay = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.swapMainMenuSideColumns",
        description = "polyplus.config.mainMenu.swapMainMenuSideColumns.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var swapMainMenuSideColumns = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuAltManager",
        description = "polyplus.config.mainMenu.hideMainMenuAltManager.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuAltManager = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuSocial",
        description = "polyplus.config.mainMenu.hideMainMenuSocial.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuSocial = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuCosmetics",
        description = "polyplus.config.mainMenu.hideMainMenuCosmetics.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuCosmetics = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuRealms",
        description = "polyplus.config.mainMenu.hideMainMenuRealms.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuRealms = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuHostWorld",
        description = "polyplus.config.mainMenu.hideMainMenuHostWorld.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuHostWorld = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuModButtons",
        description = "polyplus.config.mainMenu.hideMainMenuModButtons.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuModButtons = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hideMainMenuFooter",
        description = "polyplus.config.mainMenu.hideMainMenuFooter.description",
        subcategory = "polyplus.config.subcategory.elements",
    )
    var hideMainMenuFooter = false

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.mainMenu.mainMenuFpsLimitMode",
        description = "polyplus.config.mainMenu.mainMenuFpsLimitMode.description",
        options = ["polyplus.config.option.vanilla60FpsLimit", "polyplus.config.option.smartMonitorRefreshRate60", "polyplus.config.option.custom15260Value"],
        subcategory = "polyplus.config.subcategory.performance",
    )
    var mainMenuFpsLimitMode: MainMenuFpsLimitMode = MainMenuFpsLimitMode.SMART

    @JvmStatic
    @Slider(
        title = "polyplus.config.mainMenu.mainMenuFpsLimit",
        description = "polyplus.config.mainMenu.mainMenuFpsLimit.description",
        min = 15f,
        max = MAX_CUSTOM_MAIN_MENU_FPS_LIMIT,
        step = 5f,
        subcategory = "polyplus.config.subcategory.performance",
    )
    var mainMenuFpsLimit = 260

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.mainMenu.mainMenuBackground",
        description = "polyplus.config.mainMenu.mainMenuBackground.description",
        options = ["polyplus.config.option.polyPlus", "polyplus.config.option.minecraftPanorama", "polyplus.config.option.vanillaPanorama"],
        subcategory = "polyplus.config.subcategory.background",
    )
    var mainMenuBackground: MainMenuBackground = MainMenuBackground.PANORAMA

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.customPanorama",
        description = "polyplus.config.mainMenu.customPanorama.description",
        subcategory = "polyplus.config.subcategory.background",
    )
    var customPanorama = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.hidePanoramaOverlay",
        description = "polyplus.config.mainMenu.hidePanoramaOverlay.description",
        subcategory = "polyplus.config.subcategory.background",
    )
    var hidePanoramaOverlay = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.panoramaInAllMenus",
        description = "polyplus.config.mainMenu.panoramaInAllMenus.description",
        subcategory = "polyplus.config.subcategory.background",
    )
    var panoramaInAllMenus = true

    //? if = 1.8.9 {
    /*@JvmStatic
    @Switch(
        title = "polyplus.config.mainMenu.modernInGameMenus",
        description = "polyplus.config.mainMenu.modernInGameMenus.description",
        subcategory = "polyplus.config.subcategory.background",
    )
    var modernInGameMenus = true
    *///?}

    init {
        PolyPlusPauseConfig.preload()
        PolyPlusLobbyConfig.preload()
        preload()
        migrateFromLegacyConfig()

        addDependency("mainMenuFpsLimit", "Main Menu FPS Limit") {
            if (mainMenuFpsLimitMode == MainMenuFpsLimitMode.CUSTOM) Display.SHOWN else Display.DISABLED
        }

        addDependency("mainMenuBackground", "Main Menu") {
            if (mainMenu == MainMenuChoice.POLYPLUS) Display.SHOWN else Display.DISABLED
        }

        addCallback("mainMenu") {
            if (mainMenu != MainMenuChoice.LOBBY) LobbyScene.stop()
        }

        addDependency("customPanorama", "Custom Panorama is unavailable") {
            if (!customPanoramaSupported()) Display.HIDDEN
            else if (MenuPanorama.vanillaPanorama()) Display.DISABLED
            else Display.SHOWN
        }

        addCallback("customPanorama") {
            //? if >= 1.21.11
            if (customPanorama) CustomPanorama.initialize()
        }

        addDependency("hideMainMenuRealms", "Realms is unavailable") {
            if (realmsSupported()) Display.SHOWN else Display.HIDDEN
        }
    }

    private fun migrateFromLegacyConfig() {
        if (migratedFromLegacyConfig) return
        loadLegacyPolyPlusOptions("main menu", LOGGER, ::loadFrom)
        migratedFromLegacyConfig = true
        save()
    }

    @JvmStatic
    fun customPanoramaSupported(): Boolean =
        //? if >= 1.21.11 {
        CustomPanorama.isAvailable()
        //?} else {
        /*false
        *///?}

    @JvmStatic
    fun realmsSupported(): Boolean =
        //? if > 1.8.9 {
        runCatching { Minecraft.getInstance().allowsRealms() }.getOrDefault(false)
        //?} else {
        /*false // Realms isn't usable on 1.8.9
        *///?}

    @JvmStatic
    fun defaultMainMenuFpsLimit(): Int {
        val fallback = FALLBACK_MONITOR_REFRESH_RATE + MAIN_MENU_FPS_HEADROOM
        return runCatching {
            val refreshRate = ClientPlatform.monitorRefreshRate()
            if (refreshRate > 0) refreshRate + MAIN_MENU_FPS_HEADROOM else fallback
        }.getOrDefault(fallback)
    }

    @JvmStatic
    fun activeMainMenuFpsLimit(): Int =
        when (mainMenuFpsLimitMode) {
            MainMenuFpsLimitMode.VANILLA -> VANILLA_MAIN_MENU_FPS_LIMIT
            MainMenuFpsLimitMode.SMART -> defaultMainMenuFpsLimit()
            MainMenuFpsLimitMode.CUSTOM -> mainMenuFpsLimit
        }
}

enum class MainMenuChoice {
    LOBBY,
    POLYPLUS,
    VANILLA,
}
