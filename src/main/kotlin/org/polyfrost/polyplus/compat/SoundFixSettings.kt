package org.polyfrost.polyplus.compat

//? if = 1.8.9 {
/*import io.github.moehreag.soundfix.subtitles.SubtitlesHud
import net.minecraft.client.Minecraft
import org.polyfrost.polyplus.client.gui.screens.settings.SettingKind
import org.polyfrost.polyplus.client.gui.screens.settings.SettingRow
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsLabels

internal object SoundFixSettings {
    private const val SUBTITLES_KEY = "options.showSubtitles"
    private const val SUBTITLES_LABEL = "polyplus.showSubtitles"

    fun subtitlesRow(): SettingRow {
        val hud = SubtitlesHud.getInstance()
        return SettingRow(SUBTITLES_KEY, SettingsLabels.text(SUBTITLES_LABEL), null, SettingKind.Toggle(hud.showSubtitles) {
            hud.showSubtitles = it
            Minecraft.getInstance().options.save()
        })
    }
}
*///?}
