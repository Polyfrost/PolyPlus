package org.polyfrost.polyplus.client

import com.mojang.blaze3d.platform.InputConstants
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeyModifiers
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.polyplus.BackendUrl
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.emotes.EmoteWheelKeybind
import org.polyfrost.polyplus.client.emotes.duo.DuoEmotes
import org.polyfrost.polyplus.client.featured.FeaturedServers
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.gui.ClientWatermark
import org.polyfrost.polyplus.client.gui.PolyPlusOneConfigIntegration
import org.polyfrost.polyplus.client.network.eos.EosRtcSupport
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.party.VoiceAnnouncer
import org.polyfrost.polyplus.client.party.VoiceInputMode
import org.polyfrost.polyplus.client.party.soundboard.Soundboard
import org.polyfrost.polyplus.client.party.soundboard.SoundboardKeybind
import org.polyfrost.polyplus.client.ping.PingInput
import org.polyfrost.polyplus.client.privacy.PrivacyEnforcement
import org.polyfrost.polyplus.client.social.SocialOverlay
import java.nio.file.Files
import java.nio.file.Path

object PolyPlusConfig : Config("${PolyPlusConstants.ID}.json", "${PolyPlusConstants.NAME} (OneClient)", Category.OTHER) {
    @Transient
    private val LOGGER = LogManager.getLogger()

    @JvmStatic @Include
    var defaultSettingsApplied = false

    @JvmStatic @Include
    var appliedDefaults = ""

    @JvmStatic @Include
    var modOrderSeed = ""

    @JvmStatic @Include
    var pylonRawInput: Boolean? = null

    @JvmStatic @Include
    var alphabeticalModOrder = false

    @JvmStatic @Include
    var modSortModeSynced = false

    @JvmStatic @Include
    var onboardingCompleted = false

    @JvmStatic @Include
    var onboardingFeaturesApplied = false

    @JvmStatic @Include
    var onboardingSprintApplied = false

    @JvmStatic @Include
    var onboardingPolyBlurApplied = false

    @JvmStatic @Include
    var onboardingModSettingsVersion = 0

    @JvmStatic @Include
    var onboardingAnsweredCards = mutableListOf<String>()

    @JvmStatic @Include
    var adaptiveBlurApplied = false

    @JvmStatic @Include
    var animatiumItemPositionReset = false

    @JvmStatic @Include
    var itemPhysicDefaultApplied = false

    @JvmStatic @Include
    var jvmAdviceShownAt = 0L

    @JvmStatic @Include
    var ignoredBadMods = ""

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.ramAdviceNotifications",
        description = "polyplus.config.main.ramAdviceNotifications.description",
    )
    var ramAdviceNotifications = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.performanceTelemetry",
        description = "polyplus.config.main.performanceTelemetry.description",
    )
    var performanceTelemetry = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.badModWarnings",
        description = "polyplus.config.main.badModWarnings.description",
    )
    var badModWarnings = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.brandedStartup",
        description = "polyplus.config.main.brandedStartup.description",
    )
    var brandedStartup = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.startupTimeNotification",
        description = "polyplus.config.main.startupTimeNotification.description",
    )
    var startupTimeNotification = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.connectionNotifications",
        description = "polyplus.config.main.connectionNotifications.description",
    )
    @Volatile
    var connectionNotifications = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.packVersionWarnings",
        description = "polyplus.config.main.packVersionWarnings.description",
    )
    var packVersionWarnings = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.oneConfigSection",
        description = "polyplus.config.main.oneConfigSection.description",
    )
    var oneConfigSection = true

    @JvmStatic @Include
    var vanillaOfferDismissed = false

    @JvmStatic @Include
    var watermarkAsked = false

    @JvmStatic @Include
    var hudFirstAsked = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.watermarkEnabled",
        description = "polyplus.config.main.watermarkEnabled.description",
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkEnabled = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.oneClientWindowTitle",
        description = "polyplus.config.main.oneClientWindowTitle.description",
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var oneClientWindowTitle = true

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.main.watermarkPosition",
        description = "polyplus.config.main.watermarkPosition.description",
        options = [
            "polyplus.config.option.topLeft", "polyplus.config.option.topRight", "polyplus.config.option.bottomLeft", "polyplus.config.option.bottomRight",
            "polyplus.config.option.topCenter", "polyplus.config.option.bottomCenter", "polyplus.config.option.leftCenter", "polyplus.config.option.rightCenter",
        ],
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkPosition = ClientWatermark.POSITION_BOTTOM_RIGHT

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.watermarkScale",
        description = "polyplus.config.main.watermarkScale.description",
        min = 50f,
        max = 400f,
        step = 5f,
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkScale = 100f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.watermarkOffsetX",
        description = "polyplus.config.main.watermarkOffsetX.description",
        min = 0f,
        max = 200f,
        step = 1f,
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkOffsetX = 6f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.watermarkOffsetY",
        description = "polyplus.config.main.watermarkOffsetY.description",
        min = 0f,
        max = 200f,
        step = 1f,
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkOffsetY = 6f

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.watermarkAccentColor",
        description = "polyplus.config.main.watermarkAccentColor.description",
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkAccentColor = true

    @JvmStatic
    @Color(
        title = "polyplus.config.main.watermarkColor",
        description = "polyplus.config.main.watermarkColor.description",
        subcategory = "polyplus.config.subcategory.watermark",
    )
    var watermarkColor: PolyColor = PolyColor.WHITE

    @JvmStatic @Include
    var dynamicFov = true

    @JvmStatic @Include
    var onboardingLightTheme = false

    @JvmStatic @Include
    var onboardingUiStyle = 0

    @JvmStatic @Include
    var onboardingToggleSprint = true

    @JvmStatic @Include
    var onboardingMotionBlurMode = -1

    @JvmStatic @Include
    var onboardingMotionBlur = 3

    @JvmStatic @Include
    var onboardingGuiScale = 0

    @JvmStatic @Include
    var onboardingBetterGrassMode = 0

    @JvmStatic @Include
    var onboardingBetterGrassSettled = false

    @JvmStatic @Include
    var onboardingFireOverlayHeight = 0.0

    @JvmStatic @Include
    var onboardingFireOverlayOpacity = OnboardingFeatures.FIRE_OPACITY_VANILLA

    @JvmStatic @Include
    var onboardingShieldHeight = 0f

    @JvmStatic @Include
    var onboardingFireOverlaySettled = false

    @JvmStatic @Include
    var onboardingShieldHeightSettled = false

    @JvmStatic @Include
    var onboardingHorseOpacity = 100f

    @JvmStatic @Include
    var onboardingMountOpacitySettled = false

    @JvmStatic @Include
    var onboardingWaveyCapes = false

    @JvmStatic @Include
    var onboardingWaveyCapesSettled = false

    @JvmStatic @Include
    var onboardingSkinLayers = false

    @JvmStatic @Include
    var onboardingSkinLayersSettled = false

    @JvmStatic @Include
    var onboardingDynamicLightsMode = 0

    @JvmStatic @Include
    var onboardingDynamicLightsSettled = false

    @JvmStatic @Include
    var onboardingGuidesShown = 0

    @JvmStatic @Include
    var onboardingGammaEnabled = false

    @JvmStatic @Include
    var onboardingGamma = 1500f

    @JvmStatic @Include
    var onboardingGammaSmooth = true

    @JvmStatic @Include
    var onboardingGammaSettled = false

    @JvmStatic @Include
    var onboardingBlockHighlightConfig = ""

    @JvmStatic @Include
    var onboardingBlockHighlightSettled = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.notifyServerSettingChanges",
        description = "polyplus.config.main.notifyServerSettingChanges.description",
        category = "polyplus.config.category.multiplayer",
    )
    var notifyServerSettingChanges = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.sponsoredServers",
        description = "polyplus.config.main.sponsoredServers.description",
        category = "polyplus.config.category.multiplayer",
    )
    @Volatile
    var sponsoredServers = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloEnabled",
        description = "polyplus.config.main.apolloEnabled.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloEnabled = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloHolograms",
        description = "polyplus.config.main.apolloHolograms.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloHolograms = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloCooldowns",
        description = "polyplus.config.main.apolloCooldowns.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloCooldowns = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloTimers",
        description = "polyplus.config.main.apolloTimers.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloTimers = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloTeamMarkers",
        description = "polyplus.config.main.apolloTeamMarkers.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloTeamMarkers = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloMarkers",
        description = "polyplus.config.main.apolloMarkers.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloMarkers = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.apolloHeightLimit",
        description = "polyplus.config.main.apolloHeightLimit.description",
        category = "polyplus.config.category.multiplayer",
    )
    var apolloHeightLimit = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.showPolyPlusIndicator",
        description = "polyplus.config.main.showPolyPlusIndicator.description",
    )
    var showPolyPlusIndicator = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.showChatEmoji",
        description = "polyplus.config.main.showChatEmoji.description",
    )
    var showChatEmoji = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.disableNarratorWhileMuted",
        description = "polyplus.config.main.disableNarratorWhileMuted.description",
    )
    var disableNarratorWhileMuted = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.autoRefreshSession",
        description = "polyplus.config.main.autoRefreshSession.description",
    )
    var autoRefreshSession = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceEnabled",
        description = "polyplus.config.main.voiceEnabled.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceEnabled = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceAutoJoin",
        description = "polyplus.config.main.voiceAutoJoin.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceAutoJoin = false

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.main.voiceInputMode",
        description = "polyplus.config.main.voiceInputMode.description",
        options = ["polyplus.config.option.voiceActivity", "polyplus.config.option.pushToTalk", "polyplus.config.option.pushToMute"],
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceInputMode: VoiceInputMode = VoiceInputMode.VOICE_ACTIVITY

    @Keybind(
        title = "polyplus.config.main.voicePushToTalkKeybind",
        description = "polyplus.config.main.voicePushToTalkKeybind.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voicePushToTalkKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_V), null, KeyModifiers.NONE, 0L) { state ->
        PartyVoice.onPushToTalk(state)
        true
    }

    @Keybind(
        title = "polyplus.config.main.voicePushToMuteKeybind",
        description = "polyplus.config.main.voicePushToMuteKeybind.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voicePushToMuteKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        PartyVoice.onPushToMute(state)
        true
    }

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceAutoSensitivity",
        description = "polyplus.config.main.voiceAutoSensitivity.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceAutoSensitivity = true

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceActivityThreshold",
        description = "polyplus.config.main.voiceActivityThreshold.description",
        min = 0f,
        max = 100f,
        step = 1f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceActivityThreshold = 50f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceInputVolume",
        description = "polyplus.config.main.voiceInputVolume.description",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceInputVolume = 100f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceOutputVolume",
        description = "polyplus.config.main.voiceOutputVolume.description",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceOutputVolume = 100f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceProximityRange",
        description = "polyplus.config.main.voiceProximityRange.description",
        min = 16f,
        max = 128f,
        step = 1f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceProximityRange = 48f

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceJavaSound",
        description = "polyplus.config.main.voiceJavaSound.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceJavaSound = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceLinuxRtc",
        description = "polyplus.config.main.voiceLinuxRtc.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceLinuxRtc = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceHideIp",
        description = "polyplus.config.main.voiceHideIp.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceHideIp = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceNoiseSuppression",
        description = "polyplus.config.main.voiceNoiseSuppression.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceNoiseSuppression = true

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceNoiseStrength",
        description = "polyplus.config.main.voiceNoiseStrength.description",
        min = 0f,
        max = 100f,
        step = 5f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceNoiseStrength = 100f

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceEchoCancellation",
        description = "polyplus.config.main.voiceEchoCancellation.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceEchoCancellation = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.voiceAnnounceJoins",
        description = "polyplus.config.main.voiceAnnounceJoins.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.voice",
    )
    var voiceAnnounceJoins = false

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceSoundboardVolume",
        description = "polyplus.config.main.voiceSoundboardVolume.description",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.soundboard",
    )
    var voiceSoundboardVolume = 100f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceSoundboardMonitor",
        description = "polyplus.config.main.voiceSoundboardMonitor.description",
        min = 0f,
        max = 100f,
        step = 5f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.soundboard",
    )
    var voiceSoundboardMonitor = 60f

    @JvmStatic
    @Slider(
        title = "polyplus.config.main.voiceSoundboardOthers",
        description = "polyplus.config.main.voiceSoundboardOthers.description",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.soundboard",
    )
    var voiceSoundboardOthers = 100f

    @Keybind(
        title = "polyplus.config.main.soundboardWheelKeybind",
        description = "polyplus.config.main.soundboardWheelKeybind.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.soundboard",
    )
    var soundboardWheelKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        SoundboardKeybind.onKeybindState(state)
        true
    }

    @Keybind(
        title = "polyplus.config.main.stopSoundsKeybind",
        description = "polyplus.config.main.stopSoundsKeybind.description",
        category = "polyplus.config.category.multiplayer",
        subcategory = "polyplus.config.subcategory.soundboard",
    )
    var stopSoundsKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) Soundboard.stopAll()
        true
    }

    @JvmStatic @Include
    var voiceSoundVolumes = ""

    @JvmStatic @Include
    var voiceSoundFavorites = ""

    @JvmStatic @Include
    var voiceSensitivityMigrated = false

    @JvmStatic @Include
    var socialsKeybindMigrated = false

    @JvmStatic @Include
    var voiceSoundMemberVolumes = ""

    @JvmStatic @Include
    var voiceSoundMemberMutes = ""

    @JvmStatic @Include
    var voiceInputDevice = ""

    @JvmStatic @Include
    var voiceOutputDevice = ""

    @JvmStatic @Include
    var voiceNoticeAccepted = false

    @JvmStatic @Include
    var voiceMemberVolumes = ""

    @JvmStatic @Include
    var voiceMemberMutes = ""

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.acceptedLegalTerms",
        description = "polyplus.config.main.acceptedLegalTerms.description",
        category = "polyplus.config.category.privacy",
    )
    var acceptedLegalTerms = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.main.crashReports",
        description = "polyplus.config.main.crashReports.description",
        category = "polyplus.config.category.privacy",
    )
    var crashReports = true

    @Keybind(
        title = "polyplus.config.main.socialsMenuKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.socialsMenuKeybind.description",
    )
    var socialsMenuKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_K), null, KeyModifiers.SHIFT, 0L) { state ->
        if (state) {
            SocialOverlay.toggle()
        }
        true
    }

    @Keybind(
        title = "polyplus.config.main.emoteWheelKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.emoteWheelKeybind.description",
    )
    var emoteWheelKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        EmoteWheelKeybind.onKeybindState(state)
        true
    }

    @Keybind(
        title = "polyplus.config.main.stopEmoteKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.stopEmoteKeybind.description",
    )
    var stopEmoteKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        DuoEmotes.onStopKey(state)
        true
    }

    @Keybind(
        title = "polyplus.config.main.acceptDuoEmoteKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.acceptDuoEmoteKeybind.description",
    )
    var acceptDuoEmoteKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_Y), null, KeyModifiers.NONE, 0L) { state ->
        DuoEmotes.onAcceptKey(state)
        true
    }

    @Keybind(
        title = "polyplus.config.main.declineDuoEmoteKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.declineDuoEmoteKeybind.description",
    )
    var declineDuoEmoteKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_N), null, KeyModifiers.NONE, 0L) { state ->
        DuoEmotes.onDeclineKey(state)
        true
    }

    @Keybind(
        title = "polyplus.config.main.wardrobeKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.wardrobeKeybind.description",
    )
    var wardrobeKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PolyPlusOneConfigIntegration.openCosmeticsFromKeybind()
        }
        true
    }

    @Keybind(
        title = "polyplus.config.main.toggleMuteKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.toggleMuteKeybind.description",
    )
    var toggleMuteKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PartyVoice.onToggleMuteKey()
        }
        true
    }

    @Keybind(
        title = "polyplus.config.main.toggleDeafenKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.toggleDeafenKeybind.description",
    )
    var toggleDeafenKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PartyVoice.onToggleDeafenKey()
        }
        true
    }

    @Keybind(
        title = "polyplus.config.main.joinLeaveVoiceKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.joinLeaveVoiceKeybind.description",
    )
    var joinLeaveVoiceKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PartyVoice.onJoinLeaveKey()
        }
        true
    }

    @Keybind(
        title = "polyplus.config.main.pingKeybind",
        subcategory = "polyplus.config.subcategory.keybinds",
        description = "polyplus.config.main.pingKeybind.description",
    )
    var pingKeybind = OneConfigKeybind(null, intArrayOf(InputConstants.MOUSE_BUTTON_MIDDLE), KeyModifiers.NONE, 0L) { state ->
        PingInput.onKeybindState(state)
        true
    }

    @Dropdown(title = "polyplus.config.main.apiUrl", description = "polyplus.config.main.apiUrl.description")
    var apiUrl: BackendUrl = BackendUrl.PRODUCTION
        get() = when {
            PolyPlusConstants.IS_DEV_ENV -> field
            PolyPlusConstants.IS_TESTER -> BackendUrl.STAGING
            else -> BackendUrl.PRODUCTION
        }

    init {
        hideIf("apiUrl") { !PolyPlusConstants.IS_DEV_ENV }

        for (option in listOf("watermarkPosition", "watermarkScale", "watermarkAccentColor")) {
            hideIf(option) { !watermarkEnabled }
        }
        hideIf("watermarkOffsetX") {
            !watermarkEnabled ||
                watermarkPosition == ClientWatermark.POSITION_TOP_CENTER ||
                watermarkPosition == ClientWatermark.POSITION_BOTTOM_CENTER
        }
        hideIf("watermarkOffsetY") {
            !watermarkEnabled ||
                watermarkPosition == ClientWatermark.POSITION_LEFT_CENTER ||
                watermarkPosition == ClientWatermark.POSITION_RIGHT_CENTER
        }
        hideIf("watermarkColor") { !watermarkEnabled || watermarkAccentColor }

        addCallback("oneClientWindowTitle") { OneClientWindowTitle.refresh() }

        addCallback("acceptedLegalTerms") {
            PrivacyEnforcement.onConfigChanged(acceptedLegalTerms)
        }

        addCallback("crashReports") { PrivacyEnforcement.onCrashReportsChanged(crashReports) }

        addCallback("sponsoredServers") { FeaturedServers.applyConsent() }

        addCallback<Boolean>("oneConfigSection") { shown ->
            PolyPlusOneConfigIntegration.showSection(shown)
            false
        }

        hideIf("voiceLinuxRtc") { !EosRtcSupport.isLinux }
        hideIf("voiceAnnounceJoins") { !VoiceAnnouncer.SUPPORTED }

        addCallback("voiceJavaSound") { PartyVoice.onSettingsChanged(restartAudio = true) }

        addCallback("voiceEchoCancellation") { PartyVoice.onSettingsChanged() }

        for (option in listOf("voiceInputVolume", "voiceOutputVolume", "voiceProximityRange", "voiceHideIp", "voiceInputMode")) {
            addCallback(option) { PartyVoice.onSettingsChanged() }
        }

        addCallback("apiUrl") {
            LOGGER.info("API URL changed to $apiUrl, refreshing API data...")
            PolyConnection.reconnect()
            PolyPlusClient.refresh()
        }
    }

    fun migrateSocialsKeybind() {
        if (socialsKeybindMigrated) return
        socialsKeybindMigrated = true
        if (moveOffOldSocialsDefault(socialsMenuKeybind)) {
            LOGGER.info("Moved the Socials keybind off Shift + ` to {}", socialsMenuKeybind.displayName())
            KeybindManager.refreshMinecraftBinding(socialsMenuKeybind)
        }
        save()
    }
}

internal fun moveOffOldSocialsDefault(bind: OneConfigKeybind): Boolean {
    val onOldDefault = !bind.hasUnresolvedInputs &&
        bind.keyCodes?.contentEquals(intArrayOf(InputConstants.KEY_GRAVE)) == true &&
        bind.mouseBtns?.isNotEmpty() != true &&
        bind.mods == KeyModifiers.SHIFT &&
        bind.durationNanos == 0L
    if (!onOldDefault) return false
    bind.keyCodes = intArrayOf(InputConstants.KEY_K)
    return true
}

/** Folds the pre-split polyplus.json into one of the configs made out of it. */
internal fun loadLegacyPolyPlusOptions(label: String, logger: Logger, load: (Path) -> Unit) =
    loadPolyPlusOptions("${PolyPlusConstants.ID}.json", label, logger, load)

internal fun loadPolyPlusOptions(fileName: String, label: String, logger: Logger, load: (Path) -> Unit) {
    runCatching {
        val file = ConfigManager.active().folder.resolve(fileName)
        if (!Files.exists(file)) return
        Tree.beginFailureCollection()
        try {
            load(file)
        } finally {
            val failed = Tree.endFailureCollection()
            if (failed.isNotEmpty()) logger.warn("Left {} $label option(s) from {} at their default", failed, fileName)
        }
    }.onFailure { logger.warn("Could not migrate $label options from {}", fileName, it) }
}
