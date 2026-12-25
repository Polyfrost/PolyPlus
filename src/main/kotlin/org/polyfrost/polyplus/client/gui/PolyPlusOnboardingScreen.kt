@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui

import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.a11y.Motion
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11y
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.a11y.Announce
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.design.ui.theme.PolyThemeData
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.polyfrost.polyplus.client.MainMenuChoice
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.PolyPlusScreensConfig
import org.polyfrost.polyplus.client.features.ClientImport
import org.polyfrost.polyplus.client.features.ClientImportRuntime
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.features.OnboardingFeatures.answered
import org.polyfrost.polyplus.client.features.OnboardingFeatures.ModCard
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcon
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.StartupAccessibility
import org.polyfrost.polyplus.client.gui.lobbyshell.glassContour
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.launcher.LauncherAppearance
import org.polyfrost.polyplus.client.legal.LegalDocument
import org.polyfrost.polyplus.client.lobby.LobbyFraming
import org.polyfrost.polyplus.client.legal.LegalDocuments
import org.polyfrost.polyplus.client.lobby.StartupOverlay
import org.polyfrost.polyplus.client.privacy.PrivacyEnforcement
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import org.polyfrost.polyplus.privacy.PrivacyConsent
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.ButtonDefaults
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ChipDefaults
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.compose.host.BackStack
import org.polyfrost.design.ui.components.LinkText
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.ProvidePopupSounds
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.SurfaceKind
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.UiSound
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.components.themedSurface
import kotlin.math.roundToInt
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import org.polyfrost.compose.backend.drawPoly
import org.polyfrost.compose.host.controller.Controllers
import org.polyfrost.compose.render.FilterQuality
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.text.Font
import org.polyfrost.design.ui.components.SelectionDefaults
import org.polyfrost.design.ui.components.cardSelection
import org.polyfrost.design.ui.components.playUiSound
import org.polyfrost.design.ui.theme.contrastAgainst
import org.polyfrost.oneconfig.internal.OneConfigConfig
import org.polyfrost.oneconfig.internal.ThemeConfig
import org.polyfrost.polyplus.client.features.AdaptiveBlurDefaults
//? if > 1.8.9
import org.polyfrost.polyplus.client.lobby.LobbyRegistries
import org.polyfrost.polyplus.client.gui.onboarding.flow.CLOSING_TEXT
import org.polyfrost.polyplus.client.gui.onboarding.flow.CLOSING_TITLE
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClosingCard
import org.polyfrost.polyplus.client.gui.onboarding.flow.tweak
import org.polyfrost.polyplus.client.gui.preview.UnityMotionBlur
import org.polyfrost.polyplus.compat.Mods
import kotlinx.coroutines.delay
import org.polyfrost.polyplus.client.gui.onboarding.flow.CardFlowActions
import org.polyfrost.polyplus.client.gui.onboarding.flow.CardFlowFrame
import org.polyfrost.polyplus.client.gui.onboarding.flow.AMBIENCE_SPEECH
import org.polyfrost.polyplus.client.gui.onboarding.flow.AmbiencePage
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClientImportPage
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClientImportState
import org.polyfrost.polyplus.client.gui.onboarding.flow.GlassModePicker
import org.polyfrost.polyplus.client.gui.onboarding.flow.GlassModePill
import org.polyfrost.polyplus.client.gui.onboarding.flow.ModReads
import org.polyfrost.polyplus.client.gui.onboarding.flow.OnboardingCardFlow
import org.polyfrost.polyplus.client.gui.onboarding.flow.ScreensWarmUp
import org.polyfrost.polyplus.client.gui.onboarding.flow.OnboardingChoices
import org.polyfrost.polyplus.client.gui.onboarding.flow.OnboardingLook
import org.polyfrost.polyplus.client.gui.onboarding.flow.OnboardingLookTransition
import org.polyfrost.polyplus.client.gui.onboarding.flow.ScreenPart
import org.polyfrost.polyplus.client.gui.onboarding.flow.cardTopics
import org.polyfrost.polyplus.client.gui.onboarding.flow.rememberGlassModePill
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTuning
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTweak
import org.polyfrost.polyplus.client.gui.onboarding.live.LocalLiveTuning

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?}

//? if > 1.8.9 && < 26.1 {
/*import net.minecraft.client.gui.GuiGraphics
*///?}

class PolyPlusOnboardingScreen :
    OneConfigComposeScreen(previous = null, renderMode = OneConfigComposeScreen.RenderMode.Continuous) {
    private var firstFrameDrawn = false

    // consuming Escape here rather than via shouldCloseOnEsc, since OneConfig hands unhandled keys straight to Screen on 1.8.9
    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean =
        StartupAccessibility.handleKey(key, modifiers) || OnboardingKeyCapture.capture(key) || key == InputConstants.KEY_ESCAPE

    //? if = 1.8.9 {
    /*override fun init() {
        MenuPanorama.legacyPanorama()
        super.init()
    }

    override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        super.render(mouseX, mouseY, tickDelta)
        MenuBackgroundPass.renderInline()
        StartupAccessibility.frame()
    }
    *///?} elif <26.1 {
    /*override fun render(ctx: GuiGraphics, mouseX: Int, mouseY: Int, tickDelta: Float) {
        renderPanorama(ctx, tickDelta)
        if (firstFrameDrawn) {
            val gameRenderer = Minecraft.getInstance().gameRenderer
            //? if <1.21.4 {
            gameRenderer.processBlurEffect(tickDelta)
            //?} else {
            /*gameRenderer.processBlurEffect()
            *///?}
        }
        MenuBackgroundPass.renderInline(ctx)
        super.render(ctx, mouseX, mouseY, tickDelta)
        firstFrameDrawn = true
        StartupAccessibility.frame()
    }

    override fun renderBackground(ctx: GuiGraphics, mouseX: Int, mouseY: Int, tickDelta: Float) = Unit
    *///?} else {
    override fun extractRenderState(ctx: GuiGraphicsExtractor) {
        if (MenuPanorama.panoramaReady()) {
            Minecraft.getInstance().gameRenderer
                //? if >= 26.2 {
                .panorama()
                .extractRenderState(ctx, width, height)
                //?} else {
                /*.getPanorama()
                .extractRenderState(ctx, width, height, true)
                *///?}
        }
        ctx.blurBeforeThisStratum()
        MenuBackgroundPass.renderInline(ctx)
        super.extractRenderState(ctx)
        StartupAccessibility.frame()
    }

    override fun extractBackground(ctx: GuiGraphicsExtractor) = Unit
    //?}

    @Composable
    override fun Content() {
        ProvidePopupSounds(false) { OnboardingFlow(OnboardingHost.Screen) { MainMenuReplacement.openAfterSetup() } }
    }
}

internal enum class OnboardingHost { Screen, Lobby }

@Composable
internal fun OnboardingFlow(
    host: OnboardingHost,
    modifier: Modifier = Modifier,
    withTerms: Boolean = true,
    onFinished: () -> Unit,
) {
    val lobbyHost = host == OnboardingHost.Lobby
    //? if > 1.8.9
    LaunchedEffect(Unit) { if (!lobbyHost) LobbyRegistries.readyItems() }
    LaunchedEffect(Unit) { ScreensWarmUp.start() }
    val accessibilityStep = remember { StartupAccessibility.pending() }
    val needsTerms = remember { withTerms && PrivacyConsent.needsPrompt() }
    val needsSettings = remember { !PolyPlusConfig.onboardingCompleted }
    val needsModSettings = remember { OnboardingFeatures.needsModSettingsChoice() }
    // "Redo setup" asks the once-only questions again, starting from what's chosen now
    val redo = remember { OnboardingFeatures.redoing }
    val needsBlurChoice = remember {
        OnboardingFeatures.needsMotionBlurChoice() || redo && OnboardingFeatures.polyBlurAvailable
    }
    val hudFirstStep = remember { hudFirstPending() || redo && HudFirst.supported }
    val readsMods = needsSettings || needsModSettings
    var modReads by remember { mutableStateOf(ModReads.read(readsMods)) }
    val offeredCards = remember {
        OnboardingFeatures.newModCards(modReads.cards)
    }
    val sprintStep = needsSettings && OnboardingFeatures.polySprintAvailable
    val watermarkStep = remember { LauncherEnvironment.isOneClient && needsSettings || watermarkPending() }
    val screensStep = remember { needsSettings || !PolyPlusScreensConfig.onboardingAsked }
    val topics = remember {
        cardTopics(offeredCards, sprintStep, if (screensStep) ScreenPart.shown else emptyList(), watermarkStep)
    }
    val choices = remember {
        OnboardingChoices().apply {
            if (redo) current = choicesInUse(modReads) else ClientImportRuntime.interruptedHints()?.let { startFrom(it, modReads) }
        }
    }
    fun freshTuning() = LiveTuning(modReads.fullbright, modReads.takeIf { choices.current.isNotEmpty() })
    var tuning by remember { mutableStateOf(freshTuning()) }
    // Settings the launcher brought over from another client, waiting to come in
    // one per client found; the player always picks which they're coming from, even when there's only one
    val handoffs = remember { ClientImportRuntime.forSetup(redo) }
    val importStates = remember { handoffs.map(::ClientImportState) }
    var pickedClient by remember { mutableIntStateOf(-1) }
    val handoff = handoffs.getOrNull(pickedClient)
    val importState = importStates.getOrNull(pickedClient)
    val pages = buildList {
        if (accessibilityStep) add(OnboardingStep.Accessibility)
        if (needsTerms) add(OnboardingStep.Terms)
        if (handoffs.isNotEmpty()) add(OnboardingStep.ClientImport)
        if (needsSettings) add(OnboardingStep.LookAndFeel)
        if (hudFirstStep) add(OnboardingStep.HudFirst)
        if (needsBlurChoice) add(OnboardingStep.MotionBlur)
        if (needsSettings) add(OnboardingStep.Ambience)
        if (topics.isNotEmpty()) add(OnboardingStep.Cards)
        if (needsSettings || topics.isNotEmpty() || hudFirstStep || needsBlurChoice) {
            add(OnboardingStep.Done)
        }
    }.ifEmpty { listOf(OnboardingStep.Done) }
    var page by remember { mutableIntStateOf(0) }
    // Going back from the end returns to the last card
    var cardsDone by remember { mutableStateOf(false) }
    var hudFirst by remember { mutableStateOf(HudFirst.get()) }
    // What a redo starts from, which PolyBlur's own menu may have changed since the last setup
    var blurBefore by remember { mutableStateOf(if (redo) OnboardingFeatures.currentMotionBlur() else null) }
    var motionBlur by remember {
        mutableIntStateOf((blurBefore?.second ?: PolyPlusConfig.onboardingMotionBlur).coerceIn(1, MOTION_BLUR_MAX))
    }
    var blurMode by remember { mutableIntStateOf(blurBefore?.first ?: OnboardingFeatures.MOTION_BLUR_UNSET) }
    var blurSampleTimedOut by remember { mutableStateOf(false) }
    // A redo already has a mode, so it doesn't wait on the frame-rate check
    var blurPickedManually by remember { mutableStateOf(blurBefore != null) }
    var legalDocument by remember { mutableStateOf<LegalDocument?>(null) }
    // with the OneClient launcher present, setup starts from the launcher's look and keeps the two in step
    val launcherSync = remember { needsSettings && LauncherAppearance.syncs }
    val launcherLook = remember { if (needsSettings) LauncherAppearance.read() else null }
    var lightTheme by remember {
        mutableStateOf(launcherLook?.light ?: PolyTheme.active?.isLightTheme ?: PolyPlusConfig.onboardingLightTheme)
    }
    var uiStyle by remember {
        mutableIntStateOf(launcherLook?.style ?: PolyTheme.active?.let(OnboardingFeatures::uiStyleOf) ?: PolyPlusConfig.onboardingUiStyle)
    }
    if (launcherSync) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(LAUNCHER_POLL_MS)
                LauncherAppearance.poll()?.let {
                    lightTheme = it.light
                    uiStyle = it.style
                }
            }
        }
    }
    val pickLight = { light: Boolean ->
        lightTheme = light
        if (launcherSync) LauncherAppearance.push(uiStyle, light)
    }
    val pickStyle = { style: Int ->
        uiStyle = style
        if (launcherSync) LauncherAppearance.push(style, lightTheme, keepSystem = true)
    }
    var maxGuiScale by remember { mutableIntStateOf(OnboardingFeatures.maxGuiScale()) }
    // As saved, even when this window is too small for it: only what is shown is limited
    var chosenGuiScale by remember {
        mutableIntStateOf(
            //? if > 1.8.9 {
            if (Mods.guiSlider) mcGuiScale() else Minecraft.getInstance().options.guiScale().get().coerceAtLeast(0),
            //?} else {
            /*Minecraft.getInstance().options.guiScale.coerceAtLeast(0),
            *///?}
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            val latest = OnboardingFeatures.maxGuiScale()
            if (latest == maxGuiScale) continue
            maxGuiScale = latest
            // The game limits it to the window by itself, so the saved one stays
            OnboardingFeatures.applyGuiScale(chosenGuiScale, persist = false)
        }
    }
    val look = remember(lightTheme, uiStyle) {
        OnboardingLook(lightTheme, uiStyle, OnboardingFeatures.themeForAppearance(lightTheme, uiStyle))
    }
    val glassPill = rememberGlassModePill(lightTheme, uiStyle == OnboardingFeatures.UI_STYLE_POLYGLASS)
    LaunchedEffect(lightTheme, uiStyle) {
        if (needsSettings) OnboardingFeatures.applyTheme(lightTheme, uiStyle)
    }
    var finished by remember { mutableStateOf(false) }
    val finish = finish@{
        if (finished) return@finish
        finished = true
        if (importStates.none { it.done }) handoffs.forEach(ClientImportRuntime::skip)
        val sprintAnswered = sprintStep && choices.answered(LiveTweak.SPRINT)
        if (needsSettings) {
            PolyPlusConfig.onboardingLightTheme = lightTheme
            PolyPlusConfig.onboardingUiStyle = uiStyle
            PolyPlusConfig.onboardingGuiScale = chosenGuiScale
            if (sprintAnswered) PolyPlusConfig.onboardingToggleSprint = choices.ours(LiveTweak.SPRINT)
        }
        if (readsMods) saveModSettings(offeredCards, choices.writeTweaks(offeredCards, modReads, tuning))
        val blurChosen = needsBlurChoice && blurMode != OnboardingFeatures.MOTION_BLUR_UNSET
        if (blurChosen) {
            val untouched = blurBefore == blurMode to motionBlur
            PolyPlusConfig.onboardingMotionBlurMode = if (untouched) OnboardingFeatures.MOTION_BLUR_KEEP else blurMode
            PolyPlusConfig.onboardingMotionBlur = motionBlur
            PolyPlusConfig.onboardingPolyBlurApplied = false
            PolyPlusConfig.adaptiveBlurApplied = true
        }
        if (watermarkStep) choices.writeWatermark()
        if (hudFirstStep) {
            HudFirst.set(hudFirst)
            PolyPlusConfig.hudFirstAsked = true
        }
        if (screensStep) choices.writeScreens(ScreenPart.shown)
        if (!needsSettings) {
            // Not asked this time: a profile the import just opened keeps the look, scale and sprint in use
            PolyPlusConfig.onboardingFeaturesApplied = true
            PolyPlusConfig.onboardingSprintApplied = true
        }
        PolyPlusConfig.onboardingCompleted = true
        OnboardingFeatures.finishRedo()
        PolyPlusConfig.save()
        if (needsSettings) {
            OnboardingFeatures.applySavedSettings(applySprint = sprintAnswered, applyBlur = blurChosen || !needsBlurChoice)
        } else {
            if (readsMods) OnboardingFeatures.applySavedModSettings()
            if (blurChosen) OnboardingFeatures.applySavedMotionBlur()
        }
        ClientImportRuntime.shareSetup()
        onFinished()
        if (!lobbyHost) {
            ClientImportRuntime.reportDeferredSkips()
        } else if (screensStep) {
            val menu = MainMenuReplacement.choice()
            if (menu != MainMenuChoice.LOBBY) ClientImportRuntime.reportDeferredSkips()
            when (menu) {
                MainMenuChoice.VANILLA -> MainMenuReplacement.switchToVanilla()
                MainMenuChoice.POLYPLUS -> MainMenuReplacement.switchToPolyPlusMenu()
                MainMenuChoice.LOBBY -> Unit
            }
        }
    }

    // Fresh installs skip to off. Preserve an existing choice when redoing or importing setup.
    val skipSetup = {
        if (needsBlurChoice && blurMode == OnboardingFeatures.MOTION_BLUR_UNSET) {
            blurMode = OnboardingFeatures.skippedBlurMode(redo, importStates.any { it.done })
        }
        finish()
    }

    val onBlurPage = pages.getOrNull(page) == OnboardingStep.MotionBlur
    val waitingForOptimization = onBlurPage && !AdaptiveBlurDefaults.sampled && !blurPickedManually
    LaunchedEffect(onBlurPage) {
        if (onBlurPage && !blurSampleTimedOut) {
            delay(BLUR_SAMPLE_TIMEOUT_MILLIS)
            blurSampleTimedOut = true
        }
    }

    val recordLegalChoice = { accepted: Boolean ->
        val document = legalDocument
        if (accepted) {
            PrivacyConsent.accept(document?.version ?: 0, document?.resolvedPrivacyVersion ?: 0)
        } else {
            PrivacyConsent.decline()
        }
        PrivacyEnforcement.syncConfig()
        PrivacyEnforcement.apply()
        if (lobbyHost) LobbyFraming.react(if (accepted) LobbyFraming.Reaction.WAVE else LobbyFraming.Reaction.NOD)
    }
    val advance: () -> Unit = {
        if (lobbyHost && page < pages.size - 1 && pages[page] != OnboardingStep.Terms) LobbyFraming.react(LobbyFraming.Reaction.NOD)
        if (page == pages.size - 1) finish() else page++
    }
    val answerTerms = { accepted: Boolean ->
        recordLegalChoice(accepted)
        advance()
    }
    val leaveAccessibility = {
        StartupAccessibility.finish()
        advance()
    }
    val skipImport: () -> Unit = {
        advance()
    }
    val bringIn: () -> Unit = bringIn@{
        if (handoff == null || importState == null || importState.done) return@bringIn
        if (importState.chosen.isEmpty()) {
            skipImport()
        } else {
            val brought = ClientImportRuntime.bringIn(handoff, importState.chosen.toList())
            // The cards start on what the player had in the other client
            if (brought == null) {
                importState.failed = true
                return@bringIn
            }
            importState.failed = false
            importState.focused = brought.active
            modReads = ModReads.read(readsMods)
            val hints = ClientImport.cardHints(handoff, brought.active)
            if (redo) {
                // The import may have opened another profile, whose own choices the redo now starts from
                choices.current = choicesInUse(modReads)
                blurBefore = OnboardingFeatures.currentMotionBlur()
                hudFirst = HudFirst.get()
                if (!launcherSync) PolyTheme.active?.let {
                    lightTheme = it.isLightTheme
                    uiStyle = OnboardingFeatures.uiStyleOf(it)
                }
                choices.answerFrom(hints)
            } else {
                choices.startFrom(hints, modReads)
            }
            // Sliders set before going back to the import stay with the cards they answer
            tuning = freshTuning().also { it.keepFrom(tuning) { tweak ->
                choices.answered(tweak) && !(tweak == LiveTweak.FULLBRIGHT && hints.fullbright != null)
            } }
            val broughtBlur = PolyPlusConfig.onboardingMotionBlurMode
                .takeIf { it != OnboardingFeatures.MOTION_BLUR_UNSET && it != OnboardingFeatures.MOTION_BLUR_KEEP }
                ?.let { it to PolyPlusConfig.onboardingMotionBlur }
                ?: blurBefore
            broughtBlur?.let { (mode, strength) ->
                blurMode = mode
                motionBlur = strength.coerceIn(1, MOTION_BLUR_MAX)
                blurPickedManually = true
            }
            // One setup comes in; the other clients aren't asked about again
            handoffs.filter { it !== handoff }.forEach(ClientImportRuntime::skip)
            importState.done = true
            // The import can bring a GUI scale along; start the Look & Feel page from it rather than overwrite it
            if (!Mods.guiSlider) chosenGuiScale = OnboardingFeatures.currentGuiScale().coerceAtLeast(0)
        }
    }
    // The player watches their HUD land, then setup moves on by itself
    // Counted in frames, and the page's button stays live as "Continue", so the page can't be left waiting
    val importLanded = importState?.done == true
    val stillOnImport by rememberUpdatedState(pages.getOrNull(page) == OnboardingStep.ClientImport)
    LaunchedEffect(importLanded) {
        if (!importLanded) return@LaunchedEffect
        val landedOn = page
        val start = withFrameNanos { it }
        while (withFrameNanos { it } - start < IMPORT_LANDED_MS * 1_000_000L) Unit
        // A click on Continue may have just turned the page, before this composition knows
        if (stillOnImport && page == landedOn) advance()
    }

    val current = pages[page.coerceAtMost(pages.lastIndex)]
    val onTerms = current == OnboardingStep.Terms
    val onAccessibility = current == OnboardingStep.Accessibility
    val onCards = current == OnboardingStep.Cards
    val onDone = current == OnboardingStep.Done
    val onClientImport = current == OnboardingStep.ClientImport
    val blurUnanswered = onBlurPage && blurMode == OnboardingFeatures.MOTION_BLUR_UNSET
    val clientUnpicked = onClientImport && handoff == null
    val onNext: () -> Unit = when {
        onTerms -> ({ answerTerms(true) })
        onAccessibility -> leaveAccessibility
        onClientImport && importLanded -> advance
        onClientImport -> bringIn
        else -> advance
    }
    val nextEnabled = !waitingForOptimization && !blurUnanswered && !clientUnpicked
    val nextBlocked = when {
        waitingForOptimization -> "Checking your frame rate. Wait a few seconds or pick manually."
        blurUnanswered -> "Choose a mode to continue."
        clientUnpicked -> "Pick the client you're coming from."
        else -> null
    }
    // Back on a client's page returns to the cards
    val backToClients = onClientImport && handoff != null && !importLanded
    val onBack: (() -> Unit)? = when {
        backToClients -> ({ pickedClient = -1 })
        page > 0 -> ({ page-- })
        else -> null
    }
    if (!onCards) SideEffect { OnboardingKeys.update(page, if (nextEnabled) onNext else null, onBack, nextBlocked) }
    DisposableEffect(Unit) { onDispose { OnboardingKeys.clear() } }
    if (!onAccessibility && !onCards) Announce(pageSpeech(current, page, waitingForOptimization, handoff != null))

    val pageContent: @Composable () -> Unit = {
        if (onCards) {
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Page)) {
                CompositionLocalProvider(LocalLiveTuning provides tuning) {
                    OnboardingCardFlow(
                        topics,
                        choices,
                        CardFlowFrame(PANEL_WIDTH, PANEL_HEIGHT, lobbyHost),
                        CardFlowActions(
                            onLeave = onBack?.let { back -> { cardsDone = false; back() } },
                            onSkip = skipSetup,
                            onFinish = { cardsDone = true; advance() },
                        ),
                        fromEnd = cardsDone,
                    )
                }
            }
        } else if (onDone) {
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Page)) {
                ClosingCard(CardFlowFrame(LocalPanelWidth.current, LocalPanelHeight.current, lobbyHost), onBack, finish)
            }
        } else {
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Page)) {
                when (current) {
                    OnboardingStep.Accessibility -> AccessibilityPage(leaveAccessibility)
                    OnboardingStep.Terms ->
                        TermsPage(
                            legalDocument,
                            { legalDocument = it },
                            if (lobbyHost) LOBBY_TERMS_TOP else TERMS_CONTENT_TOP,
                        )
                    OnboardingStep.LookAndFeel ->
                        LookAndFeelPage(
                            lightTheme, pickLight,
                            uiStyle, pickStyle,
                            launcherSync, glassPill,
                        )
                    OnboardingStep.ClientImport ->
                        ClientImportPage(
                            handoffs, pickedClient, { pickedClient = it }, importState, LocalPanelWidth.current, LocalPanelHeight.current,
                        )
                    OnboardingStep.HudFirst -> HudFirstPage(hudFirst) { hudFirst = it }
                    OnboardingStep.MotionBlur ->
                        if (waitingForOptimization) {
                            OptimizingPage(blurSampleTimedOut) { blurPickedManually = true }
                        } else {
                            MotionBlurPage(
                                blurMode,
                                { blurMode = it },
                                motionBlur,
                                { motionBlur = it },
                                showRecommendation = !blurPickedManually,
                            )
                        }
                    OnboardingStep.Ambience -> AmbiencePage(LocalPanelWidth.current, CONTENT_TOP, CONTENT_BOTTOM)
                    OnboardingStep.Cards, OnboardingStep.Done -> Unit
                }
            }
            val lastPage = page == pages.size - 1
            // Dots only count the pages around this one that share this bar, not the gates before
            // them or the cards and closing card after, which have their own progress
            val dotPages = dotGroup(current)?.let { group -> pages.filter { dotGroup(it) == group } }.orEmpty()
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Bar)) {
                BottomNavigation(
                    page,
                    pages.size,
                    dotIndex = dotPages.indexOf(current),
                    dotCount = if (dotPages.size > 1) dotPages.size else 0,
                    onSkip = if (onAccessibility) leaveAccessibility else skipSetup,
                    onBack = { onBack?.invoke() },
                    backVisible = onBack != null,
                    nextVisible = !clientUnpicked,
                    onNext = onNext,
                    nextEnabled = nextEnabled,
                    allowSkip = onAccessibility || (!onTerms && !onClientImport && !onBlurPage && !lastPage),
                    hint = when {
                        blurUnanswered && !waitingForOptimization -> "Choose a mode to continue"
                        else -> null
                    },
                    nextBlocked = nextBlocked,
                    nextLabel = when {
                        onAccessibility -> StartupAccessibility.continueLabel()
                        onTerms -> "Agree"
                        onClientImport && importState?.failed == true && importState.chosen.isNotEmpty() -> "Import failed. Retry"
                        onClientImport -> if (importLanded || importState?.chosen.isNullOrEmpty()) "Continue" else "Bring it in"
                        else -> null
                    },
                    secondaryLabel = when {
                        onTerms -> "Decline"
                        onClientImport && !importLanded -> "Not now"
                        else -> null
                    },
                    onSecondary = { if (onClientImport) skipImport() else answerTerms(false) },
                    skipFocused = onAccessibility && StartupAccessibility.focused(StartupAccessibility.Control.Skip),
                    nextFocused = onAccessibility && StartupAccessibility.focused(StartupAccessibility.Control.Continue),
                )
            }
        }
    }

    val previewLook = look.takeIf { current == OnboardingStep.LookAndFeel }

    val accessibility = current == OnboardingStep.Accessibility
    val compact = onTerms || accessibility
    if (lobbyHost) {
        val outer = LocalDensity.current
        val panelWidth by animateFloatAsState(if (compact) TERMS_PANEL_WIDTH else PANEL_WIDTH, animationSpec = panelSpec())
        val panelHeight by animateFloatAsState(
            when {
                accessibility -> accessibilityPanelHeight()
                compact -> LOBBY_TERMS_HEIGHT
                else -> PANEL_HEIGHT
            },
            animationSpec = panelSpec(),
        )
        CompositionLocalProvider(
            LocalDensity provides Density(usableScale(outer.density * LOBBY_PANEL_SCALE), usableScale(outer.fontScale)),
            LocalPanelWidth provides panelWidth,
            LocalPanelHeight provides panelHeight,
        ) {
            var grow by remember { mutableStateOf(StartupOverlay.cardGrow) }
            LaunchedEffect(Unit) {
                while (grow < 1f) {
                    withFrameNanos { }
                    grow = StartupOverlay.cardGrow
                }
            }
            val shownWidth = CARD_PILL_WIDTH + (panelWidth - CARD_PILL_WIDTH) * grow
            val shownHeight = CARD_PILL_HEIGHT + (panelHeight - CARD_PILL_HEIGHT) * grow
            val rise = (1f - grow) * (CARD_PILL_CENTER - panelHeight / 2f)
            Box(modifier.width(PANEL_WIDTH.dp), contentAlignment = Alignment.Center) {
                OnboardingPanel(
                    Modifier.offset(0.dp, rise.dp).size(shownWidth.dp, shownHeight.dp),
                    previewLook,
                    lobbyHost = true,
                    surface = { it.panel(sceneFrost = previewLook == null) },
                ) {
                    Box(
                        Modifier
                            .wrapContentSize(Alignment.TopStart, unbounded = true)
                            .offset(((shownWidth - panelWidth) / 2f).dp, ((shownHeight - panelHeight) / 2f - rise).dp)
                            .size(panelWidth.dp, panelHeight.dp)
                            .graphicsLayer { alpha = ((grow - CARD_CONTENT_DELAY) / (1f - CARD_CONTENT_DELAY)).coerceIn(0f, 1f) },
                    ) { pageContent() }
                }
            }
        }
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().a11yRoot()) {
        val effectiveGuiScale = if (chosenGuiScale <= 0) maxGuiScale else minOf(chosenGuiScale, maxGuiScale)
        val containFit = minOf(maxWidth.value / DESIGN_WIDTH, maxHeight.value / DESIGN_HEIGHT)
            .takeIf { it.isFinite() && it > 0f } ?: 1f
        val scale = minOf(effectiveGuiScale / REFERENCE_GUI_SCALE, containFit) * UI_SCALE * GUI_DENSITY_TRIM
        val panelWidth by animateFloatAsState(
            if (compact) TERMS_PANEL_WIDTH else PANEL_WIDTH,
            animationSpec = panelSpec(),
        )
        val panelHeight by animateFloatAsState(
            when {
                accessibility -> accessibilityPanelHeight()
                compact -> TERMS_PANEL_HEIGHT
                else -> PANEL_HEIGHT
            },
            animationSpec = panelSpec(),
        )
        CompositionLocalProvider(
            LocalDensity provides scaledDensity(scale),
            LocalPanelWidth provides panelWidth,
            LocalPanelHeight provides panelHeight,
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .requiredSize(DESIGN_WIDTH.dp, DESIGN_HEIGHT.dp),
            ) {
                OnboardingPanel(
                    Modifier
                        .offset(((DESIGN_WIDTH - panelWidth) / 2f).dp, ((DESIGN_HEIGHT - panelHeight) / 2f).dp)
                        .size(panelWidth.dp, panelHeight.dp),
                    previewLook,
                    surface = {
                        if (polyGlassTheme) {
                            it.themedSurface(SurfaceKind.Panel, border = CardBorder.None).glassContour(PolyTheme.current.backgroundShape)
                        } else {
                            it.themedSurface(SurfaceKind.Panel)
                        }
                    },
                    content = pageContent,
                )
            }
        }
    }
}

@Composable
private fun OnboardingPanel(
    modifier: Modifier,
    previewLook: OnboardingLook?,
    lobbyHost: Boolean = false,
    surface: @Composable (Modifier) -> Modifier,
    content: @Composable () -> Unit,
) {
    if (previewLook == null) {
        Box(surface(modifier)) { content() }
    } else {
        OnboardingLookTransition(modifier, previewLook, lobbyHost, surface, content)
    }
}

/** Which side of each card the player is on now, for a redo to start from */
private fun choicesInUse(reads: ModReads): Map<LiveTweak, Boolean> =
    reads.current + (LiveTweak.SPRINT to (OnboardingFeatures.currentToggleSprint() ?: PolyPlusConfig.onboardingToggleSprint))

private fun saveModSettings(offeredCards: List<ModCard>, touched: Set<ModCard>) {
    val available = OnboardingFeatures.availableCards
    fun settled(card: ModCard, current: Boolean) =
        OnboardingFeatures.settledAfterRun(card, offeredCards, available, touched, current, card.answered)
    PolyPlusConfig.onboardingFireOverlaySettled = settled(ModCard.FIRE_OVERLAY, PolyPlusConfig.onboardingFireOverlaySettled)
    PolyPlusConfig.onboardingShieldHeightSettled = settled(ModCard.SHIELD_HEIGHT, PolyPlusConfig.onboardingShieldHeightSettled)
    PolyPlusConfig.onboardingMountOpacitySettled = settled(ModCard.MOUNT, PolyPlusConfig.onboardingMountOpacitySettled)
    PolyPlusConfig.onboardingWaveyCapesSettled = settled(ModCard.CAPES, PolyPlusConfig.onboardingWaveyCapesSettled)
    PolyPlusConfig.onboardingSkinLayersSettled = settled(ModCard.SKIN_LAYERS, PolyPlusConfig.onboardingSkinLayersSettled)
    PolyPlusConfig.onboardingGammaSettled = settled(ModCard.GAMMA, PolyPlusConfig.onboardingGammaSettled)
    PolyPlusConfig.onboardingDynamicLightsSettled = settled(ModCard.DYNAMIC_LIGHTS, PolyPlusConfig.onboardingDynamicLightsSettled)
    OnboardingFeatures.markAnswered(available)
}

@Composable
private fun LookAndFeelPage(
    lightTheme: Boolean,
    onLightTheme: (Boolean) -> Unit,
    uiStyle: Int,
    onUiStyle: (Int) -> Unit,
    launcherSync: Boolean,
    glassPill: GlassModePill,
) {
    Header("Let’s configure the", "Look & Feel")
    if (launcherSync) LauncherSyncNote()
    val colorsHeight = LABEL_HEIGHT + 32f
    val styleHeight = LABEL_HEIGHT + 155f
    val scaleHeight = LABEL_HEIGHT + 32f + SECTION_GAP
    val total = colorsHeight + SECTION_GAP + styleHeight + scaleHeight
    var y = CONTENT_TOP + ((CONTENT_BOTTOM - CONTENT_TOP) - total) / 2f
    SectionHeader("UI Colors", Modifier.offset(232.dp, y.dp).width(198.dp), eyebrow = false)
    val modePosition = Modifier.offset(232.dp, (y + LABEL_HEIGHT).dp)
    val darkIcon = MAIN_MENU_ASSETS + "moon-star.svg"
    val lightIcon = ONBOARDING_ASSETS + "sun.svg"
    if (uiStyle == OnboardingFeatures.UI_STYLE_POLYGLASS) {
        GlassModePicker(modePosition, lightTheme, glassPill, darkIcon, lightIcon, onLightTheme)
    } else {
        Row(modePosition, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ChoiceButton("Dark", darkIcon, !lightTheme, 198f, option = true) { onLightTheme(false) }
            ChoiceButton("Light", lightIcon, lightTheme, 198f, option = true) { onLightTheme(true) }
        }
    }
    y += colorsHeight + SECTION_GAP
    SectionHeader("UI Style", Modifier.offset(232.dp, y.dp).width(198.dp), eyebrow = false)
    val previewLight = PolyTheme.current.isLightTheme
    Row(Modifier.offset(232.dp, (y + LABEL_HEIGHT).dp), horizontalArrangement = Arrangement.spacedBy(STYLE_CARD_GAP.dp)) {
        UiStyleOptions.forEach { option ->
            StyleCard(option, OnboardingFeatures.uiStyleTheme(option.style, previewLight), uiStyle == option.style) { onUiStyle(option.style) }
        }
    }
    y += styleHeight + SECTION_GAP
    UiScaleSection(y)
}

@Composable
private fun LauncherSyncNote() {
    Row(
        Modifier.offset(0.dp, SYNC_NOTE_Y.dp).width(LocalPanelWidth.current.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(name = MAIN_MENU_ASSETS + "refresh-cw-01.svg", contentDescription = null, tint = PolyTheme.current.mutedText, modifier = Modifier.size(13.dp))
        Text(
            "Synced with your launcher",
            color = PolyTheme.current.mutedText,
            style = PolyTheme.current.typography.caption,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** OneClient's own interface scale (OneConfig's UI Scale), not Minecraft's GUI scale */
@Composable
private fun UiScaleSection(y: Float) {
    SectionHeader("UI Scale", Modifier.offset(232.dp, y.dp).width(198.dp), eyebrow = false)
    val steps = ((ClientUiScale.MAX - ClientUiScale.MIN) / ClientUiScale.STEP).roundToInt()
    fun toPercent(p: Float): Float = ClientUiScale.MIN + (p * steps).roundToInt() * ClientUiScale.STEP
    var percent by remember { mutableFloatStateOf(ClientUiScale.get()) }
    Row(Modifier.offset(232.dp, (y + LABEL_HEIGHT).dp), verticalAlignment = Alignment.CenterVertically) {
        OnboardingSlider(
            progress = ((percent - ClientUiScale.MIN) / (ClientUiScale.MAX - ClientUiScale.MIN)).coerceIn(0f, 1f),
            width = 332f,
            label = "UI Scale",
            valueText = { p -> "${toPercent(p).roundToInt()}%" },
            keyStep = 1f / steps,
            // Applied on release: rescaling every frame of a drag would move the slider out from under the pointer
            onRelease = { ClientUiScale.set(percent) },
        ) { p -> percent = toPercent(p) }
        Spacer(Modifier.width(18.dp))
        ValueBadge("${percent.roundToInt()}%", 64.dp, 26.dp, Alignment.CenterEnd)
    }
}

private object ClientUiScale {
    const val MIN = 50f
    const val MAX = 200f
    const val STEP = 5f

    fun get(): Float = runCatching { ThemeConfig.uiScale }.getOrDefault(100f).coerceIn(MIN, MAX)

    fun set(percent: Float) {
        runCatching {
            val config = ThemeConfig.INSTANCE
            val property = config?.getTree()?.getProp("uiScale")
            // Through the tree so OneConfig's callback rescales open menus right away
            if (config != null && property != null) {
                property.setAs(percent)
                config.save()
            } else {
                ThemeConfig.uiScale = percent
            }
        }
    }
}

@Composable
internal fun ValueBadge(value: String, width: Dp, height: Dp, alignment: Alignment = Alignment.Center, dimmed: Boolean = false) {
    val disabledAlpha = PolyTheme.current.disabledAlpha
    Box(
        Modifier.width(width).height(height).graphicsLayer { alpha = if (dimmed) disabledAlpha else 1f },
        contentAlignment = alignment,
    ) { Badge(value) }
}

@Composable
internal fun OnboardingSlider(
    progress: Float,
    width: Float,
    enabled: Boolean = true,
    label: String? = null,
    valueText: ((Float) -> String)? = null,
    keyStep: Float = SLIDER_KEY_STEP,
    onRelease: () -> Unit = {},
    onProgress: (Float) -> Unit,
) {
    Slider(
        value = progress,
        onValueChange = onProgress,
        modifier = Modifier.width(width.dp),
        enabled = enabled,
        onValueChangeFinished = { onRelease().also { playUiSound(UiSound.Click) } },
        size = ControlSize.Compact,
        keyStep = keyStep,
        contentDescription = label,
        valueDescription = valueText,
        sound = null,
    )
}

@Composable
internal fun Header(kicker: String, title: String) {
    val width = LocalPanelWidth.current
    Text(kicker, modifier = Modifier.offset(0.dp, 35.dp).width(width.dp), style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
    Text(title, modifier = Modifier.offset(0.dp, 66.dp).width(width.dp), style = PolyTheme.current.typography.body.copy(fontSize = 32.sp), textAlign = TextAlign.Center)
}

@Composable
private fun LockupHeader() {
    val width = LocalPanelWidth.current
    val ink = SocialTextPrimary.toArgb()
    SideEffect { StartupOverlay.cardInk = ink }
    Text("Welcome to", modifier = Modifier.offset(0.dp, 28.dp).width(width.dp), style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
    Row(
        Modifier.offset(0.dp, 56.dp).width(width.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.onGloballyPositioned { StartupOverlay.cardMark = StartupOverlay.place(it) }) { LobbyIcon("logo", size = 36.dp) }
        Box(Modifier.onGloballyPositioned { StartupOverlay.cardWord = StartupOverlay.place(it) }) {
            Text("ONECLIENT", style = PolyTheme.current.typography.body.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.2.sp, fontFamily = Outfit), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun AccessibilityPage(onLeave: () -> Unit) {
    val leave by rememberUpdatedState(onLeave)
    DisposableEffect(Unit) {
        StartupAccessibility.attach { leave() }
        onDispose { StartupAccessibility.detach() }
    }
    val panelWidth = LocalPanelWidth.current
    val prompt = StartupAccessibility.promptText()
    val settings = remember { accessibilitySettings() }
    val rows = remember(settings) {
        if (settings.size % 2 == 1) listOf(settings.take(1)) + settings.drop(1).chunked(2) else settings.chunked(2)
    }
    val rowWidth = panelWidth - ACCESSIBILITY_MARGIN * 2f
    LockupHeader()
    if (prompt.isNotEmpty()) {
        Text(
            prompt,
            modifier = Modifier.offset(ACCESSIBILITY_MARGIN.dp, ACCESSIBILITY_TEXT_Y.dp).width(rowWidth.dp),
            color = PolyTheme.current.mutedText,
            style = PolyTheme.current.typography.body,
            textAlign = TextAlign.Center,
        )
    }
    Column(Modifier.offset(ACCESSIBILITY_MARGIN.dp, ACCESSIBILITY_ROWS_Y.dp), verticalArrangement = Arrangement.spacedBy(ACCESSIBILITY_GAP.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ACCESSIBILITY_GAP.dp)) {
                row.forEach { control ->
                    ChoiceButton(
                        StartupAccessibility.label(control),
                        accessibilityIcon(control),
                        StartupAccessibility.selected(control),
                        (rowWidth - ACCESSIBILITY_GAP * (row.size - 1)) / row.size,
                        enabled = control != StartupAccessibility.Control.Narrator || StartupAccessibility.narratorAvailable(),
                        focused = StartupAccessibility.focused(control),
                        chip = true,
                    ) { StartupAccessibility.activate(control) }
                }
            }
        }
    }
    StandardStartupLink(Modifier.offset(0.dp, (LocalPanelHeight.current - NAV_BOTTOM_INSET - ACCESSIBILITY_LINK_INSET).dp))
}

private fun accessibilitySettings(): List<StartupAccessibility.Control> =
    StartupAccessibility.controls().filter {
        it != StartupAccessibility.Control.Standard && it != StartupAccessibility.Control.Skip && it != StartupAccessibility.Control.Continue
    }

private fun accessibilityPanelHeight(): Float {
    val rows = (accessibilitySettings().size + 1) / 2
    return ACCESSIBILITY_PANEL_HEIGHT + (rows - ACCESSIBILITY_BASE_ROWS).coerceAtLeast(0) * (ACCESSIBILITY_ROW_HEIGHT + ACCESSIBILITY_GAP)
}

private fun panelSpec(): AnimationSpec<Float> = Motion.spec(spring())

private fun accessibilityIcon(control: StartupAccessibility.Control): String = MAIN_MENU_ASSETS + when (control) {
    StartupAccessibility.Control.Narrator -> "message-chat-circle.svg"
    StartupAccessibility.Control.Sounds -> "headphones-02.svg"
    StartupAccessibility.Control.Accessibility -> "settings-02.svg"
    StartupAccessibility.Control.ReducedMotion -> "pause-circle.svg"
    else -> "globe-01.svg"
}

@Composable
private fun StandardStartupLink(modifier: Modifier) {
    val focused = StartupAccessibility.focused(StartupAccessibility.Control.Standard)
    Box(modifier.width(LocalPanelWidth.current.dp), contentAlignment = Alignment.Center) {
        LinkText(
            StartupAccessibility.label(StartupAccessibility.Control.Standard),
            { StartupAccessibility.activate(StartupAccessibility.Control.Standard) },
            style = PolyTheme.current.typography.body.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Light,
                textDecoration = if (focused) TextDecoration.Underline else TextDecoration.None,
            ),
        )
    }
}

@Composable
private fun ChoiceButton(
    label: String,
    icon: String,
    selected: Boolean,
    width: Float,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    focused: Boolean = false,
    option: Boolean = false,
    chip: Boolean = false,
    blocked: String? = null,
    onClick: () -> Unit,
) {
    val theme = PolyTheme.current
    val chipped = option || chip
    val frame = modifier
        .width(width.dp)
        .height(32.dp)
        .then(if (focused) Modifier.border(FOCUS_BORDER_WIDTH.dp, theme.textColor, if (chipped) ChipDefaults.shape else ButtonDefaults.shape) else Modifier)
    if (chipped) {
        Chip(
            label,
            selected,
            onClick,
            frame,
            icon = icon,
            enabled = enabled,
            role = if (option) A11yRole.Option else A11yRole.Button,
        )
        return
    }
    val style = if (primary) ControlStyle.Primary else ControlStyle.Secondary
    val message = blocked.takeIf { !enabled }
    TextButton(
        label,
        if (message != null) ({ A11y.say(message, true) }) else onClick,
        if (message != null) frame.graphicsLayer { alpha = theme.disabledAlpha } else frame,
        style = style,
        enabled = enabled || message != null,
        leading = { Icon(name = icon, contentDescription = null, tint = ButtonDefaults.contentColor(style), modifier = Modifier.size(17.dp)) },
        contentDescription = message?.let { "$label, unavailable. $it" },
        sound = if (message != null) null else UiSound.Click,
    )
}

private class UiStyleOption(val style: Int, val label: String, val caption: String, val glass: Boolean)

private val UiStyleOptions = listOf(
    UiStyleOption(OnboardingFeatures.UI_STYLE_POLYFROSTED, "Polyfrost", "Frosted panels, the OneConfig look", glass = false),
    UiStyleOption(OnboardingFeatures.UI_STYLE_POLYGLASS, "PolyGlass", "See-through glass over your game", glass = true),
    UiStyleOption(OnboardingFeatures.UI_STYLE_MINECRAFT, "Minecraft", "Blocky, like the vanilla menus", glass = false),
)

private val StylePreviewBackdrop = Brush.verticalGradient(
    0f to Color(0xFF4F86D1),
    0.58f to Color(0xFFA3CBEF),
    0.59f to Color(0xFF5E9E3A),
    1f to Color(0xFF3B6A25),
)

private val StylePreviewSheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0.04f)))

@Composable
private fun StyleCard(option: UiStyleOption, theme: PolyThemeData, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.size(STYLE_CARD_WIDTH.dp, 155.dp)
            .themedSurface(SurfaceKind.Card)
            .selectableCard(selected, onClick, "${option.label} style. ${option.caption}")
            .padding(9.dp),
    ) {
        UiPreview(option, theme)
        Spacer(Modifier.height(7.dp))
        Text(option.label, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium, fontFamily = theme.fontFamily), maxLines = 1, softWrap = false)
        Spacer(Modifier.height(2.dp))
        val captionInk = if (polyGlassTheme) SocialTextPrimary.copy(alpha = 0.82f) else PolyTheme.current.mutedText
        Text(option.caption, color = captionInk, style = PolyTheme.current.typography.caption, maxLines = 2)
    }
}

@Composable
private fun UiPreview(option: UiStyleOption, theme: PolyThemeData) {
    val accent = PolyTheme.accent
    val window = theme.shapes.medium
    val small = theme.shapes.small
    Box(Modifier.size(STYLE_PREVIEW_WIDTH.dp, STYLE_PREVIEW_HEIGHT.dp).clip(PolyTheme.shape(4.dp)).background(StylePreviewBackdrop)) {
        val windowModifier = Modifier.fillMaxSize().padding(8.dp, 7.dp).clip(window)
        Row(windowModifier.background(theme.pageBackground).border(1.dp, theme.borderColor, window)) {
            Column(
                Modifier.width(26.dp).fillMaxHeight().background(theme.sidebarBackground).padding(5.dp, 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.size(16.dp, 4.dp).clip(small).background(accent))
                repeat(3) {
                    Box(Modifier.width(if (it == 0) 11.dp else 16.dp).height(3.dp).clip(small).background(if (it == 0) theme.textColorSecondary else theme.textColor))
                }
            }
            Column(Modifier.fillMaxSize().padding(5.dp, 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(24.dp, 4.dp).clip(small).background(theme.textColor))
                repeat(2) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { column ->
                            Box(Modifier.size(17.dp, 15.dp).clip(small).background(theme.modCardBackground).border(0.5.dp, theme.borderColor, small)) {
                                val bar = if (row == 0 && column == 0) accent else theme.textColorSecondary
                                Box(Modifier.align(Alignment.BottomStart).padding(3.dp).size(9.dp, 2.dp).clip(small).background(bar))
                            }
                        }
                    }
                }
            }
        }
        if (option.glass) Box(windowModifier.background(StylePreviewSheen))
    }
}

/** A bottom button's width: the usual 100, more for a longer label */
private fun navButtonWidth(label: String): Float = maxOf(100f, NAV_BUTTON_ROOM + label.length * NAV_BUTTON_CHAR)

private const val NAV_BUTTON_ROOM = 60f
private const val NAV_BUTTON_CHAR = 7.5f

@Composable
private fun BottomNavigation(
    page: Int,
    pageCount: Int,
    dotIndex: Int,
    dotCount: Int,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    backVisible: Boolean = page > 0,
    /** Off where picking a choice on the page moves on by itself */
    nextVisible: Boolean = true,
    onNext: () -> Unit,
    nextEnabled: Boolean = true,
    allowSkip: Boolean = true,
    nextLabel: String? = null,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    hint: String? = null,
    nextBlocked: String? = null,
    skipFocused: Boolean = false,
    nextFocused: Boolean = false,
) {
    val panelWidth = LocalPanelWidth.current
    val buttonY = LocalPanelHeight.current - NAV_BOTTOM_INSET
    val nextText = nextLabel ?: if (page == pageCount - 1) "Finish" else "Next"
    // Wide enough for the label beside its icon; "Bring it in" doesn't fit the usual width
    val nextWidth = navButtonWidth(nextText)
    val secondaryWidth = secondaryLabel?.let(::navButtonWidth) ?: 100f
    val nextX = if (nextVisible) panelWidth - 26f - nextWidth else panelWidth - 26f + 14f
    if (!backVisible) {
        if (allowSkip) {
            ChoiceButton("Skip", MAIN_MENU_ASSETS + "x-close.svg", false, 100f, Modifier.offset(26.dp, buttonY.dp), focused = skipFocused, onClick = onSkip)
        }
    } else {
        ChoiceButton("Back", "assets/polyplus/ico/left-arrow.svg", false, 100f, Modifier.offset(26.dp, buttonY.dp), onClick = onBack)
        if (allowSkip) {
            Box(
                Modifier
                    .offset((26f + 100f + 14f).dp, buttonY.dp)
                    .size(SECONDARY_ACTION_WIDTH.dp, 32.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                TextButton(
                    "Skip setup",
                    onSkip,
                    Modifier.offset(x = -ButtonDefaults.horizontalPadding(ControlSize.Compact)),
                    style = ControlStyle.Ghost,
                    size = ControlSize.Compact,
                )
            }
        }
    }
    if (secondaryLabel != null) {
        ChoiceButton(
            secondaryLabel,
            MAIN_MENU_ASSETS + "x-close.svg",
            false,
            secondaryWidth,
            Modifier.offset((nextX - secondaryWidth - 14f).dp, buttonY.dp),
            onClick = onSecondary,
        )
    } else if (hint != null) {
        Box(
            Modifier
                .offset((nextX - HINT_WIDTH - 14f).dp, buttonY.dp)
                .size(HINT_WIDTH.dp, 32.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(hint, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.label, textAlign = TextAlign.End)
        }
    }
    if (nextVisible) {
        ChoiceButton(
            nextText,
            "assets/polyplus/ico/right-arrow.svg",
            false,
            nextWidth,
            Modifier.offset(nextX.dp, buttonY.dp),
            primary = true,
            enabled = nextEnabled,
            focused = nextFocused,
            blocked = nextBlocked,
            onClick = onNext,
        )
    }
    if (dotCount == 0) return
    val dotsWidth = dotCount * 17f - 5f
    val dotsX = (panelWidth - dotsWidth) / 2f
    if (secondaryLabel != null && dotsX + dotsWidth > nextX - secondaryWidth - 14f - 8f) return
    Row(
        Modifier.offset(dotsX.dp, (buttonY + 10f).dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(dotCount) { index ->
            Box(
                Modifier.size(if (index == dotIndex) 12.dp else 10.dp)
                    .clip(PolyTheme.shape(8.dp))
                    .background(if (index == dotIndex) SocialTextPrimary.copy(alpha = 0.5f) else PolyTheme.current.componentBackground)
                    .border(1.dp, SocialTextPrimary.copy(alpha = if (index == dotIndex) 0.8f else 0.4f), PolyTheme.shape(8.dp)),
            )
        }
    }
}

@Composable
private fun TermsPage(
    document: LegalDocument?,
    onDocument: (LegalDocument) -> Unit,
    top: Float,
) {
    LaunchedEffect(Unit) {
        if (document == null) LegalDocuments.load().onSuccess(onDocument)
    }

    val panelWidth = LocalPanelWidth.current
    if (top > TERMS_CONTENT_TOP) {
        if (StartupOverlay.enabled()) LockupHeader() else Header("Welcome to", "OneClient")
    }
    Box(
        Modifier
            .offset(0.dp, top.dp)
            .size(panelWidth.dp, (LocalPanelHeight.current - NAV_BOTTOM_INSET - 14f - top).dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Agree to the", style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
                TermsLink("Terms of Service") {
                    ClientPlatform.openUri(document?.resolvedTermsUrl ?: LegalDocuments.TERMS_URL)
                }
                Text("and", style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
                TermsLink("Privacy Policy") {
                    ClientPlatform.openUri(document?.resolvedPrivacyUrl ?: LegalDocuments.PRIVACY_URL)
                }
                Text("to use online features.", style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
            }
            Text(
                TERMS_NOTE,
                modifier = Modifier.width((panelWidth - 80f).dp),
                color = PolyTheme.current.mutedText,
                style = PolyTheme.current.typography.small,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TermsLink(label: String, onClick: () -> Unit) {
    LinkText(
        label,
        onClick,
        style = PolyTheme.current.typography.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline),
    )
}

internal object OnboardingKeyCapture {
    @Volatile
    var pending: ((InputConstants.Key?) -> Unit)? = null

    fun capture(key: Int): Boolean {
        val capture = pending ?: return false
        capture(
            if (key == InputConstants.KEY_ESCAPE || Controllers.isDispatching) {
                null
            } else {
                //? if >= 26.3 || = 1.8.9 {
                InputConstants.Type.KEYBOARD.getOrCreate(key)
                //?} else {
                /*InputConstants.Type.KEYSYM.getOrCreate(key)
                *///?}
            },
        )
        return true
    }
}

internal object OnboardingKeys {
    private const val PAGE_SETTLE_MS = 350L

    private var page = -1
    private var pageAt = 0L
    private var next: (() -> Unit)? = null
    private var back: (() -> Unit)? = null
    private var blocked: String? = null
    private var left: (() -> Unit)? = null
    private var right: (() -> Unit)? = null

    fun update(
        page: Int,
        next: (() -> Unit)?,
        back: (() -> Unit)?,
        blocked: String?,
        left: (() -> Unit)? = null,
        right: (() -> Unit)? = null,
    ) {
        if (page != this.page) {
            this.page = page
            pageAt = System.currentTimeMillis()
        }
        this.next = next
        this.back = back
        this.blocked = blocked
        this.left = left
        this.right = right
    }

    fun clear() {
        page = -1
        next = null
        back = null
        blocked = null
        left = null
        right = null
    }

    fun handle(key: Int): Boolean {
        if (OnboardingKeyCapture.pending != null) return false
        when (key) {
            InputConstants.KEY_ESCAPE -> if (!BackStack.dispatch()) (back ?: return false)()
            InputConstants.KEY_LEFT -> if (LobbyA11y.keyboardFocused()) return false else (left ?: return false)()
            InputConstants.KEY_RIGHT -> if (LobbyA11y.keyboardFocused()) return false else (right ?: return false)()
            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                // A popup such as the enlarged HUD preview is on top of the page's buttons
                if (LobbyA11y.keyboardFocused() || Controllers.isDispatching || BackStack.hasOpen) return false
                if (System.currentTimeMillis() - pageAt < PAGE_SETTLE_MS) return true
                val action = next
                when {
                    action != null -> action()
                    blocked != null -> A11y.say(blocked.orEmpty(), true)
                    else -> return false
                }
            }
            else -> return false
        }
        return true
    }
}

@Composable
private fun HudFirstPage(hudFirst: Boolean, onHudFirst: (Boolean) -> Unit) {
    Header("Continuing with", "OneConfig Keybind")
    Column(
        Modifier.fillMaxSize().padding(top = CONTENT_TOP.dp, bottom = (PANEL_HEIGHT - CONTENT_BOTTOM).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            HUD_FIRST_TEXT,
            modifier = Modifier.width(460.dp),
            color = PolyTheme.current.mutedText,
            style = PolyTheme.current.typography.label,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            HudFirstCard("Mods Menu", "mods-menu.png", !hudFirst) { onHudFirst(false) }
            HudFirstCard("HUD Editor", "hud-editor.png", hudFirst) { onHudFirst(true) }
        }
    }
}

@Composable
private fun HudFirstCard(label: String, shot: String, selected: Boolean, onClick: () -> Unit) {
    val image = remember(shot) { loadOnboardingImage(HUD_FIRST_ASSETS + shot) }
    Box(Modifier.width(MOD_ORDER_CARD_WIDTH.dp).themedSurface(SurfaceKind.Card).cardSelection(selected)) {
        Column(
            Modifier.padding(MOD_ORDER_CARD_PADDING.dp, MOD_ORDER_CARD_PADDING.dp, MOD_ORDER_CARD_PADDING.dp, 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shape = PolyTheme.shape(6.dp)
            Box(
                Modifier
                    .size(HUD_FIRST_PREVIEW_WIDTH.dp, HUD_FIRST_PREVIEW_HEIGHT.dp)
                    .clip(shape)
                    .background(PreviewBackground)
                    .border(1.dp, SocialPanelBorderBrush, shape),
            ) {
                Canvas(Modifier.fillMaxSize()) { image?.let { drawCover(it, size.width, size.height) } }
            }
            Spacer(Modifier.height(10.dp))
            Text(label, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
        }
        Box(
            Modifier.matchParentSize().selectableCard(
                selected, onClick, "Open the $label first",
                style = SelectionDefaults.Card.copy(ringWidth = 0.dp, fillAlpha = 0f),
            ),
        )
    }
}

/**
 * Whether the OneConfig keybind question is still owed. Also checked by [onboardingPending], so a player who finished
 * setup before this question existed gets it on their next launch.
 */
internal fun hudFirstPending(): Boolean = !PolyPlusConfig.hudFirstAsked && HudFirst.supported

/** Whether the OneClient watermark question is still owed; also checked by [onboardingPending] */
internal fun watermarkPending(): Boolean = LauncherEnvironment.isOneClient && !PolyPlusConfig.watermarkAsked

/** `OneConfigConfig.hudFirst` is newer than the OneConfig we compile against, so the page only shows when the field exists. */
private object HudFirst {
    private val field = runCatching { OneConfigConfig::class.java.getField("hudFirst") }.getOrNull()
    val supported get() = field != null

    fun get(): Boolean = runCatching {
        loaded()
        field?.getBoolean(null)
    }.getOrNull() ?: false

    fun set(value: Boolean) {
        val field = field ?: return
        runCatching {
            loaded()
            field.setBoolean(null, value)
            OneConfigConfig.INSTANCE?.save()
        }
    }

    // The tree is built lazily; until then save() is a no-op and the first load overwrites the field from disk
    private fun loaded() {
        val config = OneConfigConfig.INSTANCE ?: return
        if (config.getTree() == null) config.preload()
    }
}

@Composable
private fun OptimizingPage(showPickManually: Boolean, onPickManually: () -> Unit) {
    Header("Continuing with", "Motion Blur")
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val angle by Motion.animateInfiniteFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), "spin")
        Icon(name = MAIN_MENU_ASSETS + "loading-02.svg", contentDescription = null, tint = PolyTheme.accent, modifier = Modifier.size(40.dp).rotate(angle))
        Spacer(Modifier.height(18.dp))
        Text("Checking your frame rate… (about 6 seconds)", modifier = Modifier.width(PANEL_WIDTH.dp), style = PolyTheme.current.typography.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Measuring your frame rate to pick the best motion blur settings.",
            modifier = Modifier.width(460.dp),
            color = PolyTheme.current.mutedText,
            style = PolyTheme.current.typography.label,
            textAlign = TextAlign.Center,
        )
        if (showPickManually) {
            Spacer(Modifier.height(18.dp))
            ChoiceButton(
                "Pick manually",
                ONBOARDING_ASSETS + "chevron-selector.svg",
                false,
                150f,
                onClick = onPickManually,
            )
        }
    }
}

@Composable
private fun MotionBlurPage(
    blurMode: Int,
    onBlurMode: (Int) -> Unit,
    motionBlur: Int,
    onMotionBlur: (Int) -> Unit,
    showRecommendation: Boolean,
) {
    Header("Continuing with", "Motion Blur")

    val recommended = if (showRecommendation && AdaptiveBlurDefaults.sampled) {
        AdaptiveBlurDefaults.recommendedMode
    } else {
        OnboardingFeatures.MOTION_BLUR_UNSET
    }
    Row(
        Modifier.offset(BLUR_CARDS_X.dp, BLUR_CARDS_Y.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        MotionBlurModeCard(
            "Disabled",
            MAIN_MENU_ASSETS + "x-close.svg",
            "No motion blur at all. You get the most performance with this option.",
            HUD_GREEN,
            300,
            blurMode == OnboardingFeatures.MOTION_BLUR_DISABLED,
            recommended == OnboardingFeatures.MOTION_BLUR_DISABLED,
        ) { onBlurMode(OnboardingFeatures.MOTION_BLUR_DISABLED) }
        MotionBlurModeCard(
            "Performance",
            ONBOARDING_ASSETS + "zap.svg",
            "Lighter motion blur, with fewer samples per frame and no hand blur option.",
            HUD_GOLD,
            225,
            blurMode == OnboardingFeatures.MOTION_BLUR_PERFORMANCE,
            recommended == OnboardingFeatures.MOTION_BLUR_PERFORMANCE,
        ) { onBlurMode(OnboardingFeatures.MOTION_BLUR_PERFORMANCE) }
        MotionBlurModeCard(
            "Quality",
            "assets/polyplus/ico/stars.svg",
            "Best for 200+ FPS. Heaviest on performance.",
            HUD_RED,
            200,
            blurMode == OnboardingFeatures.MOTION_BLUR_QUALITY,
            recommended == OnboardingFeatures.MOTION_BLUR_QUALITY,
        ) { onBlurMode(OnboardingFeatures.MOTION_BLUR_QUALITY) }
    }

    val blurOff = blurMode != OnboardingFeatures.MOTION_BLUR_PERFORMANCE &&
        blurMode != OnboardingFeatures.MOTION_BLUR_QUALITY
    val disabledAlpha = PolyTheme.current.disabledAlpha
    SectionHeader("Blur Strength", Modifier.offset(232.dp, BLUR_STRENGTH_LABEL_Y.dp).width(198.dp), eyebrow = false)
    BlurStrengthSlider(motionBlur, blurOff, onMotionBlur)
    MotionBlurPreview(
        if (blurOff) 0 else motionBlur,
        Modifier.offset(233.5.dp, BLUR_PREVIEW_Y.dp).size(413.dp, BLUR_PREVIEW_HEIGHT.dp)
            .graphicsLayer { alpha = if (blurOff) disabledAlpha else 1f },
    )
}

@Composable
private fun BlurStrengthSlider(motionBlur: Int, disabled: Boolean, onMotionBlur: (Int) -> Unit) {
    val steps = MOTION_BLUR_MAX - MOTION_BLUR_MIN
    Row(
        Modifier.offset(232.dp, BLUR_SLIDER_Y.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnboardingSlider(
            progress = ((motionBlur - MOTION_BLUR_MIN).toFloat() / steps).coerceIn(0f, 1f),
            width = 332f,
            enabled = !disabled,
            label = "Blur Strength",
            valueText = { fraction -> (MOTION_BLUR_MIN + (fraction * steps).roundToInt()).toString() },
            keyStep = 1f / steps,
        ) { fraction -> onMotionBlur(MOTION_BLUR_MIN + (fraction * steps).roundToInt()) }
        Spacer(Modifier.width(18.dp))
        ValueBadge(if (disabled) "Off" else motionBlur.toString(), 64.dp, 26.dp, Alignment.CenterEnd, dimmed = disabled)
    }
}

@Composable
private fun MotionBlurModeCard(
    title: String,
    icon: String,
    description: String,
    impactColor: Color,
    exampleFps: Int,
    selected: Boolean,
    recommended: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(MODE_CARD_WIDTH.dp, MODE_CARD_HEIGHT.dp)
            .themedSurface(SurfaceKind.Card)
            .selectableCard(selected, onClick, "$title${if (recommended) ", recommended" else ""}. $description"),
    ) {
        Column(
            Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = MODE_CARD_FOOTER.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(name = icon, contentDescription = null, tint = if (selected) PolyTheme.accent else SocialTextPrimary, modifier = Modifier.size(18.dp))
                Text(title, style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(9.dp))
            Text(
                description,
                modifier = Modifier.width((MODE_CARD_WIDTH - 32f).dp).heightIn(min = MODE_CARD_DESC_HEIGHT.dp),
                color = PolyTheme.current.mutedText,
                style = PolyTheme.current.typography.small,
                textAlign = TextAlign.Start,
            )
            Spacer(Modifier.weight(1f))
            FpsHud(exampleFps, impactColor, Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.weight(1f))
        }
        if (recommended) {
            Text(
                "Recommended",
                modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp),
                color = PolyTheme.accent.takeIf { it.contrastAgainst(PolyTheme.current.popupBackground) >= MIN_TEXT_CONTRAST } ?: SocialTextPrimary,
                style = PolyTheme.current.typography.caption.copy(fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FpsHud(fps: Int, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(PolyTheme.shape(HUD_RADIUS.dp))
            .background(PolyTheme.current.onMediaShadow.copy(alpha = HUD_BACKGROUND_ALPHA))
            .padding(HUD_PADDING.dp),
    ) {
        val style = TextStyle(fontSize = HUD_TEXT_SIZE.sp, fontFamily = MinecraftFontFamily)
        BasicText("FPS: ", style = style.copy(color = PolyTheme.current.onMedia))
        BasicText(fps.toString(), style = style.copy(color = color))
    }
}

// The badge is a piece of the game's own HUD: the game's colours, whatever the theme
private val HUD_GREEN = Color(0xFF55FF55)
private val HUD_GOLD = Color(0xFFFFAA00)
private val HUD_RED = Color(0xFFFF5555)

private val MinecraftFontFamily = FontFamily(Font("assets/oneconfig/fonts/minecraft/Minecraft-Regular.otf"))

@Composable
private fun MotionBlurPreview(strength: Int, modifier: Modifier = Modifier) {
    val image = remember { loadOnboardingImage(ONBOARDING_ASSETS + "motion-test.png") }
    val motion = UnityMotionBlur.maxSmear(strength)
    val shape = PolyTheme.shape(6.dp)

    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF273137))
            .border(1.dp, SocialPanelBorderBrush, shape),
    ) {
        if (image != null) {
            Canvas(Modifier.fillMaxSize()) {
                val overscan = 1.12f
                val destinationWidth = size.width * overscan
                val destinationHeight = size.height * overscan
                val destinationRatio = destinationWidth / destinationHeight
                val sourceRatio = image.width.toFloat() / image.height.toFloat()
                val sourceWidth: Int
                val sourceHeight: Int
                if (sourceRatio > destinationRatio) {
                    sourceHeight = image.height
                    sourceWidth = (sourceHeight * destinationRatio).roundToInt()
                } else {
                    sourceWidth = image.width
                    sourceHeight = (sourceWidth / destinationRatio).roundToInt()
                }
                val src = Rect(
                    Offset((image.width - sourceWidth) / 2f, (image.height - sourceHeight) / 2f),
                    Size(sourceWidth.toFloat(), sourceHeight.toFloat()),
                )
                val dst = Rect(
                    Offset((size.width - destinationWidth) / 2f, (size.height - destinationHeight) / 2f),
                    Size(destinationWidth, destinationHeight),
                )
                UnityMotionBlur.draw(this, image, src, dst, Rect(0f, 0f, size.width, size.height), motion)
            }
        }
    }
}

internal fun DrawScope.drawCover(image: PolyBitmap, width: Float, height: Float, alpha: Float = 1f) {
    val target = width / height
    val source = image.width.toFloat() / image.height.toFloat()
    val sourceWidth: Int
    val sourceHeight: Int
    if (source > target) {
        sourceHeight = image.height
        sourceWidth = (sourceHeight * target).roundToInt()
    } else {
        sourceWidth = image.width
        sourceHeight = (sourceWidth / target).roundToInt()
    }
    val u0 = (image.width - sourceWidth) / 2f / image.width
    val v0 = (image.height - sourceHeight) / 2f / image.height
    val u1 = u0 + sourceWidth.toFloat() / image.width
    val v1 = v0 + sourceHeight.toFloat() / image.height
    val color = PolyColor(((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24) or 0xFFFFFF)
    drawPoly { it.image(image, 0f, 0f, width, height, u0, v0, u1, v1, color, FilterQuality.Low) }
}

internal fun loadOnboardingImage(path: String): PolyBitmap? = runCatching {
    val bytes = PolyPlusOnboardingScreen::class.java.getResourceAsStream("/$path")!!.use { it.readBytes() }
    PolyBitmap.decode(bytes)
}.getOrNull()



private fun pageSpeech(step: OnboardingStep, page: Int, waiting: Boolean, clientPicked: Boolean): String {
    val body = when (step) {
        OnboardingStep.Accessibility, OnboardingStep.Cards -> ""
        OnboardingStep.Terms ->
            "Welcome to OneClient. Agree to the Terms of Service and Privacy Policy to use online features. $TERMS_NOTE"
        OnboardingStep.LookAndFeel ->
            "Look and Feel. Choose the UI colors, UI style and UI scale." +
                if (LauncherAppearance.syncs) " Colors and style stay in sync with your launcher." else ""
        OnboardingStep.ClientImport ->
            if (clientPicked) {
                "Bring your setup from your old client. Your HUD and settings profiles come into OneClient. Tick the profiles to bring, then continue."
            } else {
                "Bring your setup from another client. Pick the client you're coming from."
            }
        OnboardingStep.HudFirst -> "OneConfig Keybind. $HUD_FIRST_TEXT Choose Mods Menu or HUD Editor."
        OnboardingStep.MotionBlur ->
            if (waiting) {
                "Motion Blur. Checking your frame rate, about 6 seconds."
            } else {
                "Motion Blur. Choose Disabled, Performance or Quality, then set the blur strength."
            }
        OnboardingStep.Ambience -> AMBIENCE_SPEECH
        OnboardingStep.Done -> "$CLOSING_TITLE. $CLOSING_TEXT"
    }
    return "Step ${page + 1}. $body"
}

private sealed interface OnboardingStep {
    data object Accessibility : OnboardingStep
    data object Terms : OnboardingStep
    data object ClientImport : OnboardingStep
    data object LookAndFeel : OnboardingStep
    data object HudFirst : OnboardingStep
    data object MotionBlur : OnboardingStep
    data object Ambience : OnboardingStep
    data object Cards : OnboardingStep
    data object Done : OnboardingStep
}

/** Which bar pages share a row of dots: the setup pages */
private fun dotGroup(step: OnboardingStep): Int? = when (step) {
    OnboardingStep.ClientImport, OnboardingStep.LookAndFeel,
    OnboardingStep.HudFirst, OnboardingStep.MotionBlur, OnboardingStep.Ambience -> 0
    else -> null
}

private const val IMPORT_LANDED_MS = 1400L

private const val DESIGN_WIDTH = 1920f
private const val DESIGN_HEIGHT = 1080f
private const val UI_SCALE = DESIGN_WIDTH / 1240f
private const val PANEL_WIDTH = 880f
private const val PANEL_HEIGHT = 660f

private const val CONTENT_TOP = 140f
private const val CONTENT_BOTTOM = 557f
private const val SECTION_GAP = 24f
private const val STYLE_CARD_WIDTH = 130f
private const val STYLE_CARD_GAP = 12f
private const val STYLE_PREVIEW_WIDTH = 112f
private const val STYLE_PREVIEW_HEIGHT = 72f
private const val LABEL_HEIGHT = 32f
private const val SLIDER_KEY_STEP = 0.05f
private const val TERMS_PANEL_WIDTH = 620f
private const val ACCESSIBILITY_PANEL_HEIGHT = 348f
private const val ACCESSIBILITY_MARGIN = 26f
private const val ACCESSIBILITY_GAP = 8f
private const val ACCESSIBILITY_TEXT_Y = 112f
private const val ACCESSIBILITY_ROWS_Y = 156f
private const val ACCESSIBILITY_LINK_INSET = 26f
private const val ACCESSIBILITY_ROW_HEIGHT = 32f
private const val ACCESSIBILITY_BASE_ROWS = 2
private const val FOCUS_BORDER_WIDTH = 2f
private const val CARD_PILL_WIDTH = 300f
private const val CARD_PILL_HEIGHT = 84f
private const val CARD_PILL_CENTER = 74f
private const val CARD_CONTENT_DELAY = 0.35f
private const val LOBBY_PANEL_SCALE = UI_SCALE * GUI_DENSITY_TRIM * LobbyLayout.DESIGN_WIDTH / DESIGN_WIDTH
private const val LOBBY_TERMS_HEIGHT = 300f
private const val LOBBY_TERMS_TOP = 118f
private const val TERMS_PANEL_HEIGHT = 194f
private const val TERMS_CONTENT_TOP = 30f
private const val NAV_BOTTOM_INSET = 56f
private const val SECONDARY_ACTION_WIDTH = 120f
private const val SYNC_NOTE_Y = 112f
private const val LAUNCHER_POLL_MS = 500L
private const val HINT_WIDTH = 200f
private const val TERMS_NOTE =
    "Declining turns off crash reports, friends, parties, world hosting, featured servers, cosmetics and the Marketplace. You can change this later in Settings."

private val LocalPanelWidth = compositionLocalOf { PANEL_WIDTH }
private val LocalPanelHeight = compositionLocalOf { PANEL_HEIGHT }
private const val ONBOARDING_ASSETS = "assets/polyplus/onboarding/"
private const val MAIN_MENU_ASSETS = "assets/polyplus/mainmenu/"

private const val MOTION_BLUR_MIN = 1
private const val MOTION_BLUR_MAX = 10
private const val MOD_ORDER_CARD_WIDTH = 380f
private const val MOD_ORDER_CARD_PADDING = 14f
private const val HUD_FIRST_PREVIEW_WIDTH = MOD_ORDER_CARD_WIDTH - MOD_ORDER_CARD_PADDING * 2f
private const val HUD_FIRST_PREVIEW_HEIGHT = HUD_FIRST_PREVIEW_WIDTH * 10f / 16f
private val PreviewBackground = Color(0xFF273137)
private const val MODE_CARD_WIDTH = 240f
private const val MODE_CARD_HEIGHT = 212f
private const val MODE_CARD_FOOTER = 38f
// Three lines of the 12sp description font whose line height is 1.5em
private const val MODE_CARD_DESC_HEIGHT = 3f * 12f * 1.5f
private const val BLUR_CARDS_X = (PANEL_WIDTH - (MODE_CARD_WIDTH * 3f + 36f)) / 2f
private const val BLUR_CARDS_Y = 130f
private const val BLUR_STRENGTH_LABEL_Y = BLUR_CARDS_Y + MODE_CARD_HEIGHT + 26f
private const val BLUR_SLIDER_Y = BLUR_STRENGTH_LABEL_Y + LABEL_HEIGHT
private const val BLUR_PREVIEW_Y = BLUR_SLIDER_Y + 26f + 16f
private const val BLUR_PREVIEW_HEIGHT = CONTENT_BOTTOM - BLUR_PREVIEW_Y
private const val BLUR_SAMPLE_TIMEOUT_MILLIS = 10_000L
private const val MIN_TEXT_CONTRAST = 4.5f
private const val HUD_BACKGROUND_ALPHA = 0.65f
private const val HUD_TEXT_SIZE = 21f
private const val HUD_PADDING = HUD_TEXT_SIZE * (4f / 9f)
private const val HUD_RADIUS = HUD_TEXT_SIZE * (4f / 9f)
private const val HUD_FIRST_TEXT =
    "Choose what the OneConfig keybind (Right Shift by default) opens first. From the HUD editor, click the logo in the middle to get to your mods."
private const val HUD_FIRST_ASSETS = ONBOARDING_ASSETS + "hudfirst/"
