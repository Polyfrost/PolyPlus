@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.design.ui.theme.PolyThemeData
import org.polyfrost.design.ui.theme.ThemeStyle
import org.polyfrost.oneconfig.internal.ui.shell.ShellController
import org.polyfrost.design.ui.internal.themes.LocalTheme
import org.polyfrost.design.ui.internal.themes.surfaceOpacity
import kotlin.math.cos
import kotlin.math.sin

internal const val SOCIAL_ASSETS = "assets/polyplus/mainmenu/"

internal val SocialScrim = Color(0xB3000000)
internal val SocialWindowScrim = Color(0x40000000)
internal val SocialDangerColor = Color(0xFFFF5A5A)
internal val SocialSuccessColor = Color(0xFF239A60)
internal val KitDangerColor = Color(0xFFE35B5B)
internal val SocialWarnColor = Color(0xFFF5A623)

private const val MIN_TEXT_CONTRAST = 4.5f
private const val LUMINANCE_OFFSET = 0.05f
private const val READABLE_STEPS = 10

private fun luminanceContrast(first: Color, second: Color): Float {
    val a = first.luminance() + LUMINANCE_OFFSET
    val b = second.luminance() + LUMINANCE_OFFSET
    return maxOf(a, b) / minOf(a, b)
}

private fun contrastOver(scene: Color, text: Color, surface: Color): Float {
    val backdrop = surface.compositeOver(scene)
    return luminanceContrast(text.compositeOver(backdrop), backdrop)
}

private fun meetsTextContrast(text: Color, surface: Color): Boolean =
    minOf(contrastOver(Color.Black, text, surface), contrastOver(Color.White, text, surface)) >= MIN_TEXT_CONTRAST

private fun legibleOn(color: Color, ink: Color, surface: Color): Color {
    val step = (0..READABLE_STEPS).firstOrNull { meetsTextContrast(lerp(color, ink, it / READABLE_STEPS.toFloat()), surface) } ?: READABLE_STEPS
    return lerp(color, ink, step / READABLE_STEPS.toFloat())
}

@Composable
private fun readableText(color: Color): Color {
    val theme = PolyTheme.current
    return legibleOn(color, theme.textColor, theme.popupBackground)
}

internal val SocialDangerText: Color
    @Composable get() = readableText(SocialDangerColor)

internal val SocialSuccessText: Color
    @Composable get() = readableText(SocialSuccessColor)

internal val SocialWarnText: Color
    @Composable get() = readableText(SocialWarnColor)

internal val SocialBorderWidth = 1.dp
internal val SocialPanelBorderWidth = 1.5.dp

private const val PANEL_BORDER_ANGLE_DEG = 20.0

internal val SocialPanelBorderBrush: Brush
    @Composable get() {
        val ink = PolyTheme.current.textColor
        return remember(ink) { panelBorderBrush(ink) }
    }

private fun panelBorderBrush(ink: Color): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val radians = Math.toRadians(PANEL_BORDER_ANGLE_DEG)
        val ux = cos(radians).toFloat()
        val uy = sin(radians).toFloat()
        val len = size.width * ux + size.height * uy
        return LinearGradientShader(
            from = Offset.Zero,
            to = Offset(ux * len, uy * len),
            colors = listOf(
                ink.copy(alpha = 0.5f),
                ink.copy(alpha = 0.15f),
                ink.copy(alpha = 0.5f),
            ),
            colorStops = listOf(0f, 0.5f, 1f),
        )
    }
}

internal val SocialTextPrimary: Color
    @Composable get() = PolyTheme.current.textColor

internal val SocialTextSecondary: Color
    @Composable get() = PolyTheme.current.textColorSecondary

internal val SocialBorderColor: Color
    @Composable get() = PolyTheme.current.borderColor

internal val SocialWindowShape: Shape
    @Composable
    get() = PolyTheme.current.backgroundShape

internal val PolyThemeData.translucentSurfaces: Boolean
    get() = popupBackground.alpha < 1f

internal val polyGlassTheme: Boolean
    @Composable get() = PolyTheme.current.style == ThemeStyle.Glass

private const val DEFAULT_PAGE_OPACITY = 88f
private const val FULL_OPACITY = 100f

@Composable
private fun surfaceOpacity(color: Color, percent: Float, defaultPercent: Float): Color {
    val alpha = if (PolyTheme.current.translucentSurfaces) color.alpha * percent / defaultPercent else percent / FULL_OPACITY
    return color.copy(alpha = alpha.coerceIn(0f, 1f))
}

internal val SocialWindowBackground: Color
    @Composable get() = surfaceOpacity(PolyTheme.current.pageBackground, ShellController.shared.appearance.pageOpacity, DEFAULT_PAGE_OPACITY)

internal val SocialPanelShape: Shape
    @Composable
    get() = PolyTheme.current.popupShape

internal val SocialPopupBackground: Color
    @Composable get() = PolyTheme.current.popupBackground

internal val SocialCardBackground: Color
    @Composable get() = PolyTheme.current.modCardBackground

internal val SocialFieldShape: Shape
    @Composable
    get() = PolyTheme.shapes.medium

internal val SocialControlBackground: Color
    @Composable get() = PolyTheme.current.componentBackground

internal val SocialHoverBorder: Color
    @Composable get() = PolyTheme.current.textColorSecondary

internal val Color.asSocialSelected: Color get() = copy(alpha = 0.22f)

private const val LIGHT_PANEL_ALPHA = 0.92f
private const val PANEL_ALPHA_FLOOR = 0.72f

internal val PanelSurface: Color
    @Composable get() {
        val theme = PolyTheme.current
        val glass = theme.pageBackground
        return when {
            theme.style == ThemeStyle.Glass -> LocalTheme.current.surfaceOpacity(glass, ShellController.shared.appearance.pageOpacity, DEFAULT_PAGE_OPACITY)
            glass.alpha < 1f && theme.isLight -> theme.popupBackground.copy(alpha = LIGHT_PANEL_ALPHA)
            glass.alpha < PANEL_ALPHA_FLOOR -> glass.copy(alpha = PANEL_ALPHA_FLOOR)
            else -> glass
        }
    }

internal val CardSurface: Color
    @Composable get() = PolyTheme.current.componentBackground.compositeOver(PolyTheme.current.popupBackground)
