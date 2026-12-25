package org.polyfrost.polyplus.client.cosmetics.access

//? if > 1.8.9 {
import org.polyfrost.polyplus.client.emotes.playback.EmoteController

interface AvatarEmoteRenderAccess {
    fun `polyplus$boundEmoteController`(): EmoteController = throw AssertionError("implemented by a mixin")

    fun `polyplus$bindEmoteController`(controller: EmoteController): Unit = throw AssertionError("implemented by a mixin")
}
//?}
