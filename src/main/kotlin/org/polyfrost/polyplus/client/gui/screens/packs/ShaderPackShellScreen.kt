@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.packs

import org.polyfrost.design.ui.ExperimentalDesignUiApi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
//? if > 1.8.9 {
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.Screen
//?} else {
/*import net.minecraft.client.gui.screen.Screen
import org.polyfrost.oneconfig.internal.legacy.InputConstants
*///?}
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen
import org.polyfrost.polyplus.client.utils.ClientPlatform

internal class ShaderPackShellScreen(
    shell: ScreenShell,
    parent: Screen?,
) : ShellScreen(shell, parent) {
    private var session = ShaderSession()
    override val title: String get() = "Shaders"

    override val closeOnEscape: Boolean get() = false

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key != InputConstants.KEY_ESCAPE) return super.handleKeyPressed(key, modifiers)
        when {
            session.dialog != null -> session.dialog = null
            session.optionsScreen != null -> return super.handleKeyPressed(key, modifiers)
            else -> back()
        }
        return true
    }

    override fun back() {
        if (session.optionsScreen != null) {
            session.closePackOptions()
        } else {
            ClientPlatform.setScreen(parent)
        }
    }

    @Composable
    override fun Body() {
        val session = remember {
            if (session.closed) session = ShaderSession()
            session
        }
        DisposableEffect(session) {
            onDispose { session.close() }
        }
        ShaderBody(session) {
            TextButton("Done", ::back, style = ControlStyle.Primary)
        }
    }
}
