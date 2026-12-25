package org.polyfrost.polyplus.client.emoji

/**
 * Whether the chat screen shows emoji suggestions or the emoji picker, which cover the strip above the chat input.
 */
interface EmojiOverlayAccess {
    fun `polyplus$emojiOverlayOpen`(): Boolean = throw AssertionError("implemented by a mixin")
}
