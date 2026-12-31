package org.polyfrost.polyplus.client.gui.pausescreen

//? if = 1.8.9 {
/*
class LegacyTranslations : HashMap<String, String>() {
    private val client = HashMap<String, String>()

    fun client(key: String): String? = client[key]

    override fun put(key: String, value: String): String? {
        if (key !in client || !PauseText.hasPackGlyphs(value)) client[key] = value
        return super.put(key, value)
    }

    override fun clear() {
        client.clear()
        super.clear()
    }
}
*///?}
