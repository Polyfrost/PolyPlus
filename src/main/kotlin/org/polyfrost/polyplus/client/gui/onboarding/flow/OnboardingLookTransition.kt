@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.theme.PolyThemeData
import org.polyfrost.design.ui.theme.ProvidePolyTheme
import org.polyfrost.design.ui.theme.ThemeStyle
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.gui.familyVariant
import org.polyfrost.polyplus.client.gui.lobbyshell.onboardingSceneFrost

internal data class OnboardingLook(val light: Boolean, val style: Int, val theme: PolyThemeData) {
    val sceneFrost: Float
        get() = if (theme.style != ThemeStyle.Glass && theme.pageBackground.alpha < 1f) 1f else 0f
}

@Composable
internal fun OnboardingLookTransition(
    modifier: Modifier,
    look: OnboardingLook,
    lobbyHost: Boolean,
    surface: @Composable (Modifier) -> Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = Motion.reduced
    val transition = if (reduced) null else updateTransition(look, label = "Onboarding appearance")
    val frost = transition?.animateFloat(transitionSpec = { tween(Motion.standard) }, label = "Scene frost") { it.sceneFrost }
        ?: rememberUpdatedState(look.sceneFrost)

    Box(if (lobbyHost) modifier.onboardingSceneFrost { frost.value } else modifier) {
        if (transition == null) {
            ProvidePolyTheme(theme = look.theme) {
                Box(surface(Modifier.matchParentSize()))
                content()
            }
            return@Box
        }

        transition.AnimatedContent(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                // Keep the lower surface opaque until a solid replacement covers it.
                val solid = initialState.theme.pageBackground.alpha == 1f && targetState.theme.pageBackground.alpha == 1f
                val exit = if (solid) fadeOut(tween(1, delayMillis = Motion.standard - 1)) else fadeOut(tween(Motion.standard))
                (fadeIn(tween(Motion.standard)) togetherWith exit).using(null)
            },
        ) { rendered ->
            ProvidePolyTheme(theme = rendered.theme) { Box(surface(Modifier.fillMaxSize())) }
        }

        // Keep one set of controls. Switch their contrast once the panel is closer to the new palette.
        val lightness = transition.animateFloat(transitionSpec = { tween(Motion.standard) }, label = "Surface lightness") {
            if (it.light) 1f else 0f
        }
        val light by remember(lightness) { derivedStateOf { lightness.value >= 0.5f } }
        val foreground = remember(look, light) {
            look.theme.familyVariant(light) ?: OnboardingFeatures.uiStyleTheme(look.style, light)
        }
        // Start OneConfig's provider and controls on the same palette, without a second color tween.
        key(foreground) {
            ProvidePolyTheme(theme = foreground, content = content)
        }
    }
}
