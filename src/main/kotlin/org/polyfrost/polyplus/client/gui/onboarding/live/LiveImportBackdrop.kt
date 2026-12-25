package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

//? if > 1.8.9 {
import net.minecraft.world.phys.Vec3
import kotlin.math.sin

/**
 * The world an imported HUD is pictured over: the lobby's own village, seen as a player standing
 * at the start of its path, looking slowly from side to side
 */
@Composable
internal fun LiveImportBackdrop(modifier: Modifier) = LiveSceneCanvas(
    LiveSpot.RIDING_PATH,
    modifier,
    camera = { place, time ->
        val eye = place.feet.add(0.0, EYE_HEIGHT, 0.0)
        val ahead = place.ahead(LOOK_DISTANCE)
        val rad = Math.toRadians(place.yaw.toDouble())
        val sway = sin(time * DRIFT_SPEED) * DRIFT_WIDTH
        // Sideways from where the path runs, so the look drifts across the village
        val target = Vec3(ahead.x + Math.cos(rad) * sway, eye.y - LOOK_DROP, ahead.z + Math.sin(rad) * sway)
        LiveCamera.lookingAt(eye, target)
    },
    drawEntities = { _, _ -> },
)

/** Starts on the backdrop's terrain while the player is still picking a client */
internal fun prepareImportBackdrop() {
    LiveSceneTerrain.current(LiveSpot.RIDING_PATH)
}

private const val EYE_HEIGHT = 1.62
private const val LOOK_DISTANCE = 14.0
private const val LOOK_DROP = 1.2
private const val DRIFT_SPEED = 0.12f
private const val DRIFT_WIDTH = 2.5
//?} else {
/*import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/^* Without the live world on this version, a night sky over snow ^/
@Composable
internal fun LiveImportBackdrop(modifier: Modifier) = Box(
    modifier.background(Brush.verticalGradient(listOf(Color(0xFF0B1030), Color(0xFF1C2A5A), Color(0xFF5D6E9E), Color(0xFF8E9CC4)))),
)

internal fun prepareImportBackdrop() = Unit
*///?}
