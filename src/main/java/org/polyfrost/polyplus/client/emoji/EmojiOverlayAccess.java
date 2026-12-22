package org.polyfrost.polyplus.client.emoji;

/** Whether the chat screen shows emoji suggestions or the emoji picker, which cover the strip above the chat input. */
public interface EmojiOverlayAccess {
    default boolean polyplus$emojiOverlayOpen() {
        throw new AssertionError("implemented by a mixin");
    }
}
