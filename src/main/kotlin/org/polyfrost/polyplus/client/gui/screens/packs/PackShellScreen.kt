@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.packs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen
import org.polyfrost.polyplus.client.utils.ClientPlatform
//? if > 1.8.9 {
import java.nio.file.Path
//?}
import org.polyfrost.design.ui.ExperimentalDesignUiApi

internal class PackShellScreen(shell: ScreenShell, parent: Screen?, private val session: PackSession) : ShellScreen(shell, parent) {
    override val title: String get() = session.title

    override val closeOnEscape: Boolean get() = false

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key != InputConstants.KEY_ESCAPE) return super.handleKeyPressed(key, modifiers)
        when {
            session.dialog != null -> session.dialog = null
            session.store != null -> session.store = null
            else -> back()
        }
        return true
    }

    override fun back() = session.commit()

    override fun tick() {
        super.tick()
        if (session.isClosed && ClientPlatform.currentScreen() === this) ClientPlatform.setScreen(parent)
    }

    //? if > 1.8.9 {
    override fun onFilesDrop(files: List<Path>) = session.drop(files)
    //?}

    @Composable
    override fun Body() {
        DisposableEffect(session) {
            PackDrops.active = session
            onDispose { if (PackDrops.active === session) PackDrops.active = null }
        }
        PackBody(session) { hasSelection ->
            TextButton("Done", session::commit, style = ControlStyle.Primary, enabled = hasSelection)
        }
    }
}
