@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.flow.first
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.A11yRole
import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.liquidGlass
import org.polyfrost.oneconfig.api.ui.v1.components.oneConfigClickable
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.gui.isLightTheme

private const val STRIDE = 204f
private const val PILL_WIDTH = 200f

internal class GlassModePill(initial: Float) {
    var left by mutableFloatStateOf(initial)
        private set
    var right by mutableFloatStateOf(initial + PILL_WIDTH)
        private set
    var heldPosition by mutableStateOf<Float?>(null)
    private val back = Edge(initial)
    private val front = Edge(initial + PILL_WIDTH)

    fun settled(target: Float) = back.close(target) && front.close(target + PILL_WIDTH)

    fun snap(target: Float) {
        back.position = target
        back.velocity = 0f
        front.position = target + PILL_WIDTH
        front.velocity = 0f
        update()
    }

    fun step(target: Float, forward: Boolean, held: Boolean, dt: Float) {
        // A click moves the lens as a unit. Only the pointer can pull its leading edge away.
        val fast = if (held) 63f else 34f
        val slow = if (held) 29f else 32f
        val damping = if (held) 0.77f else 0.96f
        back.follow(target, if (forward) slow else fast, damping, dt)
        front.follow(target + PILL_WIDTH, if (forward) fast else slow, damping, dt)
        update()
    }

    private fun update() {
        left = back.position
        right = front.position
    }
}

private class Edge(var position: Float) {
    var velocity = 0f

    fun close(target: Float) = abs(position - target) < 0.12f && abs(velocity) < 3f

    fun follow(target: Float, omega: Float, damping: Float, dt: Float) {
        val decay = omega * damping
        val frequency = omega * sqrt(1f - damping * damping)
        val displacement = position - target
        val slope = (velocity + decay * displacement) / frequency
        val c = cos(frequency * dt)
        val s = sin(frequency * dt)
        val envelope = exp(-decay * dt)
        val offset = displacement * c + slope * s
        position = target + envelope * offset
        velocity = envelope * (frequency * (-displacement * s + slope * c) - decay * offset)
    }
}

@Composable
internal fun rememberGlassModePill(light: Boolean, enabled: Boolean): GlassModePill {
    val target = if (light) STRIDE else 0f
    val pill = remember { GlassModePill(target) }
    val animate = enabled && !Motion.reduced
    val selection by rememberUpdatedState(target)
    LaunchedEffect(pill, animate) {
        var previous = target
        var forward = true
        while (true) {
            val next = snapshotFlow { pill.heldPosition ?: selection }.first { !pill.settled(it) }
            if (!animate) {
                pill.snap(next)
                continue
            }
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val held = pill.heldPosition
                val destination = held ?: selection
                if (abs(destination - previous) > 0.01f) forward = destination > previous
                previous = destination
                pill.step(destination, forward, held != null, ((now - last) / 1e9f).coerceIn(0f, 0.05f))
                last = now
                if (pill.settled(destination)) {
                    pill.snap(destination)
                    break
                }
            }
        }
    }
    return pill
}

@Composable
internal fun GlassModePicker(
    modifier: Modifier,
    light: Boolean,
    pill: GlassModePill,
    darkIcon: String,
    lightIcon: String,
    onSelect: (Boolean) -> Unit,
) {
    val theme = OneConfigTheme.current
    val track = if (theme.isLightTheme) Color(0x54E5E7EB) else Color(0x6030333B)
    val tint = if (theme.isLightTheme) Color(0x52FFFFFF) else Color(0x5E565E6B)
    val center = (pill.left + pill.right) * 0.5f
    val span = (pill.right - pill.left).coerceIn(PILL_WIDTH * 0.73f, PILL_WIDTH * 1.38f)
    val left = (center - span * 0.5f).coerceAtLeast(-2f)
    val right = (center + span * 0.5f).coerceAtMost(STRIDE + PILL_WIDTH + 2f)
    val heightScale = 1f - ((span / PILL_WIDTH - 1f) * 0.40f).coerceIn(-0.09f, 0.13f)
    val height = 26f * heightScale * if (pill.heldPosition != null) 1.05f else 1f
    val select by rememberUpdatedState(onSelect)
    Box(
        modifier.width(410.dp).height(32.dp).clip(CircleShape).background(track)
            .pointerInput(pill) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val origin = if (down.position.x.toDp().value >= 205f) STRIDE else 0f
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            val delta = change.position - down.position
                            val position = (origin + delta.x.toDp().value).coerceIn(0f, STRIDE)
                            if (!change.pressed) {
                                if (pill.heldPosition != null) {
                                    change.consume()
                                    select(position >= STRIDE / 2f)
                                }
                                break
                            }
                            if (pill.heldPosition == null && abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                            if (pill.heldPosition != null || abs(delta.x) > viewConfiguration.touchSlop) {
                                pill.heldPosition = position
                                change.consume()
                            }
                        }
                    } finally {
                        pill.heldPosition = null
                    }
                }
            }
            .padding(3.dp),
    ) {
        Box(
            Modifier.offset(left.dp, ((26f - height) * 0.5f).dp)
                .width((right - left).coerceAtLeast(1f).dp).height(height.dp)
                .liquidGlass(CircleShape, frosted = true)
                .background(tint, CircleShape),
        )
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(false to darkIcon, true to lightIcon).forEach { (isLight, icon) ->
                val label = if (isLight) "Light" else "Dark"
                val selected = light == isLight
                val ink = if (selected) theme.textColor else theme.textColorSecondary
                Row(
                    Modifier.weight(1f).height(26.dp)
                        .oneConfigClickable(
                            label, { onSelect(isLight) }, A11yRole.Option,
                            selected = selected, shape = CircleShape, indication = false,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
                    Text(label, color = ink, style = theme.typography.small.copy(fontWeight = FontWeight.Medium))
                }
            }
        }
    }
}
