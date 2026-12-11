@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import com.mojang.blaze3d.platform.InputConstants
import kotlin.math.pow
import kotlinx.coroutines.delay
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.oneconfig.api.ui.v1.OneConfigPrefs
import org.polyfrost.oneconfig.internal.ThemeConfig
import org.polyfrost.design.ui.internal.components.RetainedVisibility
import org.polyfrost.oneconfig.internal.ui.guiCloseAnimationMillis
import org.polyfrost.polyplus.client.gui.gamesocial.SocialWindow
import org.polyfrost.polyplus.client.gui.gamesocial.SocialWindowState
import org.polyfrost.polyplus.client.social.SocialOverlay
import org.polyfrost.polyplus.client.social.SupportNavigation

class SocialOverlayScreen(previousScreen: Screen?) : OverlayScreen(previousScreen) {
    private val window = SocialWindowState(this, SocialOverlay.consumeAutoHostCurrentWorld())

    private var closing by mutableStateOf(false)

    @Volatile private var closeStartedAt = 0L

    @Volatile private var closeMillis = 0L

    init {
        if (SocialOverlay.consumeOpenVoice()) window.showVoice()
        if (SupportNavigation.consumePendingOverlay()) window.showSupport()
    }

    fun showSupport() = window.showSupport()

    //? if > 1.8.9 {
    override fun isPauseScreen(): Boolean = previous?.isPauseScreen == true
    //?} else {
    /*override fun shouldPauseGame(): Boolean = previous?.shouldPauseGame() == true
    *///?}

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        val handled = when (key) {
            InputConstants.KEY_ESCAPE -> {
                if (!closing && !window.escape()) requestClose()
                true
            }
            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> window.enter()
            else -> false
        }
        return handled || super.handleKeyPressed(key, modifiers)
    }

    fun requestClose() {
        if (closing) return
        closeMillis = guiCloseAnimationMillis()
        closeStartedAt = System.currentTimeMillis()
        closing = true
    }

    override fun onClosed() {
        closing = false
    }

    override fun blurAlpha(): Float {
        val alpha = super.blurAlpha()
        if (!closing) return alpha
        if (closeMillis <= 0L) return 0f
        val progress = ((System.currentTimeMillis() - closeStartedAt).toFloat() / closeMillis).coerceIn(0f, 1f)
        return alpha * (1f - EaseOutExpo.transform(progress))
    }

    @Composable
    override fun content(onClose: () -> Unit) {
        val dim = remember { Animatable(if (OneConfigPrefs.animationsEnabled) 0f else 1f) }
        LaunchedEffect(closing) {
            if (!closing) {
                dim.animateTo(1f, tween(DIM_FADE_MILLIS))
            } else if (closeMillis <= 0L) {
                dim.snapTo(0f)
            } else {
                dim.animateTo(0f, tween(closeMillis.toInt(), easing = EaseOutExpo))
            }
        }
        LaunchedEffect(closing) {
            if (closing) {
                delay(closeMillis)
                onClose()
            }
        }
        val dimmed = inGame()
        Box(
            Modifier.fillMaxSize().drawBehind { if (dimmed) drawRect(Color.Black, alpha = DIM_ALPHA * dim.value) },
            propagateMinConstraints = true,
        ) {
            SocialWindow(window, !closing, ::requestClose)
        }
    }
}

private const val OPEN_HIDDEN_SCALE = 0.9f

private const val DIM_ALPHA = 0.2f

private const val DIM_FADE_MILLIS = 250

private val EaseOutExpo = Easing { x -> if (x >= 1f) 1f else 1f - 2f.pow(-10f * x) }

@Composable
internal fun SocialWindowAnimation(visible: Boolean, content: @Composable () -> Unit) {
    val openMillis = if (OneConfigPrefs.guiOpenAnimation) (ThemeConfig.animationTime * 1000f).toInt().coerceAtLeast(1) else 1
    val closeMillis = guiCloseAnimationMillis().toInt().coerceAtLeast(1)
    RetainedVisibility(
        visible = visible,
        enter = tween(openMillis, easing = EaseOutExpo),
        exit = tween(closeMillis, easing = EaseOutCubic),
        modifier = Modifier.fillMaxSize(),
        hiddenScale = OPEN_HIDDEN_SCALE,
    ) {
        content()
    }
}
