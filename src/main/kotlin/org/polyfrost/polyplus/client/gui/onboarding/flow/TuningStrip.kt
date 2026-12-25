@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11y
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.gui.OnboardingKeyCapture
import org.polyfrost.polyplus.client.gui.OnboardingSlider
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTweak
import org.polyfrost.polyplus.client.gui.onboarding.live.LocalLiveTuning
import java.util.Locale
import kotlin.math.roundToInt

internal val LiveTweak.tunable: Boolean get() = tuningRows > 0

internal val LiveTweak.tuningRows: Int
    get() = when (this) {
        LiveTweak.MOUNT, LiveTweak.SHIELD -> 1
        LiveTweak.FIRE -> if (OnboardingFeatures.fireOverlayOpacityAvailable) 2 else 1
        LiveTweak.FULLBRIGHT -> 2
        else -> 0
    }

internal const val TUNING_ROW_HEIGHT = 30f

@Composable
internal fun TuningControls(tweak: LiveTweak, width: Float, onTune: () -> Unit) {
    val tuning = LocalLiveTuning.current
    // The handler outlives recompositions, so it calls the current card's callback
    val tune by rememberUpdatedState(onTune)
    Column(
        Modifier
            .width(width.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press) tune()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(ROW_GAP.dp),
    ) {
        when (tweak) {
            LiveTweak.MOUNT -> TuneSlider("Opacity", width, tuning.horseOpacity, OnboardingFeatures.HORSE_OPACITY_MIN, OnboardingFeatures.HORSE_OPACITY_MAX, ::percent) {
                tuning.horseOpacity = it
            }

            LiveTweak.FIRE -> {
                TuneSlider(
                    "Height",
                    width,
                    tuning.fireHeight.toFloat(),
                    OnboardingFeatures.FIRE_OVERLAY_MIN.toFloat(),
                    OnboardingFeatures.FIRE_OVERLAY_MAX.toFloat(),
                    ::height,
                ) { tuning.fireHeight = it.toDouble() }
                if (OnboardingFeatures.fireOverlayOpacityAvailable) {
                    TuneSlider("Opacity", width, tuning.fireOpacity, OnboardingFeatures.FIRE_OPACITY_MIN, OnboardingFeatures.FIRE_OPACITY_MAX, ::percent) {
                        tuning.fireOpacity = it
                    }
                }
            }

            LiveTweak.SHIELD -> TuneSlider("Height", width, tuning.shieldHeight, OnboardingFeatures.SHIELD_HEIGHT_MIN, OnboardingFeatures.SHIELD_HEIGHT_MAX, ::height) {
                tuning.shieldHeight = it
            }

            LiveTweak.FULLBRIGHT -> {
                TuneSlider("Brightness", width, tuning.brightness, 0f, OnboardingFeatures.FULLBRIGHT_MAX, ::percent) {
                    val step = OnboardingFeatures.FULLBRIGHT_STEP
                    tuning.brightness = (it / step).roundToInt() * step
                }
                val half = (width - ROW_GAP) / 2f
                Row(horizontalArrangement = Arrangement.spacedBy(ROW_GAP.dp)) {
                    Chip(
                        "Smooth fade", tuning.smoothFade, { tuning.smoothFade = !tuning.smoothFade },
                        Modifier.size(half.dp, TUNING_ROW_HEIGHT.dp), size = ControlSize.Compact,
                    )
                    ToggleKeyButton(half)
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun ToggleKeyButton(width: Float) {
    var capturing by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf(OnboardingFeatures.fullbrightKeyLabel() ?: "Unbound") }
    DisposableEffect(Unit) {
        onDispose { OnboardingKeyCapture.pending = null }
    }
    Chip(
        if (capturing) "Press a key" else "Key: $label",
        capturing,
        {
            if (!capturing) {
                capturing = true
                A11y.say("Press a key to bind, or Escape to cancel", true)
                OnboardingKeyCapture.pending = { key ->
                    capturing = false
                    OnboardingKeyCapture.pending = null
                    if (key != null && OnboardingFeatures.bindFullbrightKey(key)) {
                        label = OnboardingFeatures.fullbrightKeyLabel() ?: "Unbound"
                    }
                    A11y.say("Toggle key: $label", true)
                }
            }
        },
        Modifier.size(width.dp, TUNING_ROW_HEIGHT.dp),
        size = ControlSize.Compact,
        contentDescription = "Toggle key: " + if (capturing) "press a key, or Escape to cancel" else label,
    )
}

@Composable
private fun TuneSlider(label: String, width: Float, value: Float, min: Float, max: Float, format: (Float) -> String, onValue: (Float) -> Unit) {
    val span = max - min
    Row(Modifier.height(TUNING_ROW_HEIGHT.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.width(LABEL_WIDTH.dp),
            color = PolyTheme.current.mutedText,
            style = PolyTheme.current.typography.small.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(ROW_GUTTER.dp))
        OnboardingSlider(
            progress = ((value - min) / span).coerceIn(0f, 1f),
            width = width - LABEL_WIDTH - VALUE_WIDTH - ROW_GUTTER * 2f,
            label = label,
            valueText = { format(min + it * span) },
        ) { onValue(min + it * span) }
        Spacer(Modifier.width(ROW_GUTTER.dp))
        Text(
            format(value),
            modifier = Modifier.width(VALUE_WIDTH.dp),
            style = PolyTheme.current.typography.small.copy(fontWeight = FontWeight.Medium),
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun percent(value: Float): String = "${value.roundToInt()}%"

private fun height(value: Float): String = if (value >= -HEIGHT_EPSILON) VANILLA_NAME else String.format(Locale.ROOT, "%.2f", value)

private const val ROW_GAP = 6f
private const val ROW_GUTTER = 8f
private const val LABEL_WIDTH = 72f
private const val VALUE_WIDTH = 56f
private const val HEIGHT_EPSILON = 0.001f
