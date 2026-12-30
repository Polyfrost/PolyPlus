package org.polyfrost.polyplus.client

import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.Tree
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

private val SHOWN_AS_OPPOSITE = listOf(
    "hideMainMenuQuickplay", "hideMainMenuAltManager", "hideMainMenuSocial", "hideMainMenuCosmetics", "hideMainMenuRealms",
    "hideMainMenuHostWorld", "hideMainMenuModButtons", "hideMainMenuFooter",
)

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
        title = "Main Menu Style",
        description = "Choose which main menu the game starts on.",
        options = ["Lobby", "OneClient v1", "Vanilla"],
    )
    var mainMenu: MainMenuChoice = MainMenuChoice.LOBBY

    @JvmStatic
    @Switch(
        title = "Show Quickplay",
        description = "Show the Quickplay recent servers panel in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuQuickplay = false

    @JvmStatic
    @Switch(
        title = "Swap Quickplay and Player Preview",
        description = "Show Quickplay on the right and your player preview on the left in the OneClient v1 main menu.",
        subcategory = "Elements",
    )
    var swapMainMenuSideColumns = false

    @JvmStatic
    @Switch(
        title = "Show Alt Manager",
        description = "Show the account/alt manager in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuAltManager = false

    @JvmStatic
    @Switch(
        title = "Show Social Button",
        description = "Show the Social tab in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuSocial = false

    @JvmStatic
    @Switch(
        title = "Show Wardrobe Button",
        description = "Show the Wardrobe tab in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuCosmetics = false

    @JvmStatic
    @Switch(
        title = "Show Realms Button",
        description = "Show the Realms button in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuRealms = false

    @JvmStatic
    @Switch(
        title = "Show Host World Button",
        description = "Show the Host World button in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuHostWorld = false

    @JvmStatic
    @Switch(
        title = "Show Mod Buttons",
        description = "Show the buttons for supported mods in the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuModButtons = false

    @JvmStatic
    @Switch(
        title = "Show Footer",
        description = "Show the footer row at the bottom of the lobby.",
        subcategory = "Elements",
    )
    var hideMainMenuFooter = false

    @JvmStatic
    @Dropdown(
        title = "Main Menu FPS Limit",
        description = "Choose how the lobby frame cap is selected.",
        options = ["Vanilla (60 FPS limit)", "Smart (monitor refresh rate + 60)", "Custom (15-260 value)"],
        subcategory = "Performance",
    )
    var mainMenuFpsLimitMode: MainMenuFpsLimitMode = MainMenuFpsLimitMode.SMART

    @JvmStatic
    @Slider(
        title = "Custom Main Menu FPS Limit",
        description = "Frame cap used when Main Menu FPS Limit is set to Custom.",
        min = 15f,
        max = MAX_CUSTOM_MAIN_MENU_FPS_LIMIT,
        step = 5f,
        subcategory = "Performance",
    )
    var mainMenuFpsLimit = 260

    @JvmStatic
    @Dropdown(
        title = "Menu Backdrop",
        description = "Choose what appears behind the OneClient v1 main menu.",
        options = ["PolyPlus", "Minecraft Panorama", "Vanilla Panorama"],
        subcategory = "Background",
    )
    var mainMenuBackground: MainMenuBackground = MainMenuBackground.PANORAMA

    @JvmStatic
    @Switch(
        title = "Use OneClient's Panorama",
        description = "Use OneClient's panorama instead of the vanilla Minecraft one.",
        subcategory = "Background",
    )
    var customPanorama = true

    @JvmStatic
    @Switch(
        title = "Hide Panorama Overlay",
        description = "Remove the blue glow and darkening drawn on top of the panorama.",
        subcategory = "Background",
    )
    var hidePanoramaOverlay = false

    @JvmStatic
    @Switch(
        title = "Panorama In All Menus",
        description = "Keep the panorama behind every menu (settings, multiplayer, singleplayer, etc.) instead of the dirt background.",
        subcategory = "Background",
    )
    var panoramaInAllMenus = true

    //? if = 1.8.9 {
    /*@JvmStatic
    @Switch(
        title = "Flat In-Game Menu Background",
        description = "Use a flat darkened background behind in-game menus instead of the dark gradient and dirt.",
        subcategory = "Background",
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

        addDependency("mainMenuBackground", "Main Menu Style") {
            if (mainMenu == MainMenuChoice.POLYPLUS) Display.SHOWN else Display.DISABLED
        }

        addCallback("mainMenu") {
            if (mainMenu != MainMenuChoice.LOBBY) LobbyScene.stop()
        }

        addDependency("customPanorama", "OneClient's Panorama is unavailable") {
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

    // runs again when a profile switch rebuilds the options
    override fun onInitialized(tree: Tree) {
        // saved as "hide" since before they were shown as "show"
        for (option in SHOWN_AS_OPPOSITE) tree.getProp(option)?.addMetadata("inverted", true)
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
