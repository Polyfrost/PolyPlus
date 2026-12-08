package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
//? if > 1.8.9 {
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
//?}

/**
 * Where the player's name tag sits over a Spotlight pause preview, as a share of the picture's width and height.
 * The in-game Spotlight works this out from the real camera; the preview's camera is the backdrop's, so the backdrop
 * fills this in each frame.
 */
internal class LivePauseTag {
    @Volatile
    var spot: Offset? = null
        private set

    //? if > 1.8.9 {
    fun place(camera: LiveCamera, head: Vec3, aspect: Float) {
        val yaw = Math.toRadians(camera.yaw.toDouble())
        val pitch = Math.toRadians(camera.pitch.toDouble())
        // The same facing LiveCamera.lookingAt turns a direction into
        val forward = Vec3(-sin(yaw) * cos(pitch), -sin(pitch), cos(yaw) * cos(pitch))
        val right = forward.cross(Vec3(0.0, 1.0, 0.0)).normalize()
        val up = right.cross(forward)
        val delta = head.subtract(camera.position)
        val depth = delta.dot(forward)
        if (depth < MIN_DEPTH) return
        val half = tan(Math.toRadians(camera.fov / 2.0))
        spot = Offset(
            (0.5 + 0.5 * (delta.dot(right) / depth) / (half * aspect)).toFloat(),
            (0.5 - 0.5 * (delta.dot(up) / depth) / half).toFloat(),
        )
    }

    private companion object {
        const val MIN_DEPTH = 0.1
    }
    //?}
}

/** [tag] null is the Full style's still, first-person view; a tag asks for Spotlight's stepped-back view of the player */
internal class LivePauseShot(val tag: LivePauseTag?)

/** The world a pause menu preview sits over, instead of the title screen's panorama */
@Composable
internal fun LivePauseBackdrop(tag: LivePauseTag?, modifier: Modifier) {
    //? if > 1.8.9 {
    val stage = remember(tag) { LivePlayerStage(LiveTweak.SKIN_LAYERS, false, LivePauseShot(tag)) }
    val slot = remember(stage) { RenderBlocksSlot("polyplus_live_pause", stage) }
    DisposableEffect(stage) {
        LivePlayerScene.attach(stage.actor)
        onDispose { LivePlayerScene.detach(stage.actor) }
    }
    Box(modifier) { RenderBlocksCanvas(slot, Modifier.matchParentSize()) }
    //?} else {
    /*RenderScreenPreview(RenderScreenKind.BACKDROP, modifier, note = false)
    *///?}
}
