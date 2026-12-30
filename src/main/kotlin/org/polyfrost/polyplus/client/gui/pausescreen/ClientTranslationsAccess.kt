package org.polyfrost.polyplus.client.gui.pausescreen

interface ClientTranslationsAccess {
    // what a key translates to without pack glyphs (above 1.8.9 also without server or world resource packs), or null if nothing else translates it
    fun `polyplus$clientTranslation`(key: String): String? = throw AssertionError("implemented by a mixin")
}
