package org.polyfrost.polyplus.client.gui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos

/** One of setup's pictures of a screen: built over a few frames, and never acting on the real game */
internal val LocalSetupPicture = staticCompositionLocalOf { false }

/** How many frames this has been shown for, up to [last]. A real screen starts at [last], so it's whole right away */
@Composable
internal fun buildStep(last: Int): Int {
    if (!LocalSetupPicture.current) return last
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (step < last) {
            withFrameNanos {}
            step++
        }
    }
    return step
}
