@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui

import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Node
import org.polyfrost.oneconfig.api.config.v1.Properties
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.internal.ui.components.settings.bumpResetEpoch
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.CosmeticVisibility

/**
 * Which OneClient option goes where in OneConfig's Settings
 *
 * An option stays in the config it is declared in, which saves it and has its own card on the Mods page. An option of
 * these configs that is missing here goes to the end of General, so a new one always shows up.
 */
internal object OneClientSettingsLayout {
    private const val MAIN = ""
    private const val COSMETICS = "-cosmetics"
    private const val LOBBY = "-lobby"
    private const val MAIN_MENU = "-mainmenu"
    private const val PARTY = "-party"
    private const val PAUSE = "-pause"
    private const val SCREENS = "-screens"

    private val configs = listOf(MAIN, COSMETICS, LOBBY, MAIN_MENU, PARTY, PAUSE, SCREENS)

    // read by OneConfig as plain names, as they are newer than the OneConfig we compile against
    private const val SECTIONS = "sections"
    private const val FOLDED_SECTIONS = "foldedSections"
    private const val PAIRED_SECTIONS = "pairedSections"
    private const val SETTINGS_PAGE = "settingsPage"

    private const val EVERY_COSMETIC = "allCosmetics"
    private const val ALL_COSMETICS = "All Cosmetics"

    private class Section(val title: String, val options: List<Pair<String, String>>, val folded: Boolean, val paired: Boolean)

    private class PageBuilder {
        val sections = ArrayList<Section>()

        fun section(title: String, vararg options: Pair<String, String>, folded: Boolean = false, paired: Boolean = false) {
            sections += Section(title, options.toList(), folded, paired)
        }

        /** The options [ids] of [config] */
        fun of(config: String, vararg ids: String): Array<Pair<String, String>> = ids.map { config to it }.toTypedArray()
    }

    private fun page(build: PageBuilder.() -> Unit): List<Section> = PageBuilder().apply(build).sections

    private val visibility = listOf(
        "capes", "wings", "gloves", "hats", "boots", "backs", "tails", "shoulders", "auras", "nameplates", "effects", "eventEffects",
    ).map { "${it}Visibility" }

    private val pages: Map<String, List<Section>> = mapOf(
        "general" to page {
            section("Chat and Players", *of(MAIN, "showChatEmoji", "showPolyPlusIndicator"))
            section(
                "Notifications",
                *of(MAIN, "ramAdviceNotifications", "badModWarnings", "packVersionWarnings", "connectionNotifications", "notifyServerSettingChanges"),
            )
            section(
                "Startup and Fixes",
                *of(MAIN, "brandedStartup", "startupTimeNotification", "autoRefreshSession", "disableNarratorWhileMuted", "apiUrl"),
                folded = true,
            )
        },
        "mainmenu" to page {
            section(
                "Look",
                *of(MAIN_MENU, "mainMenu", "swapMainMenuSideColumns", "mainMenuBackground"),
                *of(LOBBY, "lobbyTime", "lobbyEffects", "lobbyReveal", "lobbyVignette", "clockFormat"),
            )
            section(
                "Music",
                *of(LOBBY, "lobbyMusic", "lobbyMusicVolume", "muteAmbienceDuringMedia", "lobbyMusicMuted"),
            )
            section(
                "Buttons",
                *of(
                    MAIN_MENU, "hideMainMenuQuickplay", "hideMainMenuSocial", "hideMainMenuCosmetics", "hideMainMenuRealms",
                    "hideMainMenuHostWorld", "hideMainMenuAltManager", "hideMainMenuModButtons", "hideMainMenuFooter",
                ),
                paired = true,
            )
            section("Screens", *of(SCREENS, "customSettings", "customWorlds", "customConnecting", "customRealms", "modernOptionsLayout"))
            section("Quitting", *of(LOBBY, "quitWithoutConfirmation", "quitClickTwice"))
            section(
                "Backgrounds",
                *of(MAIN_MENU, "panoramaInAllMenus", "customPanorama", "hidePanoramaOverlay", "modernInGameMenus"),
                folded = true,
            )
            section(
                "Scenes and FPS",
                *of(LOBBY, "lobbyCaptureFrequency", "lobbyCaptureView", "sceneCaptureLimit"),
                *of(MAIN_MENU, "mainMenuFpsLimitMode", "mainMenuFpsLimit"),
                folded = true,
            )
            section(
                "Watermark",
                *of(
                    MAIN, "oneClientWindowTitle", "watermarkEnabled", "watermarkPosition", "watermarkScale", "watermarkOffsetX",
                    "watermarkOffsetY", "watermarkAccentColor", "watermarkColor",
                ),
                folded = true,
            )
        },
        "pause" to page {
            section(
                "Look",
                *of(
                    PAUSE, "pauseScreenStyle", "spotlightCameraPan", "flatPausePlayerPreview", "vanillaPausePlayerPanel", "compactPauseMenuPanel",
                    "pauseVignette", "classicOpenAnimation", "classicWidgetCorner", "compactWidgetCorner", "focusLossPauseStyle",
                ),
            )
            section("Behavior", *of(PAUSE, "pauseMediaInMenu", "replacePauseLanButton", "cursorOnQuit"))
        },
        "servers" to page {
            section("Server List and Features", *of(MAIN, "sponsoredServers", "apolloEnabled"))
            section(
                "Lunar Client Features",
                *of(MAIN, "apolloHolograms", "apolloCooldowns", "apolloTimers", "apolloTeamMarkers", "apolloMarkers", "apolloHeightLimit"),
                folded = true,
                paired = true,
            )
        },
        "party" to page {
            section("Joining", *of(PARTY, "partyShareServer", "partyPlayTogetherJoin", "partyLeaderMoveNotices", "partyHostJoin"))
            section(
                "Pings",
                *of(PARTY, "pingsEnabled"),
                *of(MAIN, "pingKeybind"),
                *of(PARTY, "pingsShowOthers", "pingsSound", "pingMarkerScale"),
            )
            section("Party Lobby", *of(PARTY, "partySceneSharing", "partyKeepOwnBackdrop"))
            section("Social Menu", *of(MAIN, "socialsMenuKeybind"), *of(PARTY, "socialMenuSize"))
        },
        "voice" to page {
            section(
                "Party Voice",
                *of(MAIN, "voiceEnabled", "voiceInputMode", "voicePushToTalkKeybind", "voicePushToMuteKeybind", "voiceAutoJoin"),
            )
            section("Volume", *of(MAIN, "voiceInputVolume", "voiceOutputVolume", "voiceProximityRange"))
            section("Keybinds", *of(MAIN, "toggleMuteKeybind", "toggleDeafenKeybind", "joinLeaveVoiceKeybind"))
            section(
                "Soundboard",
                *of(
                    MAIN, "soundboardWheelKeybind", "stopSoundsKeybind", "voiceSoundboardVolume", "voiceSoundboardMonitor",
                    "voiceSoundboardOthers",
                ),
                folded = true,
            )
            section(
                "Microphone Quality",
                *of(
                    MAIN, "voiceNoiseSuppression", "voiceNoiseStrength", "voiceEchoCancellation", "voiceAutoSensitivity",
                    "voiceActivityThreshold",
                ),
                folded = true,
            )
            section("Fixes and Accessibility", *of(MAIN, "voiceAnnounceJoins", "voiceJavaSound", "voiceLinuxRtc"), folded = true)
        },
        "cosmetics" to page {
            section("Who You See", COSMETICS to EVERY_COSMETIC)
            section("By Type", *visibility.map { COSMETICS to it }.toTypedArray(), paired = true)
            section(
                "Movement and Sound",
                *of(COSMETICS, "cosmeticMotion", "cosmeticPhysics", "cosmeticSounds", "petPlay", "nameplateAnimatedNames"),
            )
            section("With Armor", *of(COSMETICS, "hideHeadCosmeticsWithHelmet", "hideFeetCosmeticsWithBoots"))
            section(
                "Emotes and Wardrobe",
                *of(MAIN, "wardrobeKeybind", "emoteWheelKeybind", "stopEmoteKeybind"),
                *of(COSMETICS, "duoEmoteRequests"),
                *of(MAIN, "acceptDuoEmoteKeybind", "declineDuoEmoteKeybind"),
            )
            section("Performance", *of(COSMETICS, "cosmeticDetailDistance", "cosmeticFullDetailPlayers", "nameplateEffects"), folded = true)
        },
        "privacy" to page {
            section("Shared with Polyfrost", *of(MAIN, "performanceTelemetry", "crashReports"))
            section("Online Services", *of(MAIN, "acceptedLegalTerms"))
            section("Party Voice", *of(MAIN, "voiceHideIp"))
        },
    )

    private val placed = pages.values.flatMap { sections -> sections.flatMap { it.options } }.toSet()

    private fun configId(config: String) = "${PolyPlusConstants.ID}$config.json"

    private var everyCosmetic: Pair<Tree, Property<*>>? = null

    /** Lets search open every option on its page of Settings, also after a profile switch, which rebuilds the options */
    fun initialize() {
        mark()
        // a switch can run on another thread, while the configs reload on the UI thread
        ConfigManager.addProfileChangeListener { Platform.screen().runOnUiThread(::mark) }
    }

    fun mark() = pages.keys.forEach { tree(it) }

    fun options(slug: String): List<Node> =
        tree(slug)?.getMetadata<Map<String, List<Node>>>(SECTIONS).orEmpty().values.flatten()

    /** The ids of the configs that save the options on the page [slug] */
    fun configIds(slug: String): Set<String> =
        if (slug == "general") configs.mapTo(LinkedHashSet(), ::configId)
        else pages.getValue(slug).flatMap { it.options }.mapTo(LinkedHashSet()) { configId(it.first) }

    /** The options on the page [slug], or null until the configs are loaded */
    fun tree(slug: String): Tree? {
        // not from ConfigRegistry, which is still empty when the game starts
        val active = ConfigManager.active()
        val trees = configs.mapNotNull { config -> active.get(configId(config))?.let { config to it } }.toMap()
        if (trees.isEmpty()) return null
        val sections = pages.getValue(slug)
        val shown = LinkedHashMap<String, List<Node>>()
        for (section in sections) {
            shown[section.title] = section.options.mapNotNull { (config, id) ->
                val tree = trees[config]
                if (id == EVERY_COSMETIC) tree?.let(::everyCosmetic) else tree?.get(id)
            }
        }
        if (slug == "general") {
            val missing = trees.flatMap { (config, tree) -> tree.map.filterKeys { (config to it) !in placed }.values }
            if (missing.isNotEmpty()) shown["Other"] = missing
        }
        shown.values.flatten().forEach { it.addMetadata(SETTINGS_PAGE, PolyPlusOneConfigIntegration.settingsPageId(slug)) }
        return Tree.tree("${PolyPlusConstants.ID}-settings-$slug").apply {
            addMetadata(SECTIONS, shown)
            addMetadata(FOLDED_SECTIONS, sections.filter { it.folded }.map { it.title }.toSet())
            addMetadata(PAIRED_SECTIONS, sections.filter { it.paired }.map { it.title }.toSet())
        }
    }

    /** Sets who you see for every type of cosmetic at once, and has no value while they differ */
    // the options listed in visibility are all declared as this type
    @Suppress("UNCHECKED_CAST")
    private fun everyCosmetic(tree: Tree): Property<*>? {
        everyCosmetic?.let { (from, option) -> if (from === tree) return option }
        val types = visibility.mapNotNull { tree.getProp(it) as? Property<CosmeticVisibility> }
        val first = types.firstOrNull() ?: return null
        val option = Properties.functional(
            { types.map { it.get() }.distinct().singleOrNull() },
            { value -> types.forEach { it.setAsReferential(value) } },
            EVERY_COSMETIC,
            ALL_COSMETICS,
            "Choose whose cosmetics you can see, or choose for each type below.",
            CosmeticVisibility::class.java,
        )
        first.metadata.orEmpty().filterKeys { it in setOf("visualizer", "options", "default") }.forEach(option::addMetadata)
        types.forEach { type ->
            // the option itself is in no config, which is what search looks through
            type.addMetadata("searchTags", listOf(ALL_COSMETICS))
            type.addCallback {
                bumpResetEpoch(option)
                false
            }
        }
        everyCosmetic = tree to option
        return option
    }
}
