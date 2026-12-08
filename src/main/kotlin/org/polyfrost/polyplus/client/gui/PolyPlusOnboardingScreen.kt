@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui

import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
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
import net.minecraft.client.gui.screens.TitleScreen
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.A11y
import org.polyfrost.oneconfig.api.ui.v1.a11y.A11yRole
import org.polyfrost.oneconfig.api.ui.v1.a11y.Announce
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigUITheme
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.PolyPlusScreensConfig
import org.polyfrost.polyplus.client.features.ClientImportRuntime
import org.polyfrost.polyplus.client.features.OnboardingFeatures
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
import org.polyfrost.oneconfig.api.ui.v1.components.Badge
import org.polyfrost.oneconfig.api.ui.v1.components.ButtonDefaults
import org.polyfrost.oneconfig.api.ui.v1.components.CardBorder
import org.polyfrost.oneconfig.api.ui.v1.components.Chip
import org.polyfrost.oneconfig.api.ui.v1.components.ChipDefaults
import org.polyfrost.oneconfig.api.ui.v1.components.ControlSize
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.compose.host.BackStack
import org.polyfrost.oneconfig.api.ui.v1.components.LinkText
import org.polyfrost.oneconfig.api.ui.v1.components.SectionHeader
import org.polyfrost.oneconfig.api.ui.v1.components.ProvidePopupSounds
import org.polyfrost.oneconfig.api.ui.v1.components.Slider
import org.polyfrost.oneconfig.api.ui.v1.components.SurfaceKind
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.UiSound
import org.polyfrost.oneconfig.api.ui.v1.components.selectableCard
import org.polyfrost.oneconfig.api.ui.v1.components.themedSurface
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
import org.polyfrost.oneconfig.api.ui.v1.components.SelectionDefaults
import org.polyfrost.oneconfig.api.ui.v1.components.cardSelection
import org.polyfrost.oneconfig.api.ui.v1.components.playUiSound
import org.polyfrost.oneconfig.api.ui.v1.theme.contrastAgainst
import org.polyfrost.oneconfig.internal.OneConfigConfig
import org.polyfrost.oneconfig.internal.ui.screens.ModCard as OneConfigModCard
import org.polyfrost.polyplus.client.features.AdaptiveBlurDefaults
import org.polyfrost.polyplus.client.features.DefaultModOrder
import org.polyfrost.polyplus.client.gui.onboarding.flow.CLOSING_TEXT
import org.polyfrost.polyplus.client.gui.onboarding.flow.CLOSING_TITLE
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClosingCard
import org.polyfrost.polyplus.client.gui.onboarding.flow.tweak
import org.polyfrost.polyplus.client.gui.preview.UnityMotionBlur
import org.polyfrost.polyplus.compat.Mods
import kotlinx.coroutines.delay
import org.polyfrost.polyplus.client.gui.onboarding.flow.CardFlowActions
import org.polyfrost.polyplus.client.gui.onboarding.flow.CardFlowFrame
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClientImportPage
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClientImportState
import org.polyfrost.polyplus.client.gui.onboarding.flow.GlassModePicker
import org.polyfrost.polyplus.client.gui.onboarding.flow.GlassModePill
import org.polyfrost.polyplus.client.gui.onboarding.flow.ModReads
import org.polyfrost.polyplus.client.gui.onboarding.flow.OnboardingCardFlow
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
        StartupAccessibility.handleKey(key, modifiers) || key == InputConstants.KEY_ESCAPE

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
    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float) {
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
        super.extractRenderState(ctx, mouseX, mouseY, tickDelta)
        StartupAccessibility.frame()
    }

    override fun extractBackground(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float) = Unit
    //?}

    @Composable
    override fun Content() {
        ProvidePopupSounds(false) { OnboardingFlow(OnboardingHost.Screen) { ClientPlatform.setScreen(TitleScreen()) } }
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
    val accessibilityStep = remember { StartupAccessibility.pending() }
    val needsTerms = remember { withTerms && PrivacyConsent.needsPrompt() }
    val needsSettings = remember { !PolyPlusConfig.onboardingCompleted }
    val needsModSettings = remember { OnboardingFeatures.needsModSettingsChoice() }
    val needsBlurChoice = remember { OnboardingFeatures.needsMotionBlurChoice() }
    val owedGuides = remember { OnboardingFeatures.pendingGuides().mapNotNull(ModGuide::of) }
    val hudFirstStep = remember { !PolyPlusConfig.hudFirstAsked && HudFirst.supported }
    val readsMods = needsSettings || needsModSettings
    val modReads = remember { ModReads.read(readsMods) }
    val offeredCards = remember {
        OnboardingFeatures.newModCards(PolyPlusConfig.onboardingModSettingsVersion, modReads.cards)
    }
    val sprintStep = needsSettings && OnboardingFeatures.polySprintAvailable
    val watermarkStep = remember { LauncherEnvironment.isOneClient && (needsSettings || !PolyPlusConfig.watermarkAsked) }
    val screensStep = remember { needsSettings || !PolyPlusScreensConfig.onboardingAsked }
    val topics = remember {
        cardTopics(offeredCards, sprintStep, if (screensStep) ScreenPart.shown else emptyList(), watermarkStep)
    }
    val choices = remember { OnboardingChoices() }
    val tuning = remember { LiveTuning() }
    // Settings the launcher brought over from another client, waiting to come in
    val handoff = remember { ClientImportRuntime.pending().firstOrNull() }
    val importState = remember { handoff?.let(::ClientImportState) }
    // Where to find a mod's setting later, for each card moved to ours and any owed from earlier runs
    val guides = (owedGuides + offeredCards.filter { choices.answered(it.tweak) && choices.ours(it.tweak) }.mapNotNull(ModGuide::of))
        .distinct()
        .sortedBy { it.ordinal }
    val pages = buildList {
        if (accessibilityStep) add(OnboardingStep.Accessibility)
        if (needsTerms) add(OnboardingStep.Terms)
        if (handoff != null) add(OnboardingStep.ClientImport)
        if (needsSettings) add(OnboardingStep.LookAndFeel)
        if (needsSettings) add(OnboardingStep.ModOrder)
        if (hudFirstStep) add(OnboardingStep.HudFirst)
        if (needsBlurChoice) add(OnboardingStep.MotionBlur)
        if (topics.isNotEmpty()) add(OnboardingStep.Cards)
        guides.forEach { add(OnboardingStep.Guide(it)) }
        if (needsSettings || topics.isNotEmpty() || guides.isNotEmpty() || hudFirstStep || needsBlurChoice) {
            add(OnboardingStep.Done)
        }
    }.ifEmpty { listOf(OnboardingStep.Done) }
    var page by remember { mutableIntStateOf(0) }
    var hudFirst by remember { mutableStateOf(HudFirst.get()) }
    var alphabeticalMods by remember { mutableStateOf(DefaultModOrder.alphabetical()) }
    var motionBlur by remember { mutableIntStateOf(PolyPlusConfig.onboardingMotionBlur.coerceIn(1, MOTION_BLUR_MAX)) }
    var blurMode by remember { mutableIntStateOf(OnboardingFeatures.MOTION_BLUR_UNSET) }
    var blurSampleTimedOut by remember { mutableStateOf(false) }
    var blurPickedManually by remember { mutableStateOf(false) }
    var legalDocument by remember { mutableStateOf<LegalDocument?>(null) }
    // with the OneClient launcher present, setup starts from the launcher's look and keeps the two in step
    val launcherSync = remember { needsSettings && LauncherAppearance.available }
    val launcherLook = remember { if (launcherSync) LauncherAppearance.read() else null }
    var lightTheme by remember {
        mutableStateOf(launcherLook?.light ?: OneConfigTheme.active?.isLightTheme ?: PolyPlusConfig.onboardingLightTheme)
    }
    var uiStyle by remember {
        mutableIntStateOf(launcherLook?.style ?: OneConfigTheme.active?.let(OnboardingFeatures::uiStyleOf) ?: PolyPlusConfig.onboardingUiStyle)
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
        if (launcherSync) LauncherAppearance.push(style, lightTheme)
    }
    var maxGuiScale by remember { mutableIntStateOf(OnboardingFeatures.maxGuiScale()) }
    var chosenGuiScale by remember {
        mutableIntStateOf(
            //? if > 1.8.9 {
            if (Mods.guiSlider) mcGuiScale() else Minecraft.getInstance().options.guiScale().get().coerceIn(0, maxGuiScale),
            //?} else {
            /*Minecraft.getInstance().options.guiScale.coerceIn(0, maxGuiScale),
            *///?}
        )
    }
    val guiScale = if (chosenGuiScale <= 0) 0 else minOf(chosenGuiScale, maxGuiScale)
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            val latest = OnboardingFeatures.maxGuiScale()
            if (latest == maxGuiScale) continue
            maxGuiScale = latest
            OnboardingFeatures.applyGuiScale(if (chosenGuiScale <= 0) 0 else minOf(chosenGuiScale, latest), persist = false)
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
        val sprintAnswered = sprintStep && choices.answered(LiveTweak.SPRINT)
        if (needsSettings) {
            PolyPlusConfig.onboardingLightTheme = lightTheme
            PolyPlusConfig.onboardingUiStyle = uiStyle
            PolyPlusConfig.onboardingGuiScale = chosenGuiScale
            if (sprintAnswered) PolyPlusConfig.onboardingToggleSprint = choices.ours(LiveTweak.SPRINT)
            if (alphabeticalMods != DefaultModOrder.alphabetical()) DefaultModOrder.select(alphabeticalMods)
        }
        if (readsMods) saveModSettings(offeredCards, choices.writeTweaks(offeredCards, modReads, tuning))
        val blurChosen = needsBlurChoice && blurMode != OnboardingFeatures.MOTION_BLUR_UNSET
        if (blurChosen) {
            PolyPlusConfig.onboardingMotionBlurMode = blurMode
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
        OnboardingFeatures.markGuidesShown(guides.map { it.card })
        PolyPlusConfig.onboardingCompleted = true
        PolyPlusConfig.save()
        if (needsSettings) {
            OnboardingFeatures.applySavedSettings(applySprint = sprintAnswered, applyBlur = blurChosen || !needsBlurChoice)
        } else {
            if (readsMods) OnboardingFeatures.applySavedModSettings()
            if (blurChosen) OnboardingFeatures.applySavedMotionBlur()
        }
        onFinished()
        if (lobbyHost && screensStep && !MainMenuReplacement.replacesTitleScreen()) MainMenuReplacement.switchToVanilla()
    }

    // Skipping leaves PolyBlur as it is instead of picking a mode for the player
    val skipSetup = {
        if (needsBlurChoice && blurMode == OnboardingFeatures.MOTION_BLUR_UNSET) {
            blurMode = OnboardingFeatures.MOTION_BLUR_KEEP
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
        if (handoff != null && importState?.done != true) ClientImportRuntime.skip(handoff)
        advance()
    }
    val bringIn: () -> Unit = bringIn@{
        if (handoff == null || importState == null || importState.done) return@bringIn
        if (importState.chosen.isEmpty()) {
            skipImport()
        } else {
            ClientImportRuntime.bringIn(handoff, importState.chosen.toList())
            importState.done = true
            // The import can bring a GUI scale along; start the Look & Feel page from it rather than overwrite it
            if (!Mods.guiSlider) chosenGuiScale = OnboardingFeatures.currentGuiScale().coerceIn(0, maxGuiScale)
        }
    }
    // The player watches their HUD land, then setup moves on by itself
    LaunchedEffect(importState?.done) {
        if (importState?.done == true) {
            delay(IMPORT_LANDED_MS)
            if (pages[page] == OnboardingStep.ClientImport) advance()
        }
    }

    val current = pages[page.coerceAtMost(pages.lastIndex)]
    val onTerms = current == OnboardingStep.Terms
    val onAccessibility = current == OnboardingStep.Accessibility
    val onCards = current == OnboardingStep.Cards
    val onDone = current == OnboardingStep.Done
    val onClientImport = current == OnboardingStep.ClientImport
    val blurUnanswered = onBlurPage && blurMode == OnboardingFeatures.MOTION_BLUR_UNSET
    val onNext: () -> Unit = when {
        onTerms -> ({ answerTerms(true) })
        onAccessibility -> leaveAccessibility
        onClientImport -> bringIn
        else -> advance
    }
    val nextEnabled = !waitingForOptimization && !blurUnanswered && !(onClientImport && importState?.done == true)
    val nextBlocked = when {
        waitingForOptimization -> "Checking your frame rate. Wait a few seconds or pick manually."
        blurUnanswered -> "Choose a mode to continue."
        else -> null
    }
    val onBack: (() -> Unit)? = if (page > 0) ({ page-- }) else null
    if (!onCards) SideEffect { OnboardingKeys.update(page, if (nextEnabled) onNext else null, onBack, nextBlocked) }
    DisposableEffect(Unit) { onDispose { OnboardingKeys.clear() } }
    if (!onAccessibility && !onCards) Announce(pageSpeech(current, page, waitingForOptimization))

    val pageContent: @Composable () -> Unit = {
        if (onCards) {
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Page)) {
                CompositionLocalProvider(LocalLiveTuning provides tuning) {
                    OnboardingCardFlow(
                        topics,
                        choices,
                        CardFlowFrame(PANEL_WIDTH, PANEL_HEIGHT, lobbyHost),
                        CardFlowActions(onLeave = onBack, onSkip = skipSetup, onFinish = advance),
                    )
                }
            }
        } else if (onDone) {
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Page)) {
                ClosingCard(CardFlowFrame(LocalPanelWidth.current, LocalPanelHeight.current, lobbyHost), finish)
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
                            guiScale, maxGuiScale, { chosenGuiScale = it },
                            launcherSync, glassPill,
                        )
                    OnboardingStep.ClientImport ->
                        if (handoff != null && importState != null) {
                            ClientImportPage(handoff, importState, LocalPanelWidth.current)
                        }
                    OnboardingStep.ModOrder -> ModOrderPage(alphabeticalMods) { alphabeticalMods = it }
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
                    is OnboardingStep.Guide -> GuidePage(current.guide)
                    OnboardingStep.Cards, OnboardingStep.Done -> Unit
                }
            }
            val lastPage = page == pages.size - 1
            Box(Modifier.fillMaxSize().a11yRegion(A11yRegion.Bar)) {
                BottomNavigation(
                    page,
                    pages.size,
                    onSkip = if (onAccessibility) leaveAccessibility else skipSetup,
                    onBack = { page-- },
                    onNext = onNext,
                    nextEnabled = nextEnabled,
                    allowSkip = onAccessibility || (!onTerms && !onClientImport && !onBlurPage && !lastPage),
                    hint = if (blurUnanswered && !waitingForOptimization) "Choose a mode to continue" else null,
                    nextBlocked = nextBlocked,
                    nextLabel = when {
                        onAccessibility -> StartupAccessibility.continueLabel()
                        onTerms -> "Agree"
                        onClientImport -> if (importState?.chosen.isNullOrEmpty()) "Continue" else "Bring it in"
                        current is OnboardingStep.Guide -> "Got it"
                        else -> null
                    },
                    secondaryLabel = when {
                        onTerms -> "Decline"
                        onClientImport && importState?.done != true -> "Not now"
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
        val effectiveGuiScale = if (guiScale <= 0) maxGuiScale else guiScale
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
                        if (liquidGlassTheme) {
                            it.themedSurface(SurfaceKind.Panel, border = CardBorder.None).glassContour(OneConfigTheme.current.backgroundShape)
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

private fun saveModSettings(offeredCards: List<ModCard>, touched: Set<ModCard>) {
    val startedAtVersion = PolyPlusConfig.onboardingModSettingsVersion
    val available = OnboardingFeatures.availableCards
    fun settled(card: ModCard, current: Boolean) =
        OnboardingFeatures.settledAfterRun(card, offeredCards, available, touched, current, startedAtVersion)
    PolyPlusConfig.onboardingFireOverlaySettled = settled(ModCard.FIRE_OVERLAY, PolyPlusConfig.onboardingFireOverlaySettled)
    PolyPlusConfig.onboardingShieldHeightSettled = settled(ModCard.SHIELD_HEIGHT, PolyPlusConfig.onboardingShieldHeightSettled)
    PolyPlusConfig.onboardingMountOpacitySettled = settled(ModCard.MOUNT, PolyPlusConfig.onboardingMountOpacitySettled)
    PolyPlusConfig.onboardingWaveyCapesSettled = settled(ModCard.CAPES, PolyPlusConfig.onboardingWaveyCapesSettled)
    PolyPlusConfig.onboardingSkinLayersSettled = settled(ModCard.SKIN_LAYERS, PolyPlusConfig.onboardingSkinLayersSettled)
    PolyPlusConfig.onboardingGammaSettled = settled(ModCard.GAMMA, PolyPlusConfig.onboardingGammaSettled)
    PolyPlusConfig.onboardingBlockHighlightSettled = settled(ModCard.BLOCK_HIGHLIGHT, PolyPlusConfig.onboardingBlockHighlightSettled)
    PolyPlusConfig.onboardingDynamicLightsSettled = settled(ModCard.DYNAMIC_LIGHTS, PolyPlusConfig.onboardingDynamicLightsSettled)
    PolyPlusConfig.onboardingModSettingsVersion = OnboardingFeatures.completedModSettingsVersion(startedAtVersion, available)
}

@Composable
private fun LookAndFeelPage(
    lightTheme: Boolean,
    onLightTheme: (Boolean) -> Unit,
    uiStyle: Int,
    onUiStyle: (Int) -> Unit,
    guiScale: Int,
    maxGuiScale: Int,
    onGuiScale: (Int) -> Unit,
    launcherSync: Boolean,
    glassPill: GlassModePill,
) {
    Header("Let’s configure the", "Look & Feel")
    if (launcherSync) LauncherSyncNote()
    val colorsHeight = LABEL_HEIGHT + 32f
    val styleHeight = LABEL_HEIGHT + 155f
    val scaleHeight = if (Mods.guiSlider) 0f else LABEL_HEIGHT + 32f + SECTION_GAP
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
    val previewLight = OneConfigTheme.current.isLightTheme
    Row(Modifier.offset(232.dp, (y + LABEL_HEIGHT).dp), horizontalArrangement = Arrangement.spacedBy(STYLE_CARD_GAP.dp)) {
        UiStyleOptions.forEach { option ->
            StyleCard(option, OnboardingFeatures.uiStyleTheme(option.style, previewLight), uiStyle == option.style) { onUiStyle(option.style) }
        }
    }
    y += styleHeight + SECTION_GAP
    if (!Mods.guiSlider) GuiScaleSection(y, guiScale, maxGuiScale, onGuiScale)
}

@Composable
private fun LauncherSyncNote() {
    Row(
        Modifier.offset(0.dp, SYNC_NOTE_Y.dp).width(LocalPanelWidth.current.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(name = MAIN_MENU_ASSETS + "refresh-cw-01.svg", contentDescription = null, tint = SocialTextSecondary, modifier = Modifier.size(13.dp))
        Text(
            "Synced with your launcher",
            color = SocialTextSecondary,
            style = OneConfigTheme.current.typography.caption,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun GuiScaleSection(y: Float, guiScale: Int, maxScale: Int, onGuiScale: (Int) -> Unit) {
    SectionHeader("GUI Scale", Modifier.offset(232.dp, y.dp).width(198.dp), eyebrow = false)
    val steps = maxScale.coerceAtLeast(1)
    fun valueToProgress(v: Int): Float = if (v <= 0) 1f else ((v - 1).toFloat() / steps).coerceIn(0f, 1f)
    fun indexToValue(index: Int): Int = if (index >= steps) 0 else index + 1
    Row(Modifier.offset(232.dp, (y + LABEL_HEIGHT).dp), verticalAlignment = Alignment.CenterVertically) {
        var pending by remember { mutableIntStateOf(guiScale) }
        val shown = if (guiScale <= 0) "Auto" else guiScale.toString()
        OnboardingSlider(
            progress = valueToProgress(guiScale),
            width = 332f,
            label = "GUI Scale",
            valueText = { p -> indexToValue((p * steps).roundToInt()).let { if (it <= 0) "Auto" else it.toString() } },
            keyStep = 1f / steps,
            onRelease = { OnboardingFeatures.applyGuiScale(pending, persist = false) },
        ) { p ->
            pending = indexToValue((p * steps).roundToInt())
            onGuiScale(pending)
        }
        Spacer(Modifier.width(18.dp))
        ValueBadge(shown, 64.dp, 26.dp, Alignment.CenterStart)
    }
}

@Composable
private fun ValueBadge(value: String, width: Dp, height: Dp, alignment: Alignment = Alignment.Center, dimmed: Boolean = false) {
    val disabledAlpha = OneConfigTheme.current.disabledAlpha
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
private fun Header(kicker: String, title: String) {
    val width = LocalPanelWidth.current
    Text(kicker, modifier = Modifier.offset(0.dp, 35.dp).width(width.dp), style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
    Text(title, modifier = Modifier.offset(0.dp, 66.dp).width(width.dp), style = OneConfigTheme.current.typography.body.copy(fontSize = 32.sp), textAlign = TextAlign.Center)
}

@Composable
private fun LockupHeader() {
    val width = LocalPanelWidth.current
    val ink = SocialTextPrimary.toArgb()
    SideEffect { StartupOverlay.cardInk = ink }
    Text("Welcome to", modifier = Modifier.offset(0.dp, 28.dp).width(width.dp), style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
    Row(
        Modifier.offset(0.dp, 56.dp).width(width.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.onGloballyPositioned { StartupOverlay.cardMark = StartupOverlay.place(it) }) { LobbyIcon("logo", size = 36.dp) }
        Box(Modifier.onGloballyPositioned { StartupOverlay.cardWord = StartupOverlay.place(it) }) {
            Text("ONECLIENT", style = OneConfigTheme.current.typography.body.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.2.sp, fontFamily = Outfit), maxLines = 1, softWrap = false)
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
            color = SocialTextSecondary,
            style = OneConfigTheme.current.typography.body,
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
            style = OneConfigTheme.current.typography.body.copy(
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
    val theme = OneConfigTheme.current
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
private fun StyleCard(option: UiStyleOption, theme: OneConfigUITheme, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.size(STYLE_CARD_WIDTH.dp, 155.dp)
            .themedSurface(SurfaceKind.Card)
            .selectableCard(selected, onClick, "${option.label} style. ${option.caption}")
            .padding(9.dp),
    ) {
        UiPreview(option, theme)
        Spacer(Modifier.height(7.dp))
        Text(option.label, style = OneConfigTheme.current.typography.body.copy(fontWeight = FontWeight.Medium, fontFamily = theme.fontFamily), maxLines = 1, softWrap = false)
        Spacer(Modifier.height(2.dp))
        val captionInk = if (liquidGlassTheme) SocialTextPrimary.copy(alpha = 0.82f) else SocialTextSecondary
        Text(option.caption, color = captionInk, style = OneConfigTheme.current.typography.caption, maxLines = 2)
    }
}

@Composable
private fun UiPreview(option: UiStyleOption, theme: OneConfigUITheme) {
    val accent = OneConfigTheme.accent
    val window = theme.shapes.medium
    val small = theme.shapes.small
    Box(Modifier.size(STYLE_PREVIEW_WIDTH.dp, STYLE_PREVIEW_HEIGHT.dp).clip(OneConfigTheme.shape(4.dp)).background(StylePreviewBackdrop)) {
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

@Composable
private fun BottomNavigation(
    page: Int,
    pageCount: Int,
    onSkip: () -> Unit,
    onBack: () -> Unit,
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
    val nextX = panelWidth - 26f - 100f
    if (page == 0) {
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
            100f,
            Modifier.offset((nextX - 100f - 14f).dp, buttonY.dp),
            onClick = onSecondary,
        )
    } else if (hint != null) {
        Box(
            Modifier
                .offset((nextX - HINT_WIDTH - 14f).dp, buttonY.dp)
                .size(HINT_WIDTH.dp, 32.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(hint, color = SocialTextSecondary, style = OneConfigTheme.current.typography.label.copy(fontWeight = FontWeight.Light), textAlign = TextAlign.End)
        }
    }
    ChoiceButton(
        nextLabel ?: if (page == pageCount - 1) "Finish" else "Next",
        "assets/polyplus/ico/right-arrow.svg",
        false,
        100f,
        Modifier.offset(nextX.dp, buttonY.dp),
        primary = true,
        enabled = nextEnabled,
        focused = nextFocused,
        blocked = nextBlocked,
        onClick = onNext,
    )
    val dotsWidth = pageCount * 17f - 5f
    val dotsX = (panelWidth - dotsWidth) / 2f
    if (secondaryLabel != null && dotsX + dotsWidth > nextX - 100f - 14f - 8f) return
    Row(
        Modifier.offset(dotsX.dp, (buttonY + 10f).dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            Box(
                Modifier.size(if (index == page) 12.dp else 10.dp)
                    .clip(OneConfigTheme.shape(8.dp))
                    .background(if (index == page) SocialTextPrimary.copy(alpha = 0.5f) else OneConfigTheme.current.componentBackground)
                    .border(1.dp, SocialTextPrimary.copy(alpha = if (index == page) 0.8f else 0.4f), OneConfigTheme.shape(8.dp)),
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
                Text("Agree to the", style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
                TermsLink("Terms of Service") {
                    ClientPlatform.openUri(document?.resolvedTermsUrl ?: LegalDocuments.TERMS_URL)
                }
                Text("and", style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
                TermsLink("Privacy Policy") {
                    ClientPlatform.openUri(document?.resolvedPrivacyUrl ?: LegalDocuments.PRIVACY_URL)
                }
                Text("to use online features.", style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.Center)
            }
            Text(
                TERMS_NOTE,
                modifier = Modifier.width((panelWidth - 80f).dp),
                color = SocialTextSecondary,
                style = OneConfigTheme.current.typography.small.copy(fontWeight = FontWeight.Light),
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
        style = OneConfigTheme.current.typography.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline),
    )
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
        when (key) {
            InputConstants.KEY_ESCAPE -> if (!BackStack.dispatch()) (back ?: return false)()
            InputConstants.KEY_LEFT -> if (LobbyA11y.keyboardFocused()) return false else (left ?: return false)()
            InputConstants.KEY_RIGHT -> if (LobbyA11y.keyboardFocused()) return false else (right ?: return false)()
            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (LobbyA11y.keyboardFocused() || Controllers.isDispatching) return false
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
            color = SocialTextSecondary,
            style = OneConfigTheme.current.typography.label.copy(fontWeight = FontWeight.Light),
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
            val shape = OneConfigTheme.shape(6.dp)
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
            Text(label, style = OneConfigTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
        }
        Box(
            Modifier.matchParentSize().selectableCard(
                selected, onClick, "Open the $label first",
                style = SelectionDefaults.Card.copy(ringWidth = 0.dp, fillAlpha = 0f),
            ),
        )
    }
}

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
private fun ModOrderPage(alphabetical: Boolean, onAlphabetical: (Boolean) -> Unit) {
    Header("Continuing with", "Mod Sorting")
    Column(
        Modifier.fillMaxSize().padding(top = CONTENT_TOP.dp, bottom = (PANEL_HEIGHT - CONTENT_BOTTOM).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            MOD_ORDER_TEXT,
            modifier = Modifier.width(460.dp),
            color = SocialTextSecondary,
            style = OneConfigTheme.current.typography.label.copy(fontWeight = FontWeight.Light),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ModOrderCard("Recommended", alphabetical = false, selected = !alphabetical) { onAlphabetical(false) }
            ModOrderCard("Alphabetical", alphabetical = true, selected = alphabetical) { onAlphabetical(true) }
        }
    }
}

@Composable
private fun ModOrderCard(label: String, alphabetical: Boolean, selected: Boolean, onClick: () -> Unit) {
    val mods = remember(alphabetical) {
        DefaultModOrder.preview(alphabetical).take(MOD_ORDER_PREVIEW_COLUMNS * MOD_ORDER_PREVIEW_ROWS)
    }
    Box(Modifier.width(MOD_ORDER_CARD_WIDTH.dp).themedSurface(SurfaceKind.Card).cardSelection(selected)) {
        Column(
            Modifier.padding(MOD_ORDER_CARD_PADDING.dp, MOD_ORDER_CARD_PADDING.dp, MOD_ORDER_CARD_PADDING.dp, 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .layout { measurable, _ ->
                        val grid = measurable.measure(Constraints())
                        layout(
                            (grid.width * MOD_ORDER_PREVIEW_SCALE).roundToInt(),
                            (grid.height * MOD_ORDER_PREVIEW_SCALE).roundToInt(),
                        ) {
                            grid.placeWithLayer(0, 0) {
                                scaleX = MOD_ORDER_PREVIEW_SCALE
                                scaleY = MOD_ORDER_PREVIEW_SCALE
                                transformOrigin = TransformOrigin(0f, 0f)
                            }
                        }
                    }
                    .size(
                        (MOD_GRID_CARD_WIDTH * MOD_ORDER_PREVIEW_COLUMNS + MOD_GRID_GAP * (MOD_ORDER_PREVIEW_COLUMNS - 1)).dp,
                        (MOD_GRID_CARD_HEIGHT * MOD_ORDER_PREVIEW_ROWS + MOD_GRID_GAP * (MOD_ORDER_PREVIEW_ROWS - 1)).dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(MOD_GRID_GAP.dp),
            ) {
                mods.chunked(MOD_ORDER_PREVIEW_COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(MOD_GRID_GAP.dp)) {
                        row.forEach { OneConfigModCard(it, Modifier.width(MOD_GRID_CARD_WIDTH.dp)) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(label, style = OneConfigTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
        }
        Box(Modifier.matchParentSize().selectableCard(selected, onClick, "$label order", style = SelectionDefaults.Card.copy(ringWidth = 0.dp, fillAlpha = 0f)))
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
        Icon(name = MAIN_MENU_ASSETS + "loading-02.svg", contentDescription = null, tint = OneConfigTheme.accent, modifier = Modifier.size(40.dp).rotate(angle))
        Spacer(Modifier.height(18.dp))
        Text("Checking your frame rate… (about 6 seconds)", modifier = Modifier.width(PANEL_WIDTH.dp), style = OneConfigTheme.current.typography.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Measuring your frame rate to pick the best motion blur settings.",
            modifier = Modifier.width(460.dp),
            color = SocialTextSecondary,
            style = OneConfigTheme.current.typography.label.copy(fontWeight = FontWeight.Light),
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
            OneConfigTheme.current.success,
            300,
            blurMode == OnboardingFeatures.MOTION_BLUR_DISABLED,
            recommended == OnboardingFeatures.MOTION_BLUR_DISABLED,
        ) { onBlurMode(OnboardingFeatures.MOTION_BLUR_DISABLED) }
        MotionBlurModeCard(
            "Performance",
            ONBOARDING_ASSETS + "zap.svg",
            "Motion blur with no hand blur option and less samples per frame for the motion blur.",
            OneConfigTheme.current.warning,
            225,
            blurMode == OnboardingFeatures.MOTION_BLUR_PERFORMANCE,
            recommended == OnboardingFeatures.MOTION_BLUR_PERFORMANCE,
        ) { onBlurMode(OnboardingFeatures.MOTION_BLUR_PERFORMANCE) }
        MotionBlurModeCard(
            "Quality",
            "assets/polyplus/ico/stars.svg",
            "Best for 200+ FPS. Heaviest on performance.",
            OneConfigTheme.current.error,
            200,
            blurMode == OnboardingFeatures.MOTION_BLUR_QUALITY,
            recommended == OnboardingFeatures.MOTION_BLUR_QUALITY,
        ) { onBlurMode(OnboardingFeatures.MOTION_BLUR_QUALITY) }
    }

    val blurOff = blurMode != OnboardingFeatures.MOTION_BLUR_PERFORMANCE &&
        blurMode != OnboardingFeatures.MOTION_BLUR_QUALITY
    val disabledAlpha = OneConfigTheme.current.disabledAlpha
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
        ValueBadge(if (disabled) "Off" else motionBlur.toString(), 64.dp, 26.dp, Alignment.CenterStart, dimmed = disabled)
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
                Icon(name = icon, contentDescription = null, tint = if (selected) OneConfigTheme.accent else SocialTextPrimary, modifier = Modifier.size(18.dp))
                Text(title, style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(9.dp))
            Text(
                description,
                modifier = Modifier.width((MODE_CARD_WIDTH - 32f).dp).heightIn(min = MODE_CARD_DESC_HEIGHT.dp),
                color = SocialTextSecondary,
                style = OneConfigTheme.current.typography.small.copy(fontWeight = FontWeight.Light),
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
                color = OneConfigTheme.accent.takeIf { it.contrastAgainst(OneConfigTheme.current.popupBackground) >= MIN_TEXT_CONTRAST } ?: SocialTextPrimary,
                style = OneConfigTheme.current.typography.caption.copy(fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FpsHud(fps: Int, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(OneConfigTheme.shape(HUD_RADIUS.dp))
            .background(OneConfigTheme.current.onMediaShadow.copy(alpha = HUD_BACKGROUND_ALPHA))
            .padding(HUD_PADDING.dp),
    ) {
        val style = TextStyle(fontSize = HUD_TEXT_SIZE.sp, fontFamily = MinecraftFontFamily)
        BasicText("FPS: ", style = style.copy(color = OneConfigTheme.current.onMedia))
        BasicText(fps.toString(), style = style.copy(color = color))
    }
}

private val MinecraftFontFamily = FontFamily(Font("assets/oneconfig/fonts/minecraft/Minecraft-Regular.otf"))

@Composable
private fun GuidePage(guide: ModGuide) {
    Header("Where to change this later", guide.feature)
    Text(guide.route, modifier = Modifier.offset(GUIDE_MARGIN.dp, GUIDE_TEXT_Y.dp).width(GUIDE_WIDTH.dp), style = OneConfigTheme.current.typography.heading.copy(fontWeight = FontWeight.Light))
    Text(guide.options, modifier = Modifier.offset(GUIDE_MARGIN.dp, (GUIDE_TEXT_Y + 24f).dp).width(GUIDE_WIDTH.dp), color = SocialTextSecondary, style = OneConfigTheme.current.typography.label.copy(fontWeight = FontWeight.Light))
    GuideShot(guide.path)
}

@Composable
private fun GuideShot(path: String) {
    val shot = remember(path) { loadOnboardingImage(path) } ?: return
    val fit = minOf(GUIDE_WIDTH / shot.width, GUIDE_HEIGHT / shot.height)
    val shape = OneConfigTheme.shape(6.dp)
    Box(
        Modifier.offset(0.dp, GUIDE_SHOT_Y.dp).width(PANEL_WIDTH.dp).height(GUIDE_HEIGHT.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .size((shot.width * fit).dp, (shot.height * fit).dp)
                .clip(shape)
                .border(1.dp, SocialPanelBorderBrush, shape),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCover(shot, size.width, size.height)
            }
        }
    }
}

@Composable
private fun MotionBlurPreview(strength: Int, modifier: Modifier = Modifier) {
    val image = remember { loadOnboardingImage(ONBOARDING_ASSETS + "motion-test.png") }
    val motion = UnityMotionBlur.maxSmear(strength)
    val shape = OneConfigTheme.shape(6.dp)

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

private fun DrawScope.drawCover(image: PolyBitmap, width: Float, height: Float, alpha: Float = 1f) {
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

private fun loadOnboardingImage(path: String): PolyBitmap? = runCatching {
    val bytes = PolyPlusOnboardingScreen::class.java.getResourceAsStream("/$path")!!.use { it.readBytes() }
    PolyBitmap.decode(bytes)
}.getOrNull()

private enum class ModGuide(
    val card: ModCard,
    val feature: String,
    val route: String,
    val options: String,
    val shot: String,
) {
    GRASS(
        ModCard.GRASS,
        "Better Grass",
        "Mods \u2192 LambdaBetterGrass",
        "Better Grass",
        "better-grass.png",
    ),
    FIRE(
        ModCard.FIRE_OVERLAY,
        "Fire Overlay",
        "Mods \u2192 Overlay Tweaks \u2192 HUD \u2192 Fire",
        "Fire Overlay Height and Fire Overlay Opacity",
        "overlay-fire.png",
    ),
    SHIELD(
        ModCard.SHIELD_HEIGHT,
        "Shield Height",
        "Mods \u2192 Overlay Tweaks \u2192 Items \u2192 Shields",
        "Shield Height",
        "overlay-shield.png",
    ),
    MOUNT(
        ModCard.MOUNT,
        "Mount Opacity",
        "Mods \u2192 Mount Opacity \u2192 General",
        "One slider per mount you can ride",
        "mount-opacity.png",
    ),
    BLOCK_OUTLINE(
        ModCard.BLOCK_HIGHLIGHT,
        "Custom Block Highlight",
        "Mods \u2192 Custom Block Highlight \u2192 Behaviour \u2192 Presets",
        "Configure the outline or choose from presets",
        "block-outline.png",
    )
    ;

    val path: String get() = GUIDE_ASSETS + shot

    companion object {
        fun of(card: ModCard): ModGuide? = entries.firstOrNull { it.card == card }
    }
}

internal val modGuidePaths: List<String> = ModGuide.entries.map { it.path }


private fun pageSpeech(step: OnboardingStep, page: Int, waiting: Boolean): String {
    val body = when (step) {
        OnboardingStep.Accessibility, OnboardingStep.Cards -> ""
        OnboardingStep.Terms ->
            "Welcome to OneClient. Agree to the Terms of Service and Privacy Policy to use online features. $TERMS_NOTE"
        OnboardingStep.LookAndFeel ->
            "Look and Feel. Choose the UI colors, UI style and GUI scale." +
                if (LauncherAppearance.available) " Colors and style stay in sync with your launcher." else ""
        OnboardingStep.ClientImport ->
            "Bring your setup from your old client. Your HUD and settings profiles come into OneClient. Tick the profiles to bring, then continue."
        OnboardingStep.ModOrder -> "Mod Sorting. $MOD_ORDER_TEXT"
        OnboardingStep.HudFirst -> "OneConfig Keybind. $HUD_FIRST_TEXT Choose Mods Menu or HUD Editor."
        OnboardingStep.MotionBlur ->
            if (waiting) {
                "Motion Blur. Checking your frame rate, about 6 seconds."
            } else {
                "Motion Blur. Choose Disabled, Performance or Quality, then set the blur strength."
            }
        is OnboardingStep.Guide ->
            "Where to change this later: ${step.guide.feature}. ${step.guide.route.replace(" \u2192 ", ", then ")}. ${step.guide.options}."
        OnboardingStep.Done -> "$CLOSING_TITLE. $CLOSING_TEXT"
    }
    return "Step ${page + 1}. $body"
}

private sealed interface OnboardingStep {
    data object Accessibility : OnboardingStep
    data object Terms : OnboardingStep
    data object ClientImport : OnboardingStep
    data object LookAndFeel : OnboardingStep
    data object ModOrder : OnboardingStep
    data object HudFirst : OnboardingStep
    data object MotionBlur : OnboardingStep
    data object Cards : OnboardingStep
    data class Guide(val guide: ModGuide) : OnboardingStep
    data object Done : OnboardingStep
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
private const val TERMS_PANEL_HEIGHT = 170f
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
private const val MOD_ORDER_PREVIEW_ROWS = 2
private const val MOD_ORDER_PREVIEW_COLUMNS = 4
private const val MOD_ORDER_CARD_WIDTH = 380f
private const val MOD_ORDER_CARD_PADDING = 14f
private const val MOD_GRID_CARD_WIDTH = 190f
private const val MOD_GRID_CARD_HEIGHT = 140f
private const val MOD_GRID_GAP = 19f
private const val MOD_ORDER_PREVIEW_SCALE =
    (MOD_ORDER_CARD_WIDTH - MOD_ORDER_CARD_PADDING * 2f) /
        (MOD_GRID_CARD_WIDTH * MOD_ORDER_PREVIEW_COLUMNS + MOD_GRID_GAP * (MOD_ORDER_PREVIEW_COLUMNS - 1))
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
private const val HUD_BACKGROUND_ALPHA = 0.5f
private const val HUD_TEXT_SIZE = 21f
private const val HUD_PADDING = HUD_TEXT_SIZE * (4f / 9f)
private const val HUD_RADIUS = HUD_TEXT_SIZE * (4f / 9f)
private const val MOD_ORDER_TEXT = "Choose how the mods list is sorted. Recommended puts the mods you are most likely to tweak first."
private const val HUD_FIRST_TEXT =
    "Choose what the OneConfig keybind (Right Shift by default) opens first. From the HUD editor, click the logo in the middle to get to your mods."
private const val HUD_FIRST_ASSETS = ONBOARDING_ASSETS + "hudfirst/"
private const val GUIDE_ASSETS = "assets/polyplus/onboarding/guides/"
private const val GUIDE_MARGIN = 48f
private const val GUIDE_TEXT_Y = 128f
private const val GUIDE_SHOT_Y = 188f
private const val GUIDE_HEIGHT = CONTENT_BOTTOM - GUIDE_SHOT_Y
private const val GUIDE_WIDTH = PANEL_WIDTH - GUIDE_MARGIN * 2f
