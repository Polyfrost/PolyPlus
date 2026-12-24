package org.polyfrost.polyplus.client.gui.pausescreen

import androidx.compose.ui.geometry.Offset
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.minecraft.platform.McWindow
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.lang.ref.WeakReference

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import org.polyfrost.polyplus.mixin.client.access.MouseHandlerAccessor
//? if >= 26.4 {
import net.minecraft.client.gui.screens.reporting.DraftIconButton
//?} else
//import org.polyfrost.polyplus.mixin.client.access.PauseScreenAccessor
//?} else {
/*import kotlin.math.roundToInt
import org.lwjgl.input.Mouse
import org.polyfrost.polyplus.mixin.client.access.ScreenAccessor
*///?}

//? if >= 26.3 {
import org.lwjgl.sdl.SDLMouse
//?} elif > 1.8.9 {
/*import org.lwjgl.glfw.GLFW
*///?}

object PauseCursor {
    private var seen = WeakReference<Screen>(null)
    private var placed = false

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
        //~ if >= 26.4 '(screen as PauseScreenAccessor).`polyplus$disconnectButton`()' -> 'screen.children().firstNotNullOfOrNull { it as? DraftIconButton }'
        val button = screen.children().firstNotNullOfOrNull { it as? DraftIconButton } ?: return
        //~ if >= 26.4 'button.visible' -> 'button.isVisible'
        if (!button.isVisible) return
        moveToGui(button.x + button.width / 2.0, button.y + button.height / 2.0)
        //?} else {
        /*if (!claim(screen)) return
        val button = (screen as ScreenAccessor).`polyplus$buttons`().firstOrNull { it.id == LEGACY_QUIT && it.visible } ?: return
        moveToGui(button.x + button.getWidth() / 2.0, button.y + LEGACY_BUTTON_HEIGHT / 2.0)
        *///?}
    }

    // Vanilla only centers the cursor when it was grabbed. Don't compare it to the button's position first: on X11 the
    // reported position can lag behind a warp or be rounded, which looks the same as the player moving the mouse.
    @JvmStatic
    fun onScreen(screen: Screen?) {
        val recenter = placed && screen != null && PauseStage.isContainer(screen)
        if (recenter) moveTo(Offset(McWindow.windowWidth() / 2f, McWindow.windowHeight() / 2f))
        placed = false
    }

    private fun moveToGui(x: Double, y: Double) {
        val scale = McWindow.windowWidth().toDouble() / McWindow.guiWidth().coerceAtLeast(1)
        moveTo(Offset((x * scale).toFloat(), (y * scale).toFloat()))
    }

    fun moveTo(target: Offset) {
        placed = true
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
        val mouse = Minecraft.getInstance().mouseHandler as MouseHandlerAccessor
        mouse.`polyplus$setXpos`(x)
        mouse.`polyplus$setYpos`(y)
    }
    //?}

    //? if = 1.8.9 {
    /*private const val LEGACY_QUIT = 1
    private const val LEGACY_BUTTON_HEIGHT = 20
    *///?}
}
