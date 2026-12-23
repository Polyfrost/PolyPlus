package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.gui.onboarding.flow.ModReads

internal enum class LiveTweak {
    CAPES,
    SKIN_LAYERS,
    SPRINT,
    MOUNT,
    FIRE,
    SHIELD,
    FULLBRIGHT,
    DYNAMIC_LIGHTS,
}

internal object LiveOurs {
    const val FIRE_HEIGHT = -0.3
    const val FIRE_OPACITY = 55f
    const val SHIELD_HEIGHT = -0.25f
    const val HORSE_OPACITY = 30f
    const val DYNAMIC_LIGHTS_MODE = 2
}

/** The sliders, on OneClient's values unless [kept] says the player already lowered one */
internal class LiveTuning(fullbright: OnboardingFeatures.Fullbright? = null, kept: ModReads? = null) {
    private val fire = kept?.takeIf { it.lowFire }
    var brightness by mutableFloatStateOf(fullbright?.brightness ?: OnboardingFeatures.FULLBRIGHT_MAX)
    var smoothFade by mutableStateOf(fullbright?.smooth ?: true)
    var fireHeight by mutableDoubleStateOf(fire?.fireHeight ?: LiveOurs.FIRE_HEIGHT)
    var fireOpacity by mutableFloatStateOf(fire?.fireOpacity ?: LiveOurs.FIRE_OPACITY)
    var shieldHeight by mutableFloatStateOf(kept?.shield?.takeIf { kept.lowShield } ?: LiveOurs.SHIELD_HEIGHT)
    var horseOpacity by mutableFloatStateOf(kept?.horse?.takeIf { kept.clearMount } ?: LiveOurs.HORSE_OPACITY)

    /** Takes over [before]'s sliders on the [answered] cards no import has values for */
    fun keepFrom(before: LiveTuning, answered: (LiveTweak) -> Boolean) {
        if (answered(LiveTweak.FIRE)) {
            fireHeight = before.fireHeight
            fireOpacity = before.fireOpacity
        }
        if (answered(LiveTweak.SHIELD)) shieldHeight = before.shieldHeight
        if (answered(LiveTweak.MOUNT)) horseOpacity = before.horseOpacity
        if (answered(LiveTweak.FULLBRIGHT)) {
            brightness = before.brightness
            smoothFade = before.smoothFade
        }
    }
}

internal val LocalLiveTuning = staticCompositionLocalOf { LiveTuning() }

@Composable
internal fun LiveTweakPreview(tweak: LiveTweak, ours: Boolean, modifier: Modifier) = when (tweak) {
    LiveTweak.SPRINT, LiveTweak.CAPES, LiveTweak.SKIN_LAYERS, LiveTweak.MOUNT -> LivePlayerPreview(tweak, ours, modifier)
    else -> LiveWorldPreview(tweak, ours, modifier)
}
