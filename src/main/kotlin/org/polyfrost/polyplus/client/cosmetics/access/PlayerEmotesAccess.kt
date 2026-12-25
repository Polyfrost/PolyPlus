package org.polyfrost.polyplus.client.cosmetics.access

import org.polyfrost.polyplus.client.emotes.playback.EmoteController

interface PlayerEmotesAccess {
    fun `polyplus$emoteController`(): EmoteController = throw AssertionError("implemented by a mixin")
}
