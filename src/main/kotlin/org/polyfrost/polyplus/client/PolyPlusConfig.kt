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
        title = "RAM Analysis Notifications",
        description = "Check how much memory this pack actually needs and suggest a change when the current allocation is hurting performance. Shown at most once every two days.",
    )
    var ramAdviceNotifications = true

    @JvmStatic
    @Switch(
        title = "Share Performance Stats",
        description = "Send your in-game FPS stats, the server you play on, basic hardware info (CPU, GPU, RAM), screen resolution, video settings, installed mods and, while you are AFK, a short spark profile to OneClient so performance regressions get caught and fixed.",
    )
    var performanceTelemetry = true

    @JvmStatic
    @Switch(
        title = "Problematic Mod Warnings",
        description = "Warn on startup when an installed mod is on OneClient's list of mods known to cause crashes or conflicts.",
    )
    var badModWarnings = true

    @JvmStatic
    @Switch(
        title = "OneClient Startup Screen",
        description = "Show OneClient's loading screen and first launch card when the game starts. Turn this off to use Minecraft's own loading and accessibility screens.",
    )
    var brandedStartup = true

    @JvmStatic
    @Switch(
        title = "Startup Time Notification",
        description = "Show how long the game took to load once it finishes starting.",
    )
    var startupTimeNotification = false

    @JvmStatic
    @Switch(
        title = "Connection Notifications",
        description = "Show a notification when the connection to PolyPlus drops or comes back.",
    )
    @Volatile
    var connectionNotifications = true

    @JvmStatic
    @Switch(
        title = "Resource Pack Version Warnings",
        description = "Ask for confirmation before enabling a resource pack made for a different Minecraft version. Turn this off to enable such packs right away.",
    )
    var packVersionWarnings = true

    @JvmStatic
    @Switch(
        title = "OneClient Section in OneConfig",
        description = "Show the OneClient pages in the OneConfig sidebar. These settings stay available from the Mods tab and Minecraft's options.",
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
        title = "OneClient Watermark",
        description = "Show the OneClient logo in inventories and options screens.",
        subcategory = "Watermark",
    )
    var watermarkEnabled = false

    @JvmStatic
    @Switch(
        title = "OneClient Window Title",
        description = "Show OneClient and your Minecraft version in the game window's title.",
        subcategory = "Watermark",
    )
    var oneClientWindowTitle = true

    @JvmStatic
    @Dropdown(
        title = "Position",
        description = "Where the watermark sits on your screen.",
        options = [
            "Top Left", "Top Right", "Bottom Left", "Bottom Right",
            "Top Center", "Bottom Center", "Left Center", "Right Center",
        ],
        subcategory = "Watermark",
    )
    var watermarkPosition = ClientWatermark.POSITION_BOTTOM_RIGHT

    @JvmStatic
    @Slider(
        title = "Scale",
        description = "Watermark size, as a percentage of normal.",
        min = 50f,
        max = 400f,
        step = 5f,
        subcategory = "Watermark",
    )
    var watermarkScale = 100f

    @JvmStatic
    @Slider(
        title = "Horizontal Offset",
        description = "How far the watermark sits from the left or right edge of the screen.",
        min = 0f,
        max = 200f,
        step = 1f,
        subcategory = "Watermark",
    )
    var watermarkOffsetX = 6f

    @JvmStatic
    @Slider(
        title = "Vertical Offset",
        description = "How far the watermark sits from the top or bottom edge of the screen.",
        min = 0f,
        max = 200f,
        step = 1f,
        subcategory = "Watermark",
    )
    var watermarkOffsetY = 6f

    @JvmStatic
    @Switch(
        title = "Use Accent Color",
        description = "Draw the watermark in your OneConfig accent color.",
        subcategory = "Watermark",
    )
    var watermarkAccentColor = true

    @JvmStatic
    @Color(
        title = "Color",
        description = "Color of the watermark logo and text.",
        subcategory = "Watermark",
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
        title = "Notify on Server Setting Changes",
        description = "Show a notification whenever a server changes or resets one of your mod settings. Useful for debugging server integrations.",
        category = "Multiplayer",
    )
    var notifyServerSettingChanges = false

    @JvmStatic
    @Switch(
        title = "Sponsored Servers",
        description = "Show sponsored servers on the main menu and in the server list.",
        category = "Multiplayer",
    )
    @Volatile
    var sponsoredServers = true

    @JvmStatic
    @Switch(
        title = "Lunar Client Server Features",
        description = "Let servers that support Lunar Client (Apollo) show their holograms, waypoints, cooldowns, team markers and other extras.",
        category = "Multiplayer",
    )
    var apolloEnabled = true

    @JvmStatic
    @Switch(
        title = "Server Holograms",
        description = "Show floating text that servers place in the world through Lunar Client support.",
        category = "Multiplayer",
    )
    var apolloHolograms = true

    @JvmStatic
    @Switch(
        title = "Server Cooldowns",
        description = "Show item cooldowns that servers send, such as shield or ender pearl cooldowns.",
        category = "Multiplayer",
    )
    var apolloCooldowns = true

    @JvmStatic
    @Switch(
        title = "Server Timers",
        description = "Show stopwatches and timers that servers send.",
        category = "Multiplayer",
    )
    var apolloTimers = true

    @JvmStatic
    @Switch(
        title = "Team Markers",
        description = "Show a marker above teammates when a server shares your team.",
        category = "Multiplayer",
    )
    var apolloTeamMarkers = true

    @JvmStatic
    @Slider(
        title = "Team Marker Size",
        description = "Team marker size, as a percentage of normal.",
        min = 50f,
        max = 200f,
        step = 5f,
        category = "Multiplayer",
    )
    var apolloTeamMarkerSize = 100f

    @JvmStatic
    @Slider(
        title = "Team Marker Opacity",
        description = "How solid the team marker arrow is, as a percentage.",
        min = 10f,
        max = 100f,
        step = 5f,
        category = "Multiplayer",
    )
    var apolloTeamMarkerOpacity = 75f

    @JvmStatic
    @Switch(
        title = "Custom Team Marker Color",
        description = "Use your own color instead of the one the server sends.",
        category = "Multiplayer",
    )
    var apolloTeamMarkerCustomColor = false

    @JvmStatic
    @Color(
        title = "Team Marker Color",
        description = "Used when Custom Team Marker Color is on.",
        category = "Multiplayer",
    )
    var apolloTeamMarkerColor: PolyColor = PolyColor.WHITE

    @JvmStatic
    @Switch(
        title = "Server Markers",
        description = "Show map markers and pings that servers place.",
        category = "Multiplayer",
    )
    var apolloMarkers = true

    @JvmStatic
    @Switch(
        title = "Build Height Limit",
        description = "Show the build height limit when a server sends it.",
        category = "Multiplayer",
    )
    var apolloHeightLimit = true

    @JvmStatic
    @Switch(
        title = "PolyPlus User Indicators",
        description = "Show a badge on the nametag and tab list of players who are using PolyPlus.",
    )
    var showPolyPlusIndicator = true

    @JvmStatic
    @Switch(
        title = "Chat Emoji",
        description = "Render :shortcode: and unicode emoji (e.g. :sob:) as Twemoji images in chat, and suggest them as you type.",
    )
    var showChatEmoji = true

    @JvmStatic
    @Switch(
        title = "Disable Narrator While Muted",
        description = "Skip the narrator entirely while Master or Voice/Speech volume is 0% to prevent lagspikes.",
    )
    var disableNarratorWhileMuted = true

    @JvmStatic
    @Switch(
        title = "Automatically Refresh Session",
        description = "Automatically refresh your Microsoft account session when it expires.",
    )
    var autoRefreshSession = true

    @JvmStatic
    @Switch(
        title = "Enable Party Voice",
        description = "Talk with your party. Changing this needs a restart.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceEnabled = true

    @JvmStatic
    @Switch(
        title = "Join Party Voice Automatically",
        description = "Join voice as soon as you join a party.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceAutoJoin = false

    @JvmStatic
    @Dropdown(
        title = "Input Mode",
        description = "Send your voice when you speak, only while you hold a key, or whenever you speak except while you hold a key.",
        options = ["Voice activity", "Push to talk", "Push to mute"],
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceInputMode: VoiceInputMode = VoiceInputMode.VOICE_ACTIVITY

    @Keybind(
        title = "Push to Talk",
        description = "Hold to talk when Input Mode is Push to talk.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voicePushToTalkKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_V), null, KeyModifiers.NONE, 0L) { state ->
        PartyVoice.onPushToTalk(state)
        true
    }

    @Keybind(
        title = "Push to Mute",
        description = "Hold to mute yourself when Input Mode is Push to mute.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voicePushToMuteKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        PartyVoice.onPushToMute(state)
        true
    }

    @JvmStatic
    @Switch(
        title = "Automatic Sensitivity",
        description = "Let noise suppression tell your voice apart from other sounds instead of using a fixed threshold.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceAutoSensitivity = true

    @JvmStatic
    @Slider(
        title = "Voice Activity Threshold",
        description = "How loud you need to be before your voice is sent.",
        min = 0f,
        max = 100f,
        step = 1f,
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceActivityThreshold = 50f

    @JvmStatic
    @Slider(
        title = "Input Volume",
        description = "Microphone volume, in percent.",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceInputVolume = 100f

    @JvmStatic
    @Slider(
        title = "Output Volume",
        description = "Party voice volume, in percent.",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceOutputVolume = 100f

    @JvmStatic
    @Slider(
        title = "Proximity Range",
        description = "In proximity mode, how far away in blocks you can still hear a party member.",
        min = 16f,
        max = 128f,
        step = 1f,
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceProximityRange = 48f

    @JvmStatic
    @Switch(
        title = "Use Java Sound for Voice",
        description = "Use Java's own audio for peer-to-peer voice instead of OpenAL. Try this if your microphone or speaker doesn't work.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceJavaSound = false

    @JvmStatic
    @Switch(
        title = "Try EOS Voice on Linux (Experimental)",
        description = "Try Epic's voice rooms on Linux. If they fail, voice falls back to peer-to-peer. Changing this needs a restart.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceLinuxRtc = false

    @JvmStatic
    @Switch(
        title = "Hide My IP in Voice",
        description = "Send peer-to-peer voice through Epic relays so party members never see your IP.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceHideIp = true

    @JvmStatic
    @Switch(
        title = "Noise Suppression",
        description = "Filter out fans, typing and other background noise before your party hears you.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceNoiseSuppression = true

    @JvmStatic
    @Slider(
        title = "Noise Suppression Strength",
        description = "How much background noise to remove, in percent. Lower it if your voice sounds robotic.",
        min = 0f,
        max = 100f,
        step = 5f,
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceNoiseStrength = 100f

    @JvmStatic
    @Switch(
        title = "Echo Cancellation",
        description = "Stop your party from hearing themselves through your speakers.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceEchoCancellation = false

    @JvmStatic
    @Switch(
        title = "Read Out Voice Joins",
        description = "Say out loud when someone joins or leaves party voice.",
        category = "Multiplayer",
        subcategory = "Voice",
    )
    var voiceAnnounceJoins = false

    @JvmStatic
    @Slider(
        title = "Soundboard Volume",
        description = "How loud your soundboard sounds are for your party, in percent.",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "Multiplayer",
        subcategory = "Soundboard",
    )
    var voiceSoundboardVolume = 100f

    @JvmStatic
    @Slider(
        title = "Hear My Sounds",
        description = "How loud you hear your own soundboard sounds, in percent. Set it to 0 to stay silent on your end.",
        min = 0f,
        max = 100f,
        step = 5f,
        category = "Multiplayer",
        subcategory = "Soundboard",
    )
    var voiceSoundboardMonitor = 60f

    @JvmStatic
    @Slider(
        title = "Other People's Sounds",
        description = "How loud your party's soundboard sounds are for you, in percent.",
        min = 0f,
        max = 200f,
        step = 5f,
        category = "Multiplayer",
        subcategory = "Soundboard",
    )
    var voiceSoundboardOthers = 100f

    @Keybind(
        title = "Soundboard",
        description = "Hold to open the soundboard wheel, then let go to play the sound you picked.",
        category = "Multiplayer",
        subcategory = "Soundboard",
    )
    var soundboardWheelKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        SoundboardKeybind.onKeybindState(state)
        true
    }

    @Keybind(
        title = "Stop Sounds",
        description = "Stop every soundboard sound you're playing.",
        category = "Multiplayer",
        subcategory = "Soundboard",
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
        title = "Accept Terms of Service & Privacy Policy",
        description = "Required for crash reports and Polyfrost's online features, like cosmetics and the client indicator. Minecraft multiplayer still works without it.",
        category = "Privacy",
    )
    var acceptedLegalTerms = true

    @JvmStatic
    @Switch(
        title = "Send Crash Reports",
        description = "Send crashes and errors, with your installed mods and basic system info, to Polyfrost through Sentry so they can be fixed.",
        category = "Privacy",
    )
    var crashReports = true

    @Keybind(
        title = "Socials Menu",
        subcategory = "Keybinds",
        description = "Open the PolyPlus Socials menu",
    )
    var socialsMenuKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_K), null, KeyModifiers.SHIFT, 0L) { state ->
        if (state) {
            SocialOverlay.toggle()
        }
        true
    }

    @Keybind(
        title = "Emote Wheel",
        subcategory = "Keybinds",
        description = "Open the PolyPlus Emote Wheel",
    )
    var emoteWheelKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        EmoteWheelKeybind.onKeybindState(state)
        true
    }

    @Keybind(
        title = "Stop Emote",
        subcategory = "Keybinds",
        description = "Stop the emote you're doing, or cancel a duo emote request",
    )
    var stopEmoteKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        DuoEmotes.onStopKey(state)
        true
    }

    @Keybind(
        title = "Accept Duo Emote",
        subcategory = "Keybinds",
        description = "Join a duo emote someone asked you to do",
    )
    var acceptDuoEmoteKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_Y), null, KeyModifiers.NONE, 0L) { state ->
        DuoEmotes.onAcceptKey(state)
        true
    }

    @Keybind(
        title = "Decline Duo Emote",
        subcategory = "Keybinds",
        description = "Say no to a duo emote someone asked you to do",
    )
    var declineDuoEmoteKeybind = OneConfigKeybind(intArrayOf(InputConstants.KEY_N), null, KeyModifiers.NONE, 0L) { state ->
        DuoEmotes.onDeclineKey(state)
        true
    }

    @Keybind(
        title = "Open Wardrobe",
        subcategory = "Keybinds",
        description = "Open the PolyPlus wardrobe",
    )
    var wardrobeKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PolyPlusOneConfigIntegration.openCosmeticsFromKeybind()
        }
        true
    }

    @Keybind(
        title = "Toggle Mute",
        subcategory = "Keybinds",
        description = "Mute or unmute your microphone in party voice",
    )
    var toggleMuteKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PartyVoice.onToggleMuteKey()
        }
        true
    }

    @Keybind(
        title = "Toggle Deafen",
        subcategory = "Keybinds",
        description = "Deafen or undeafen yourself in party voice",
    )
    var toggleDeafenKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PartyVoice.onToggleDeafenKey()
        }
        true
    }

    @Keybind(
        title = "Join/Leave Voice",
        subcategory = "Keybinds",
        description = "Join or leave party voice",
    )
    var joinLeaveVoiceKeybind = OneConfigKeybind(null, null, KeyModifiers.NONE, 0L) { state ->
        if (state) {
            PartyVoice.onJoinLeaveKey()
        }
        true
    }

    @Keybind(
        title = "Ping",
        subcategory = "Keybinds",
        description = "Tap to ping what you're looking at. Hold to choose a ping.",
    )
    var pingKeybind = OneConfigKeybind(null, intArrayOf(InputConstants.MOUSE_BUTTON_MIDDLE), KeyModifiers.NONE, 0L) { state ->
        PingInput.onKeybindState(state)
        true
    }

    @Dropdown(title = "API URL", description = "The URL used for the PolyPlus API. Only change if you know what you're doing.")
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
        hideIf("apolloTeamMarkerColor") { !apolloTeamMarkerCustomColor }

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
