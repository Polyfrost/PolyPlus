package org.polyfrost.polyplus.client.gui.screens

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.polyfrost.polyplus.client.gui.MenuScale
import org.polyfrost.polyplus.client.gui.usableScale

internal object ShellModal {
    val MaxWidth = 980.dp
    val MaxHeight = 640.dp
    val Radius = 20.dp
    const val WIDTH_SHARE = 0.7f
    const val HEIGHT_SHARE = 0.8f
    const val UI_SCALE = 1.3f
}

@Composable
internal fun shellModalDensity(widthPx: Float, heightPx: Float): Density {
    val outer = LocalDensity.current
    val fit = minOf(
        widthPx * ShellModal.WIDTH_SHARE / ShellModal.MaxWidth.value,
        heightPx * ShellModal.HEIGHT_SHARE / ShellModal.MaxHeight.value,
    )
    val scale = MenuScale.scale(fit, outer.density * ShellModal.UI_SCALE)
    return remember(scale, outer.fontScale) { Density(usableScale(scale), usableScale(outer.fontScale)) }
}

internal fun Modifier.shellModalSize(): Modifier = this
    .fillMaxWidth(ShellModal.WIDTH_SHARE)
    .widthIn(max = ShellModal.MaxWidth)
    .fillMaxHeight(ShellModal.HEIGHT_SHARE)
    .heightIn(max = ShellModal.MaxHeight)
