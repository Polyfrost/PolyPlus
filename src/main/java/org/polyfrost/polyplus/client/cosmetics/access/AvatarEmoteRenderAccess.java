package org.polyfrost.polyplus.client.cosmetics.access;

//? if > 1.8.9 {
import org.polyfrost.polyplus.client.emotes.playback.EmoteController;

public interface AvatarEmoteRenderAccess {

    default EmoteController polyplus$boundEmoteController() {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$bindEmoteController(EmoteController controller) {
        throw new AssertionError("implemented by a mixin");
    }
}
//?}
