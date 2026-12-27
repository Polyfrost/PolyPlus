package org.polyfrost.polyplus.client

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.internal.OneConfigConfig
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.widgets.ClockFormat
import org.polyfrost.polyplus.client.gui.widgets.WidgetMigration
import org.polyfrost.polyplus.client.lobby.LobbyCaptureFrequency
import org.polyfrost.polyplus.client.lobby.LobbyCaptureView
import org.polyfrost.polyplus.client.lobby.LobbyEffects
import org.polyfrost.polyplus.client.lobby.LobbyMusic
import org.polyfrost.polyplus.client.lobby.LobbyReveal
import org.polyfrost.polyplus.client.lobby.LobbySceneStore
import org.polyfrost.polyplus.client.lobby.LobbyTime
import org.polyfrost.polyplus.client.media.SystemMedia
import kotlin.math.roundToInt

object PolyPlusLobbyConfig : Config(
    "${PolyPlusConstants.ID}-lobby.json",
    "Lobby (OneClient)",
    Category.OTHER,
) {
    @Transient
    private val LOGGER = LogManager.getLogger()

    @JvmStatic @Include
    var migratedFromSplitConfigs = false

    @JvmStatic @Include
    var serverListView = false

    @JvmStatic @Include
    var tourSeen = false

    @JvmStatic @Include
    var playSource = "Multiplayer"

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.lobbyReveal",
        description = "polyplus.config.lobby.lobbyReveal.description",
        options = ["polyplus.config.option.random", "polyplus.config.option.wave", "polyplus.config.option.focusPull", "polyplus.config.option.firstLight"],
    )
    var lobbyReveal: LobbyReveal = LobbyReveal.RANDOM

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.lobbyTime",
        description = "polyplus.config.lobby.lobbyTime.description",
        options = ["polyplus.config.option.asCaptured", "polyplus.config.option.matchTheme", "polyplus.config.option.realTime", "polyplus.config.option.day", "polyplus.config.option.sunset", "polyplus.config.option.night"],
    )
    var lobbyTime: LobbyTime = LobbyTime.CAPTURED

    @JvmStatic
    @Switch(
        title = "polyplus.config.lobby.lobbyVignette",
        description = "polyplus.config.lobby.lobbyVignette.description",
    )
    var lobbyVignette = true

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.lobbyEffects",
        description = "polyplus.config.lobby.lobbyEffects.description",
        options = ["polyplus.config.option.auto", "polyplus.config.option.full", "polyplus.config.option.reduced", "polyplus.config.option.off"],
    )
    var lobbyEffects: LobbyEffects = LobbyEffects.AUTO

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.lobbyMusic",
        description = "polyplus.config.lobby.lobbyMusic.description",
        options = ["polyplus.config.option.matchScene", "polyplus.config.option.day", "polyplus.config.option.night", "polyplus.config.option.sunset", "polyplus.config.option.aurora", "polyplus.config.option.home", "polyplus.config.option.cave", "polyplus.config.option.nether", "polyplus.config.option.theEnd", "polyplus.config.option.minecraftMusic", "polyplus.config.option.off"],
    )
    var lobbyMusic: LobbyMusic = LobbyMusic.MATCH_SCENE

    @JvmStatic
    @Slider(
        title = "polyplus.config.lobby.lobbyMusicVolume",
        description = "polyplus.config.lobby.lobbyMusicVolume.description",
        min = 0f,
        max = 100f,
        step = 5f,
    )
    var lobbyMusicVolume = 100f

    @JvmStatic @Include
    var lobbyMusicVolumeInherited = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.lobby.lobbyMusicMuted",
        description = "polyplus.config.lobby.lobbyMusicMuted.description",
    )
    var lobbyMusicMuted = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.lobby.muteLobbyMusicUnfocused",
        description = "polyplus.config.lobby.muteLobbyMusicUnfocused.description",
    )
    var muteLobbyMusicUnfocused = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.lobby.muteAmbienceDuringMedia",
        description = "polyplus.config.lobby.muteAmbienceDuringMedia.description",
    )
    var muteAmbienceDuringMedia = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.lobby.quitWithoutConfirmation",
        description = "polyplus.config.lobby.quitWithoutConfirmation.description",
        subcategory = "polyplus.config.subcategory.quitButton",
    )
    var quitWithoutConfirmation = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.lobby.quitClickTwice",
        description = "polyplus.config.lobby.quitClickTwice.description",
        subcategory = "polyplus.config.subcategory.quitButton",
    )
    var quitClickTwice = false

    @JvmStatic @Include
    var lobbyMediaWidget = true

    @JvmStatic @Include
    var lobbyMediaWidgetSize: LobbyMediaSize = LobbyMediaSize.COMPACT

    @JvmStatic @Include
    var lobbyWidgets = ""

    @JvmStatic @Include
    var lobbyWidgetOrder = ""

    @JvmStatic @Include
    var widgetsMigrated = false

    @JvmStatic @Include
    var performanceWidgetDefaultApplied = false

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.clockFormat",
        description = "polyplus.config.lobby.clockFormat.description",
        options = ["polyplus.config.option.automatic", "polyplus.config.option.12Hour", "polyplus.config.option.24Hour"],
    )
    var clockFormat: ClockFormat = ClockFormat.AUTOMATIC

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.lobbyCaptureFrequency",
        description = "polyplus.config.lobby.lobbyCaptureFrequency.description",
        options = ["polyplus.config.option.often", "polyplus.config.option.normal", "polyplus.config.option.rarely", "polyplus.config.option.off"],
    )
    var lobbyCaptureFrequency: LobbyCaptureFrequency = LobbyCaptureFrequency.NORMAL

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.lobby.lobbyCaptureView",
        description = "polyplus.config.lobby.lobbyCaptureView.description",
        options = ["polyplus.config.option.best", "polyplus.config.option.random"],
    )
    var lobbyCaptureView: LobbyCaptureView = LobbyCaptureView.BEST

    @JvmStatic
    @Slider(
        title = "polyplus.config.lobby.sceneCaptureLimit",
        description = "polyplus.config.lobby.sceneCaptureLimit.description",
        min = 0f,
        max = 100f,
        step = 5f,
    )
    var sceneCaptureLimit = 0f

    init {
        preload()
        migrateFromSplitConfigs()
        migrateWidgets()
        hidePerformanceWidgetByDefault()
        LobbySceneStore.captureLimit = sceneCaptureLimit.roundToInt()
        addCallback("sceneCaptureLimit") { LobbySceneStore.captureLimit = sceneCaptureLimit.roundToInt() }
        hideIf("lobbyMusicVolume") { lobbyMusic == LobbyMusic.OFF || lobbyMusic == LobbyMusic.MINECRAFT }
        hideIf("muteLobbyMusicUnfocused") { lobbyMusic == LobbyMusic.OFF || lobbyMusic == LobbyMusic.MINECRAFT }
        hideIf("quitClickTwice") { quitWithoutConfirmation }
        hideIf("muteAmbienceDuringMedia") { !SystemMedia.supported() }
        inheritMusicVolume()
    }

    fun inheritMusicVolume() {
        if (lobbyMusicVolumeInherited || OneConfigConfig.INSTANCE?.getTree() == null) return
        lobbyMusicVolume = if (OneConfigConfig.enableUIAmbience) OneConfigConfig.uiAmbienceVolume.coerceIn(0f, 100f) else 0f
        lobbyMusicVolumeInherited = true
        save()
    }

    private fun migrateFromSplitConfigs() {
        if (migratedFromSplitConfigs) return
        loadPolyPlusOptions("${PolyPlusConstants.ID}.json", "lobby", LOGGER, ::loadFrom)
        loadPolyPlusOptions("${PolyPlusConstants.ID}-mainmenu.json", "lobby", LOGGER, ::loadFrom)
        migratedFromSplitConfigs = true
        save()
    }

    private fun migrateWidgets() {
        if (widgetsMigrated) return
        lobbyWidgets = WidgetMigration.lobby(lobbyWidgets, lobbyMediaWidget)
        widgetsMigrated = true
        save()
    }

    private fun hidePerformanceWidgetByDefault() {
        if (performanceWidgetDefaultApplied) return
        if (lobbyWidgetOrder.isEmpty()) lobbyWidgets = WidgetMigration.withoutPerformance(lobbyWidgets)
        performanceWidgetDefaultApplied = true
        save()
    }
}

enum class LobbyMediaSize(private val label: String) {
    COMPACT("Compact"),
    LARGE("Large");

    override fun toString(): String = label
}
