package org.polyfrost.polyplus.client.gui.screens.settings

import java.util.Locale
//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
//?} elif = 1.8.9 {
/*import net.minecraft.client.resource.language.I18n
*///?}

internal object SettingsLabels {
    private const val CATEGORY_PREFIX = "polyplus.settings.category."
    private const val GROUP_PREFIX = "polyplus.settings.group."
    private val nonWord = Regex("[^a-z0-9]+")

    private val english = mapOf(
        "options.notifications.display_time" to "Minecraft toast duration",
        "options.narrator" to "Minecraft narrator",
        "options.accessibility.narrator_hotkey" to "Narrator toggle shortcut",
        "soundCategory.voice" to "Minecraft narrator and voices",
        "options.telemetry" to "Minecraft telemetry data",
        "options.realmsNotifications" to "Realms news and invites",
        "options.allowServerListing" to "Show my name in server player lists",
        "options.online.friends.header" to "Minecraft friends",
        "options.friendsList" to "Minecraft friends list",
        "options.allowFriendRequests" to "Allow Minecraft friend requests",
        "options.inGameNotification" to "Minecraft friend alerts in game",
        "options.sharePresence" to "Activity shown to Minecraft friends",
        "options.online.xboxSettings" to "Xbox privacy settings",
        "options.chat.visibility" to "Chat visibility",
        "options.chat.color" to "Chat colors",
        "options.chat.links" to "Clickable web links",
        "options.chat.links.prompt" to "Ask before opening links",
        "options.chat.delay_instant" to "Chat message delay",
        "options.chat.drafts" to "Keep unsent chat messages",
        "options.chat.width" to "Chat width",
        "options.chat.height.focused" to "Chat height when open",
        "options.chat.height.unfocused" to "Chat height when closed",
        "options.chat.line_spacing" to "Chat line spacing",
        "options.musicToast" to "Now playing toast",
        "options.showNowPlayingToast" to "Show now playing toast",
        "options.showSubtitles" to "Sound subtitles",
        "options.accessibility.menu_background_blurriness" to "Minecraft menu background blur",
        "options.accessibility.panorama_speed" to "Title screen panorama speed",
        "options.hideSplashTexts" to "Hide title screen splash text",
        "options.darkMojangStudiosBackgroundColor" to "Black Mojang loading screen",
        "options.glintSpeed" to "Enchantment glint speed",
        "options.glintStrength" to "Enchantment glint strength",
    )

    private val categoryKeys = mapOf(
        SettingsCategory.Video to listOf("options.videoTitle"),
        SettingsCategory.Sound to listOf("options.sounds.title"),
        SettingsCategory.Controls to listOf("controls.title"),
        SettingsCategory.Mouse to listOf("options.mouse_settings.title"),
        SettingsCategory.Skin to listOf("options.skinCustomisation.title"),
        SettingsCategory.Accessibility to listOf("options.accessibility.title"),
        SettingsCategory.Language to listOf("options.language.title", "options.language"),
        SettingsCategory.Chat to listOf("options.chat.title"),
        SettingsCategory.Online to listOf("options.online.title"),
        SettingsCategory.Packs to listOf("resourcePack.title"),
        SettingsCategory.Mods to listOf("polyplus.settings.moreFromMods"),
    )

    fun category(category: SettingsCategory): String {
        if (isEnglish()) return category.english
        own(CATEGORY_PREFIX + category.name.lowercase(Locale.ROOT), "").takeIf { it.isNotEmpty() }?.let { return it }
        val keys = categoryKeys[category] ?: return category.english
        for (key in keys) {
            val translated = runCatching { translate(key) }.getOrNull() ?: continue
            if (translated == key) continue
            val cleaned = translated.trim().removeSuffix("...").removeSuffix("…").trim()
            if (cleaned.isNotEmpty()) return cleaned
        }
        return category.english
    }

    fun label(key: String, fallback: String): String = if (isEnglish()) english[key] ?: fallback else fallback

    fun own(key: String, fallback: String, vararg args: Any): String =
        runCatching { translate(key, *args) }.getOrNull()?.takeIf { it.isNotBlank() && it != key } ?: if (args.isEmpty()) fallback else fallback.format(*args)

    fun group(english: String): String = own(GROUP_PREFIX + english.lowercase(Locale.ROOT).replace(nonWord, "_").trim('_'), english)

    //? if > 1.8.9 {
    fun text(key: String): String = label(key, translate(key))

    fun language(): Any? = Language.getInstance()

    private fun translate(key: String, vararg args: Any): String = Component.translatable(key, *args).string

    private fun isEnglish(): Boolean = isEnglishCode(runCatching { Minecraft.getInstance().languageManager.selected }.getOrNull())
    //?} elif = 1.8.9 {
    /*fun text(key: String): String = label(key, translate(key))

    fun language(): Any? = runCatching { SettingsLegacyOptions.currentLanguage() }.getOrNull()

    private fun translate(key: String, vararg args: Any): String = I18n.translate(key, *args)

    private fun isEnglish(): Boolean = SettingsLegacyOptions.isEnglish()
    *///?}

    private fun isEnglishCode(code: String?): Boolean = code != null && code.lowercase(Locale.ROOT).startsWith("en_")
}
