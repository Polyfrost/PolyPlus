@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.internal.components.wheelScrollDp

// Compose only scrolls a horizontal row from horizontal wheel input, which most mice never send
internal fun Modifier.wheelScrollsHorizontally(state: ScrollState): Modifier = pointerInput(state) {
    // retargeting keeps the distance of a glide that a newer scroll event interrupts
    var target = 0f
    coroutineScope {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll) continue
                val delta = event.wheelScrollDp()
                if (abs(delta.y) <= abs(delta.x)) continue
                val forward = delta.y > 0f
                if (if (forward) !state.canScrollForward else !state.canScrollBackward) continue
                event.changes.forEach { it.consume() }
                if (!state.isScrollInProgress || (target > state.value) != forward) target = state.value.toFloat()
                target = (target + delta.y * density).coerceIn(0f, state.maxValue.toFloat())
                launch { if (Motion.reduced) state.scrollTo(target.roundToInt()) else state.animateScrollTo(target.roundToInt()) }
            }
        }
    }
}
