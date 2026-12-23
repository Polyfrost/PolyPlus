package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color

@Composable
internal fun LivePlayerPreview(tweak: LiveTweak, ours: Boolean, modifier: Modifier) {
    val stage = remember(tweak, ours) { LivePlayerStage(tweak, ours) }
    val slot = remember(stage) { RenderBlocksSlot("polyplus_live_player", stage) }
    DisposableEffect(stage) {
        LivePlayerScene.attach(stage.actor)
        onDispose { LivePlayerScene.detach(stage.actor) }
    }
    val frameNanos by produceState(0L) { while (true) withFrameNanos { value = it } }
    stage.horseOpacity = LocalLiveTuning.current.horseOpacity
    Column(modifier) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            RenderBlocksCanvas(slot, Modifier.matchParentSize())
            Box(
                Modifier.matchParentSize().drawBehind {
                    if (frameNanos == 0L) return@drawBehind
                    val fade = stage.actor.fadeAlpha(LivePlayerScene.partial())
                    if (fade > 0f) drawRect(Color.Black.copy(alpha = fade))
                },
            )
        }
        if (tweak == LiveTweak.SPRINT) SprintKeys(stage.actor, ours)
    }
}
