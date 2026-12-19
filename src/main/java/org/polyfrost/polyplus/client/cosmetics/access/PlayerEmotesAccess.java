package org.polyfrost.polyplus.client.cosmetics.access;

import org.polyfrost.polyplus.client.emotes.playback.EmoteController;

public interface PlayerEmotesAccess {

    default EmoteController polyplus$emoteController() {
        throw new AssertionError("implemented by a mixin");
    }
}
