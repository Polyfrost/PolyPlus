package org.polyfrost.polyplus.client.gui.pausescreen

import androidx.compose.ui.geometry.Offset
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.minecraft.platform.McWindow
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.lang.ref.WeakReference

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.DeathScreen
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen
import net.minecraft.client.gui.screens.inventory.BookViewScreen
import net.minecraft.client.gui.screens.inventory.MenuAccess
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl
import net.minecraft.client.MouseHandler
//? if >= 26.4 {
import net.minecraft.client.gui.screens.reporting.DraftIconButton
//?} else
//import net.minecraft.client.gui.screens.PauseScreen
//?} else {
/*import kotlin.math.roundToInt
import net.minecraft.client.gui.screen.game.BookEditScreen
import net.minecraft.client.gui.screen.game.DeathScreen
import net.minecraft.client.gui.screen.game.SignEditScreen
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.resources.language.I18n
import org.lwjgl.input.Mouse
*///?}

//? if >= 1.21.11
import net.minecraft.client.gui.screens.dialog.DialogScreen

//? if >= 26.3 {
import org.lwjgl.sdl.SDLMouse
//?} elif > 1.8.9 {
/*import org.lwjgl.glfw.GLFW
*///?}

object PauseCursor {
    private var seen = WeakReference<Screen>(null)
    private var placed: Offset? = null

    fun claim(vanilla: Screen): Boolean {
        if (seen.get() === vanilla) return false
        seen = WeakReference(vanilla)
        return PolyPlusPauseConfig.cursorOnQuit && ClientPlatform.windowFocused()
    }

    @JvmStatic
    fun onVanillaInit(screen: Screen) {
        if (ClientPlatform.currentScreen() !== screen) return
        //? if > 1.8.9 {
        if (!claim(screen)) return
        //~ if >= 26.4 '(screen as PauseScreen).disconnectButton' -> 'screen.children().firstNotNullOfOrNull { it as? DraftIconButton }'
        val button = screen.children().firstNotNullOfOrNull { it as? DraftIconButton } ?: return
        //~ if >= 26.4 'button.visible' -> 'button.isVisible'
        if (!button.isVisible) return
        moveToGui(button.x + button.width / 2.0, button.y + button.height / 2.0)
        //?} else {
        /*if (!claim(screen)) return
        val button = screen.buttons.firstOrNull { it.id == LEGACY_QUIT && it.visible } ?: return
        moveToGui(button.x + button.getWidth() / 2.0, button.y + LEGACY_BUTTON_HEIGHT / 2.0)
        *///?}
    }

    @JvmStatic
    fun onScreen(screen: Screen?) {
        val quit = placed ?: return
        if (openedByServer(screen) && ClientPlatform.windowFocused() && (pointer() - quit).getDistance() <= NEAR_QUIT * guiScale()) {
            moveTo(Offset(McWindow.windowWidth() / 2f, McWindow.windowHeight() / 2f))
        }
        placed = null
    }

    private fun openedByServer(screen: Screen?): Boolean {
        // The game swaps a null screen for the death screen when the player is dead
        if (screen == null) return PausePlatform.player()?.let { it.health <= 0f } == true
        // Dialogs opened from a button of our pause menu return to the vanilla one behind it instead
        //? if >= 1.21.11
        if (screen is DialogScreen<*>) return screen.previousScreen() === ClientPlatform.currentScreen()
        //? if > 1.8.9 {
        return screen is MenuAccess<*> || screen is BookViewScreen || screen is AbstractSignEditScreen || screen is DeathScreen ||
            screen is ClientCommonPacketListenerImpl.PackConfirmScreen
        //?} else {
        /*return screen is AbstractContainerScreen || screen is BookEditScreen || screen is SignEditScreen || screen is DeathScreen ||
            screen is ConfirmScreen && screen.title == I18n.get("multiplayer.texturePrompt.line1")
        *///?}
    }

    private fun pointer(): Offset {
        //? if > 1.8.9 {
        val mouse = Minecraft.getInstance().mouseHandler
        return Offset(mouse.xpos.toFloat(), mouse.ypos.toFloat())
        //?} else {
        /*val ratio = McWindow.pixelRatio()
        return Offset(Mouse.getX() / ratio, (McWindow.viewportHeight() - Mouse.getY() - 1) / ratio)
        *///?}
    }

    private fun guiScale(): Float = McWindow.windowWidth().toFloat() / McWindow.guiWidth().coerceAtLeast(1)

    private fun moveToGui(x: Double, y: Double) {
        val scale = guiScale()
        moveTo(Offset((x * scale).toFloat(), (y * scale).toFloat()))
    }

    fun moveTo(target: Offset) {
        placed = target
        //? if >= 26.3 {
        SDLMouse.SDL_WarpMouseInWindow(McWindow.handle(), target.x, target.y)
        syncMouseHandler(target.x.toDouble(), target.y.toDouble())
        //?} elif > 1.8.9 {
        /*GLFW.glfwSetCursorPos(McWindow.handle(), target.x.toDouble(), target.y.toDouble())
        val x = DoubleArray(1)
        val y = DoubleArray(1)
        GLFW.glfwGetCursorPos(McWindow.handle(), x, y)
        syncMouseHandler(x[0], y[0])
        *///?} else {
        /*val ratio = McWindow.pixelRatio()
        Mouse.setCursorPosition((target.x * ratio).roundToInt(), (McWindow.viewportHeight() - target.y * ratio - 1).roundToInt())
        *///?}
    }

    //? if > 1.8.9 {
    private fun syncMouseHandler(x: Double, y: Double) {
        val mouse = Minecraft.getInstance().mouseHandler
        mouse.xpos = x
        mouse.ypos = y
    }
    //?}

    // In GUI pixels. Leaves room for a hand that is still moving from play when the menu opens, but stays below the
    // vanilla dialog button two rows up
    private const val NEAR_QUIT = 36f

    //? if = 1.8.9 {
    /*private const val LEGACY_QUIT = 1
    private const val LEGACY_BUTTON_HEIGHT = 20
    *///?}
}
