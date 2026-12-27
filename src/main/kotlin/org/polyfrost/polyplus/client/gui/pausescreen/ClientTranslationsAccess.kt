package org.polyfrost.polyplus.client.gui.pausescreen

interface ClientTranslationsAccess {
    // what a key translates to without server or world resource packs and without pack glyphs, or null if nothing else translates it
    fun `polyplus$clientTranslation`(key: String): String? = throw AssertionError("implemented by a mixin")
}
