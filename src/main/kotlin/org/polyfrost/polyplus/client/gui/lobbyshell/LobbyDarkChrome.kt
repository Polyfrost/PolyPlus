@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbyshell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ProvideThemeVariant
import org.polyfrost.design.ui.theme.PolyTheme

private val LocalUserLight = compositionLocalOf<Boolean?> { null }

@Composable
internal fun LobbyDarkChrome(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalUserLight provides PolyTheme.current.isLight) {
        ProvideThemeVariant(dark = true, keepAccent = true, content = content)
    }
}

@Composable
internal fun LobbyUserTheme(content: @Composable () -> Unit) {
    val light = LocalUserLight.current
    if (light == null) content() else ProvideThemeVariant(dark = !light, keepAccent = true, content = content)
}
