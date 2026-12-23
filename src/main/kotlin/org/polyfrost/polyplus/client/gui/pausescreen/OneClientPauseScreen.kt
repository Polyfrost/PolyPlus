@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.pausescreen

import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.a11y.Motion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.compose.host.BackStack
import org.polyfrost.design.ui.components.ProvidePopupSounds
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.polyfrost.polyplus.compat.replay.ReplayProviders
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.gui.PolyPlusOneConfigIntegration
import org.polyfrost.polyplus.client.gui.screens.worldoptions.WorldOptions
import org.polyfrost.polyplus.client.gui.screens.worldoptions.WorldOptionsPlatform
import org.polyfrost.polyplus.client.social.SocialOverlay
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.privacy.PrivacyConsent
//? if > 1.8.9 {
import java.nio.file.Path
import org.polyfrost.polyplus.client.gui.screens.packs.PackDrops
//?}

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.network.chat.Component
//?} else {
/*import net.minecraft.client.gui.screen.menu.GameMenuScreen as PauseScreen
import net.minecraft.client.resource.language.I18n
*///?}

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?} elif > 1.8.9 {
/*import net.minecraft.client.gui.GuiGraphics
*///?}

//? if >= 1.21.10 {
import net.minecraft.client.input.MouseButtonEvent
//?}

private const val QUIT_SETTLE_NANOS = 500_000_000L

class OneClientPauseScreen(
    val vanilla: PauseScreen,
    private val style: PauseScreenStyle,
    customizing: Boolean = false,
    internal val fromVanilla: Boolean = false,
) : OneConfigComposeScreen(previous = null, renderMode = OneConfigComposeScreen.RenderMode.Continuous) {
    internal val capture = PauseCapture(vanilla)
    internal val stepBack = style == PauseScreenStyle.STEP_BACK || style == PauseScreenStyle.STEP_BACK_FLAT
    internal val classic = style == PauseScreenStyle.CLASSIC
    internal val stages: Boolean get() = style == PauseScreenStyle.STEP_BACK && (!Motion.reduced || PolyPlusPauseConfig.spotlightCameraPan)
    internal var staged by mutableStateOf(false)
        private set
    internal var moreOpen by mutableStateOf(false)
    internal var moreLinked by mutableStateOf(false)
    internal var customizeOpen by mutableStateOf(customizing)
    internal var settingsOpen by mutableStateOf(false)
        private set
    internal var playerPreview by mutableStateOf(!stepBack || PolyPlusPauseConfig.flatPausePlayerPreview)
    private var decided = false
    internal var resumeBounds = Rect.Zero
    private var resumeArmed = false
    private var resumed = false
    private var quitPinned = false
    private var quitTarget: Offset? = null
    private var quitCoords: LayoutCoordinates? = null
    private var quitStillSince = 0L

    private fun overResume(): Boolean = resumeBounds.contains(pointerPosition())

    private fun armResume() {
        resumeArmed = !moreOpen && !customizeOpen && !settingsOpen && overResume()
    }

    private fun resumeOnRelease() {
        val armed = resumeArmed
        resumeArmed = false
        if (armed && !moreOpen && !customizeOpen && !settingsOpen && overResume()) resume()
    }

    override fun init() {
        super.init()
        resumed = false
        capture.sync(width, height)
        if (!decided || staged) {
            decided = true
            if (staged && !stages) PauseStage.onScreen(null)
            staged = stages && PauseStage.enter()
            quitPinned = PauseCursor.claim(vanilla) && !customizeOpen
            quitStillSince = System.nanoTime()
        }
    }

    private fun quitPositioned(coords: LayoutCoordinates) {
        quitCoords = coords
        followQuit()
    }

    private fun followQuit() {
        if (!quitPinned) return
        val coords = quitCoords?.takeIf { it.isAttached } ?: return
        val bounds = coords.boundsInRoot()
        val now = System.nanoTime()
        if (bounds.isEmpty) {
            if (now - quitStillSince > QUIT_SETTLE_NANOS) quitPinned = false
            return
        }
        val last = quitTarget
        if (last != null && (pointerPosition() - last).getDistance() > 1.5f) {
            quitPinned = false
            return
        }
        val target = bounds.center
        if (target == last) {
            if (now - quitStillSince > QUIT_SETTLE_NANOS) quitPinned = false
            return
        }
        quitStillSince = now
        quitTarget = target
        PauseCursor.moveTo(target)
    }

    override val blurBackground: Boolean get() = (stepBack || classic) && !staged && super.blurBackground

    override val dimBackground: Boolean get() = false

    internal fun resyncMenu() = capture.sync(width, height)

    private fun keepUp() {
        followQuit()
        if (capture.width != width || capture.height != height) capture.sync(width, height)
        capture.refresh()
    }

    //? if >= 26.1 {
    override fun extractBackground(ctx: GuiGraphicsExtractor) {
        keepUp()
        super.extractBackground(ctx)
    }
    //?} elif > 1.8.9 {
    /*override fun renderBackground(ctx: GuiGraphics, mouseX: Int, mouseY: Int, tickDelta: Float) {
        keepUp()
        super.renderBackground(ctx, mouseX, mouseY, tickDelta)
    }
    *///?} else {
    /*override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        keepUp()
        super.render(mouseX, mouseY, tickDelta)
    }
    *///?}

    //? if > 1.8.9 {
    override fun onFilesDrop(files: List<Path>) {
        if (!PackDrops.drop(files)) super.onFilesDrop(files)
    }
    //?}

    override fun tick() {
        super.tick()
        capture.tick()
    }

    //? if > 1.8.9 {
    override fun isPauseScreen(): Boolean = vanilla.isPauseScreen

    override fun onClose() = closeIfCurrent()
    //?} else {
    /*override fun shouldPauseGame(): Boolean = true
    *///?}

    //? if >= 1.21.10 {
    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) armResume()
        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        val handled = super.mouseReleased(event)
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) resumeOnRelease()
        return handled
    }
    //?} elif > 1.8.9 {
    /*override fun mouseClicked(x: Double, y: Double, button: Int): Boolean {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) armResume()
        return super.mouseClicked(x, y, button)
    }

    override fun mouseReleased(x: Double, y: Double, button: Int): Boolean {
        val handled = super.mouseReleased(x, y, button)
        if (button == InputConstants.MOUSE_BUTTON_LEFT) resumeOnRelease()
        return handled
    }
    *///?} else {
    /*override fun mouseClicked(x: Int, y: Int, button: Int) {
        if (button == 0) armResume()
        super.mouseClicked(x, y, button)
    }

    override fun mouseReleased(x: Int, y: Int, button: Int) {
        super.mouseReleased(x, y, button)
        if (button == 0) resumeOnRelease()
    }
    *///?}

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key == InputConstants.KEY_ESCAPE && BackStack.closeTop()) return true
        if (key == InputConstants.KEY_ESCAPE && moreOpen) {
            moreOpen = false
            return true
        }
        if (key == InputConstants.KEY_ESCAPE && settingsOpen) {
            closeGameSettings()
            return true
        }
        return false
    }

    internal fun openGameSettings() {
        moreOpen = false
        customizeOpen = false
        settingsOpen = true
    }

    internal fun closeGameSettings() {
        settingsOpen = false
    }

    internal fun resume() {
        if (resumed) return
        resumed = true
        val entry = capture.entry(PauseSlot.RESUME)
        if (entry != null) entry.press() else closeIfCurrent()
    }

    internal fun closeIfCurrent() {
        if (ClientPlatform.currentScreen() === this) ClientPlatform.setScreen(null)
    }

    internal fun openClassic() {
        moreOpen = false
        PauseRouter.openClassic(vanilla)
    }

    internal fun toggleCustomize() {
        moreOpen = false
        settingsOpen = false
        if (customizeOpen) closeCustomize() else customizeOpen = true
    }

    internal fun closeCustomize() {
        customizeOpen = false
        if (fromVanilla && PauseRouter.shownStyle() == PauseScreenStyle.VANILLA) PauseRouter.openClassic(vanilla)
    }

    internal fun restyle(next: PauseScreenStyle) {
        PolyPlusPauseConfig.pauseScreenStyle = next
        PauseRouter.restyled(next)
        runCatching { PolyPlusPauseConfig.save() }
        if (next == PauseScreenStyle.VANILLA || next == style) return
        if (staged && next != PauseScreenStyle.STEP_BACK) PauseStage.onScreen(null)
        ClientPlatform.setScreen(OneClientPauseScreen(vanilla, next, customizing = true))
    }

    internal fun openSocial() = SocialOverlay.open(this)

    internal fun openHost() = SocialOverlay.openHostCurrentWorld(this)

    internal val canWorldOptions: Boolean get() = WorldOptionsPlatform.available

    internal fun openWorldOptions() = WorldOptions.open(this)

    internal fun openWardrobe() {
        PauseRouter.holdPause()
        PauseRouter.openWardrobe(vanilla)
    }

    internal fun openSettings() {
        PauseRouter.holdPause()
        PolyPlusOneConfigIntegration.openSettings()
    }

    internal fun openMods() {
        PauseRouter.holdPause()
        PolyPlusOneConfigIntegration.openMods()
    }

    internal val online: Boolean get() = PrivacyConsent.allowsOnlineServices()

    internal val canHost: Boolean
        get() = online && PauseWorldAccess.singleplayer && capture.entry(PauseSlot.WORLD) == null

    internal val view: PauseView = object : PauseView {
        private val screen = this@OneClientPauseScreen
        override val host: Screen get() = screen
        override val capture: PauseMenu get() = screen.capture
        override val stepBack: Boolean get() = screen.stepBack
        override val classic: Boolean get() = screen.classic
        override val staged: Boolean get() = screen.staged
        override var moreOpen: Boolean
            get() = screen.moreOpen
            set(value) {
                screen.moreOpen = value
            }
        override var moreLinked: Boolean
            get() = screen.moreLinked
            set(value) {
                screen.moreLinked = value
            }
        override var customizeOpen: Boolean
            get() = screen.customizeOpen
            set(value) {
                screen.customizeOpen = value
            }
        override val settingsOpen: Boolean get() = screen.settingsOpen
        override var playerPreview: Boolean
            get() = screen.playerPreview
            set(value) {
                screen.playerPreview = value
            }
        override var resumeBounds: Rect
            get() = screen.resumeBounds
            set(value) {
                screen.resumeBounds = value
            }
        override val fromVanilla: Boolean get() = screen.fromVanilla
        override val online: Boolean get() = screen.online
        override val canHost: Boolean get() = screen.canHost
        override val canWorldOptions: Boolean get() = screen.canWorldOptions

        override fun quitPositioned(coords: LayoutCoordinates) = screen.quitPositioned(coords)
        override fun resume() = screen.resume()
        override fun closeIfCurrent() = screen.closeIfCurrent()
        override fun resyncMenu() = screen.resyncMenu()
        override fun toggleCustomize() = screen.toggleCustomize()
        override fun closeCustomize() = screen.closeCustomize()
        override fun openClassic() = screen.openClassic()
        override fun restyle(next: PauseScreenStyle) = screen.restyle(next)
        override fun openSocial() {
            screen.openSocial()
        }
        override fun openHost() {
            screen.openHost()
        }
        override fun openWorldOptions() = screen.openWorldOptions()
        override fun openWardrobe() = screen.openWardrobe()
        override fun openSettings() = screen.openSettings()
        override fun openMods() = screen.openMods()
        override fun closeGameSettings() = screen.closeGameSettings()
    }

    @Composable
    override fun Content() {
        ProvidePopupSounds(false) { PauseRoot(view) }
    }
}

object PauseRouter {
    private var classic: Screen? = null
    private var wardrobeReturn: PauseScreen? = null
    private var wardrobePlayer: Any? = null
    private var wardrobeAsShown = false
    private var holding = false
    private var shown: PauseScreenStyle? = null

    fun shownStyle(): PauseScreenStyle = shown ?: PolyPlusPauseConfig.pauseScreenStyle

    internal fun restyled(style: PauseScreenStyle) {
        shown = style
    }

    internal fun holdPause() {
        holding = PausePlatform.pausesWorld()
    }

    @JvmStatic
    fun holdsPause(): Boolean = holding && OneConfigUI.isOneConfigScreen(ClientPlatform.currentScreen())

    fun openCustomize(from: Screen) {
        val pause = from as? PauseScreen ?: return
        ClientPlatform.setScreen(OneClientPauseScreen(pause, PauseScreenStyle.DEFAULT, customizing = true, fromVanilla = true))
    }

    internal fun openClassic(screen: Screen) {
        classic = screen
        ClientPlatform.setScreen(screen)
    }

    fun openWardrobe(from: Screen, asShown: Boolean = false) {
        wardrobeReturn = from as? PauseScreen
        wardrobePlayer = PausePlatform.player()
        wardrobeAsShown = asShown
        PolyPlusOneConfigIntegration.openCosmetics()
    }

    private fun takeWardrobeReturn(): Screen? {
        val vanilla = wardrobeReturn ?: return null
        val player = wardrobePlayer
        val asShown = wardrobeAsShown
        wardrobeReturn = null
        wardrobePlayer = null
        wardrobeAsShown = false
        if (!OneConfigUI.isOneConfigScreen(ClientPlatform.currentScreen())) return null
        if (player == null || PausePlatform.player() !== player) return null
        if (asShown) classic = vanilla
        val next = replace(vanilla)
        if (!(next is OneClientPauseScreen && next.stages)) PauseStage.onScreen(null)
        return next
    }

    @JvmStatic
    fun leaving(next: Screen?): Boolean = next == null && ClientPlatform.currentScreen() is OneClientPauseScreen

    @JvmStatic
    fun replace(screen: Screen?): Screen? {
        if (screen == null) {
            holding = false
            return takeWardrobeReturn()
        }
        if (screen !is PauseScreen) return screen
        holding = false
        wardrobeReturn = null
        wardrobePlayer = null
        if (screen === classic) {
            classic = null
            return screen
        }
        if (!showsMenu(screen) || ReplayProviders.inReplay) return screen
        val style = (if (ClientPlatform.windowFocused()) null else PolyPlusPauseConfig.focusLossPauseStyle.style) ?: PolyPlusPauseConfig.pauseScreenStyle
        shown = style
        return if (style == PauseScreenStyle.VANILLA) screen else OneClientPauseScreen(screen, style)
    }

    private fun showsMenu(screen: PauseScreen): Boolean =
        //? if > 1.8.9 {
        screen.showsPauseMenu()
        //?} else {
        /*true
        *///?}
}

internal object PauseWorldAccess {
    val singleplayer: Boolean
        //? if > 1.8.9 {
        get() = Minecraft.getInstance().hasSingleplayerServer()
        //?} else {
        /*get() = Minecraft.getInstance().server != null
        *///?}

    val hostLabel: String
        //? if > 1.8.9 {
        get() = Component.translatable("polyplus.hostWorld").string
        //?} else {
        /*get() = I18n.translate("polyplus.hostWorld")
        *///?}
}
