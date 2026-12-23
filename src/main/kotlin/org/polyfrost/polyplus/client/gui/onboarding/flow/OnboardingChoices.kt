package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.polyfrost.polyplus.client.MainMenuChoice
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.features.ClientImport
import org.polyfrost.polyplus.client.PolyPlusMainMenuConfig
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.PolyPlusScreensConfig
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.features.OnboardingFeatures.ModCard
import org.polyfrost.polyplus.client.features.OnboardingFeatures.available
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveOurs
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTuning
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTweak
import org.polyfrost.polyplus.client.gui.onboarding.live.RenderScreenKind
import org.polyfrost.polyplus.client.gui.pausescreen.PauseScreenStyle
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import kotlin.math.abs

internal val brandName: String get() = if (LauncherEnvironment.isOneClient) "OneClient" else "PolyPlus"

internal const val VANILLA_NAME = "Vanilla"

internal enum class ScreenPart(val label: String, val kind: RenderScreenKind) {
    MAIN_MENU("Main menu", RenderScreenKind.TITLE),
    SETTINGS("Settings", RenderScreenKind.OPTIONS),
    WORLDS("New world", RenderScreenKind.WORLDS),
    CONNECTING("Connecting", RenderScreenKind.CONNECTING),
    REALMS("Realms", RenderScreenKind.REALMS),
    PAUSE("Pause menu", RenderScreenKind.PAUSE),
    LOADING("Loading screen", RenderScreenKind.LOADING),
    ;

    fun read(): Boolean = when (this) {
        MAIN_MENU -> PolyPlusMainMenuConfig.mainMenu != MainMenuChoice.VANILLA
        SETTINGS -> PolyPlusScreensConfig.customSettings
        WORLDS -> PolyPlusScreensConfig.customWorlds
        CONNECTING -> PolyPlusScreensConfig.customConnecting
        REALMS -> PolyPlusScreensConfig.customRealms
        PAUSE -> PolyPlusPauseConfig.pauseScreenStyle != PauseScreenStyle.VANILLA
        LOADING -> PolyPlusConfig.brandedStartup
    }

    fun write(ours: Boolean) {
        when (this) {
            MAIN_MENU -> PolyPlusMainMenuConfig.mainMenu = keptMenu(PolyPlusMainMenuConfig.mainMenu, ours)
            SETTINGS -> PolyPlusScreensConfig.customSettings = ours
            WORLDS -> PolyPlusScreensConfig.customWorlds = ours
            CONNECTING -> PolyPlusScreensConfig.customConnecting = ours
            REALMS -> PolyPlusScreensConfig.customRealms = ours
            PAUSE -> {
                val style = PolyPlusPauseConfig.pauseScreenStyle
                PolyPlusPauseConfig.pauseScreenStyle = when {
                    !ours -> PauseScreenStyle.VANILLA
                    style == PauseScreenStyle.VANILLA -> PauseScreenStyle.DEFAULT
                    else -> style
                }
            }
            LOADING -> PolyPlusConfig.brandedStartup = ours
        }
    }

    companion object {
        //? if > 1.8.9 {
        val shown: List<ScreenPart> = entries
        //?} else {
        /*val shown: List<ScreenPart> = entries - REALMS
        *///?}
    }
}

/** The menu a plain vanilla/ours pick lands on: ours keeps whichever of our menus is already set, and starts on the lobby */
internal fun keptMenu(menu: MainMenuChoice, ours: Boolean): MainMenuChoice = when {
    !ours -> MainMenuChoice.VANILLA
    menu == MainMenuChoice.VANILLA -> MainMenuChoice.LOBBY
    else -> menu
}

internal sealed interface CardTopic {
    data class Tweak(val tweak: LiveTweak) : CardTopic

    data class Screens(val parts: List<ScreenPart>, val watermark: Boolean) : CardTopic
}

internal val LiveTweak.title: String
    get() = when (this) {
        LiveTweak.CAPES -> "Waving capes"
        LiveTweak.SKIN_LAYERS -> "3D skin layers"
        LiveTweak.SPRINT -> "Toggle sprint"
        LiveTweak.MOUNT -> "See-through mounts"
        LiveTweak.FIRE -> "Lower fire"
        LiveTweak.SHIELD -> "Lower shield"
        LiveTweak.FULLBRIGHT -> "Fullbright"
        LiveTweak.DYNAMIC_LIGHTS -> "Dynamic lights"
    }

/** The card's picture and controls */
internal val ModCard.tweak: LiveTweak
    get() = when (this) {
        ModCard.FIRE_OVERLAY -> LiveTweak.FIRE
        ModCard.SHIELD_HEIGHT -> LiveTweak.SHIELD
        ModCard.MOUNT -> LiveTweak.MOUNT
        ModCard.CAPES -> LiveTweak.CAPES
        ModCard.SKIN_LAYERS -> LiveTweak.SKIN_LAYERS
        ModCard.GAMMA -> LiveTweak.FULLBRIGHT
        ModCard.DYNAMIC_LIGHTS -> LiveTweak.DYNAMIC_LIGHTS
    }

internal fun cardTopics(offered: List<ModCard>, sprint: Boolean, screens: List<ScreenPart>, watermark: Boolean): List<CardTopic> {
    val tweaks = offered.map { it.tweak }.toSet() + if (sprint) setOf(LiveTweak.SPRINT) else emptySet()
    return buildList {
        LiveTweak.entries.filter { it in tweaks }.forEach { add(CardTopic.Tweak(it)) }
        if (screens.isNotEmpty() || watermark) add(CardTopic.Screens(screens, watermark))
    }
}

internal class OnboardingChoices {
    private val tweaks = mutableStateMapOf<LiveTweak, Boolean>()
    private val screens = mutableStateMapOf<ScreenPart, Boolean>()
    private var pickedWatermark by mutableStateOf<Boolean?>(null)
    var watermark: Boolean
        get() = pickedWatermark ?: (!PolyPlusConfig.watermarkAsked || PolyPlusConfig.watermarkEnabled)
        set(value) {
            pickedWatermark = value
        }
    private var menu by mutableStateOf<MainMenuChoice?>(null)

    /** The main menu tile has three answers; its vanilla/ours reading is whether it's one of ours */
    fun mainMenu(): MainMenuChoice = menu ?: PolyPlusMainMenuConfig.mainMenu

    private var ourMenu by mutableStateOf<MainMenuChoice?>(null)

    /** Which of our main menus its tile shows and saves when it's ours, kept while vanilla is picked */
    fun ourMenu(): MainMenuChoice =
        mainMenu().takeIf { it != MainMenuChoice.VANILLA } ?: ourMenu ?: keptMenu(PolyPlusMainMenuConfig.mainMenu, true)

    private var pause by mutableStateOf<PauseScreenStyle?>(null)

    /** Which of our pause screens the pause tile shows and saves when it's ours */
    fun pauseStyle(): PauseScreenStyle = pause ?: PolyPlusPauseConfig.pauseScreenStyle.takeIf { it != PauseScreenStyle.VANILLA } ?: PauseScreenStyle.DEFAULT

    fun pickPauseStyle(style: PauseScreenStyle) {
        pause = style
        screens[ScreenPart.PAUSE] = true
    }

    fun pickMainMenu(choice: MainMenuChoice) {
        ourMenu = ourMenu()
        menu = choice
        screens[ScreenPart.MAIN_MENU] = choice != MainMenuChoice.VANILLA
    }

    /** What the player already has, after an import or on a redo; a fresh setup starts on OneClient's side */
    var current by mutableStateOf<Map<LiveTweak, Boolean>>(emptyMap())

    /** The cards an import answers; the others cover what those clients have no setting for */
    fun startFrom(hints: ClientImport.CardHints, reads: ModReads) {
        current += reads.current.filterKeys { it in hints.writtenToMods }
        answerFrom(hints)
    }

    /** What the import brought wins over a card answered before going back to it; every other answer stays */
    fun answerFrom(hints: ClientImport.CardHints) {
        tweaks -= hints.writtenToMods
        if (hints.mainMenu) {
            menu = null
            screens -= ScreenPart.MAIN_MENU
        }
        hints.toggleSprint?.let { pick(LiveTweak.SPRINT, it) }
        // Without the mod for it there is nothing to stand in for dynamic lights
        hints.fullbright?.takeIf { OnboardingFeatures.currentFullbright() != null }?.let { pick(LiveTweak.FULLBRIGHT, it) }
    }

    fun ours(tweak: LiveTweak): Boolean = tweaks[tweak] ?: current[tweak] ?: true

    fun answered(tweak: LiveTweak): Boolean = tweak in tweaks

    /** Fullbright already lights everything, so with ours picked there the dynamic lights card is skipped and saved as off */
    fun skipped(tweak: LiveTweak): Boolean =
        tweak == LiveTweak.DYNAMIC_LIGHTS && answered(LiveTweak.FULLBRIGHT) && ours(LiveTweak.FULLBRIGHT)

    fun pick(tweak: LiveTweak, ours: Boolean) {
        tweaks[tweak] = ours
    }

    fun ours(part: ScreenPart): Boolean = screens[part] ?: when (part) {
        ScreenPart.MAIN_MENU -> mainMenu() != MainMenuChoice.VANILLA
        // On unless the accessibility page before setup turned it off
        ScreenPart.LOADING -> part.read()
        else -> !PolyPlusScreensConfig.onboardingAsked || part.read()
    }

    fun pick(part: ScreenPart, ours: Boolean) {
        if (part == ScreenPart.MAIN_MENU) pickMainMenu(if (ours) ourMenu() else MainMenuChoice.VANILLA) else screens[part] = ours
    }

    /** True or false when every tile on the screens card agrees, null when they're mixed */
    fun allScreens(parts: List<ScreenPart>, watermarkShown: Boolean): Boolean? {
        val picks = parts.map(::ours) + if (watermarkShown) listOf(watermark) else emptyList()
        return picks.distinct().singleOrNull()
    }

    fun pickAllScreens(parts: List<ScreenPart>, watermarkShown: Boolean, ours: Boolean) {
        parts.forEach { pick(it, ours) }
        if (watermarkShown) watermark = ours
    }

    fun writeScreens(parts: List<ScreenPart>) {
        parts.forEach {
            when {
                it == ScreenPart.MAIN_MENU -> PolyPlusMainMenuConfig.mainMenu = mainMenu()
                it == ScreenPart.PAUSE && ours(it) -> PolyPlusPauseConfig.pauseScreenStyle = pauseStyle()
                else -> it.write(ours(it))
            }
        }
        PolyPlusScreensConfig.onboardingAsked = true
        PolyPlusScreensConfig.save()
        PolyPlusPauseConfig.save()
        PolyPlusMainMenuConfig.save()
    }

    fun writeWatermark() {
        PolyPlusConfig.watermarkEnabled = watermark
        PolyPlusConfig.watermarkAsked = true
    }

    fun writeTweaks(offered: List<ModCard>, reads: ModReads, tuning: LiveTuning): Set<ModCard> = offered.filterTo(mutableSetOf()) { card ->
        val tweak = card.tweak
        if (skipped(tweak)) writeTweak(card, false, reads, tuning)
        else answered(tweak) && writeTweak(card, ours(tweak), reads, tuning)
    }

    private fun writeTweak(card: ModCard, ours: Boolean, reads: ModReads, tuning: LiveTuning): Boolean = when (card) {
        ModCard.FIRE_OVERLAY -> {
            val height = if (ours) tuning.fireHeight else OnboardingFeatures.FIRE_OVERLAY_MAX
            val opacity = if (ours) tuning.fireOpacity else OnboardingFeatures.FIRE_OPACITY_VANILLA
            PolyPlusConfig.onboardingFireOverlayHeight = height
            PolyPlusConfig.onboardingFireOverlayOpacity = opacity
            differs(height, reads.fireHeight) ||
                OnboardingFeatures.fireOverlayOpacityAvailable && differs(opacity.toDouble(), reads.fireOpacity?.toDouble(), OPACITY_TOLERANCE)
        }
        ModCard.SHIELD_HEIGHT -> {
            val height = if (ours) tuning.shieldHeight else OnboardingFeatures.SHIELD_HEIGHT_MAX
            PolyPlusConfig.onboardingShieldHeight = height
            differs(height.toDouble(), reads.shield?.toDouble())
        }
        ModCard.MOUNT -> {
            val opacity = if (ours) tuning.horseOpacity else OnboardingFeatures.HORSE_OPACITY_MAX
            PolyPlusConfig.onboardingHorseOpacity = opacity
            differs(opacity.toDouble(), reads.horse?.toDouble(), OPACITY_TOLERANCE)
        }
        ModCard.CAPES -> {
            PolyPlusConfig.onboardingWaveyCapes = ours
            ours != reads.capes
        }
        ModCard.SKIN_LAYERS -> {
            PolyPlusConfig.onboardingSkinLayers = ours
            ours != reads.layers
        }
        ModCard.GAMMA -> {
            val current = reads.fullbright
            val chosen = OnboardingFeatures.Fullbright(ours, tuning.brightness, tuning.smoothFade)
            PolyPlusConfig.onboardingGammaEnabled = chosen.enabled
            PolyPlusConfig.onboardingGamma = chosen.brightness
            PolyPlusConfig.onboardingGammaSmooth = chosen.smooth
            chosen != current
        }
        ModCard.DYNAMIC_LIGHTS -> {
            val mode = when {
                !ours -> OnboardingFeatures.DYNAMIC_LIGHTS_OFF
                // Keeping what was on keeps its quality too
                current[LiveTweak.DYNAMIC_LIGHTS] == true -> reads.dynamicLights ?: LiveOurs.DYNAMIC_LIGHTS_MODE
                else -> LiveOurs.DYNAMIC_LIGHTS_MODE
            }
            PolyPlusConfig.onboardingDynamicLightsMode = mode
            mode != reads.dynamicLights
        }
    }

}

/** Cards whose answer the import wrote straight into the mod */
private val ClientImport.CardHints.writtenToMods: Set<LiveTweak>
    get() = setOfNotNull(
        LiveTweak.CAPES.takeIf { wavingCapes != null },
        LiveTweak.SKIN_LAYERS.takeIf { skinLayers != null },
    )

private const val HEIGHT_TOLERANCE = 0.001
private const val OPACITY_TOLERANCE = 0.5

private fun differs(chosen: Double, current: Double?, tolerance: Double = HEIGHT_TOLERANCE): Boolean =
    current == null || abs(chosen - current) > tolerance

internal class ModReads(
    val fireHeight: Double?,
    val fireOpacity: Float?,
    val shield: Float?,
    val horse: Float?,
    val capes: Boolean?,
    val layers: Boolean?,
    val fullbright: OnboardingFeatures.Fullbright?,
    val dynamicLights: Int?,
) {
    val cards: List<ModCard> = buildList {
        if (fireHeight != null && (!OnboardingFeatures.fireOverlayOpacityAvailable || fireOpacity != null)) {
            add(ModCard.FIRE_OVERLAY)
        }
        if (shield != null) add(ModCard.SHIELD_HEIGHT)
        if (horse != null) add(ModCard.MOUNT)
        if (capes != null) add(ModCard.CAPES)
        if (layers != null) add(ModCard.SKIN_LAYERS)
        if (fullbright != null) add(ModCard.GAMMA)
        if (dynamicLights != null) add(ModCard.DYNAMIC_LIGHTS)
    }.filter { it.available }

    val lowFire: Boolean
        get() = fireHeight != null && differs(OnboardingFeatures.FIRE_OVERLAY_MAX, fireHeight) ||
            fireOpacity != null && differs(OnboardingFeatures.FIRE_OPACITY_VANILLA.toDouble(), fireOpacity.toDouble(), OPACITY_TOLERANCE)
    val lowShield: Boolean
        get() = shield != null && differs(OnboardingFeatures.SHIELD_HEIGHT_MAX.toDouble(), shield.toDouble())
    val clearMount: Boolean
        get() = horse != null && differs(OnboardingFeatures.HORSE_OPACITY_MAX.toDouble(), horse.toDouble(), OPACITY_TOLERANCE)

    /** Which side of each card the mods are on now */
    val current: Map<LiveTweak, Boolean>
        get() = buildMap {
            put(LiveTweak.FIRE, lowFire)
            put(LiveTweak.SHIELD, lowShield)
            put(LiveTweak.MOUNT, clearMount)
            capes?.let { put(LiveTweak.CAPES, it) }
            layers?.let { put(LiveTweak.SKIN_LAYERS, it) }
            fullbright?.let { put(LiveTweak.FULLBRIGHT, it.enabled) }
            dynamicLights?.let { put(LiveTweak.DYNAMIC_LIGHTS, it != OnboardingFeatures.DYNAMIC_LIGHTS_OFF) }
        }

    companion object {
        fun read(enabled: Boolean): ModReads {
            fun <T> ifAvailable(available: Boolean, read: () -> T?): T? =
                if (enabled && available) read() else null
            return ModReads(
                fireHeight = ifAvailable(OnboardingFeatures.fireOverlayAvailable) { OnboardingFeatures.currentFireOverlayHeight() },
                fireOpacity = ifAvailable(
                    OnboardingFeatures.fireOverlayAvailable && OnboardingFeatures.fireOverlayOpacityAvailable,
                ) { OnboardingFeatures.currentFireOverlayOpacity() },
                shield = ifAvailable(OnboardingFeatures.shieldHeightAvailable) { OnboardingFeatures.currentShieldHeight() },
                horse = ifAvailable(OnboardingFeatures.mountOpacityAvailable) { OnboardingFeatures.currentHorseOpacity() },
                capes = ifAvailable(OnboardingFeatures.waveyCapesAvailable) { OnboardingFeatures.currentWaveyCapes() },
                layers = ifAvailable(OnboardingFeatures.skinLayersAvailable) { OnboardingFeatures.currentSkinLayers() },
                fullbright = ifAvailable(OnboardingFeatures.betterGammaAvailable) { OnboardingFeatures.currentFullbright() },
                dynamicLights = ifAvailable(OnboardingFeatures.dynamicLightsAvailable) { OnboardingFeatures.currentDynamicLightsMode() },
            )
        }
    }
}
