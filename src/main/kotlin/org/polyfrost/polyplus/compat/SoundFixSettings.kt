package org.polyfrost.polyplus.compat

//? if = 1.8.9 {
/*import io.github.moehreag.soundfix.SoundFix
import io.github.moehreag.soundfix.sounds.SoundEngine
import io.github.moehreag.soundfix.subtitles.SubtitlesHud
import net.minecraft.client.Minecraft
import org.polyfrost.polyplus.client.gui.screens.settings.SettingKind
import org.polyfrost.polyplus.client.gui.screens.settings.SettingRow
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsLabels

internal object SoundFixSettings {
    private const val SUBTITLES_KEY = "options.showSubtitles"
    private const val SUBTITLES_LABEL = "polyplus.showSubtitles"
    private const val DEVICE_KEY = "options.audioDevice"
    private const val DEVICE_LABEL = "polyplus.outputDevice"
    private const val DEVICE_DEFAULT = "polyplus.outputDevice.default"
    private const val DIRECTIONAL_KEY = "options.directionalAudio"
    private const val DIRECTIONAL_LABEL = "polyplus.directionalAudio"
    private const val DIRECTIONAL_HINT = "polyplus.directionalAudio.tooltip"

    private const val DEVICE_REFRESH_MILLIS = 5000L

    private var cachedDevices: List<String> = emptyList()
    private var devicesReadAt = 0L

    fun rows(): List<SettingRow> = listOf(deviceRow(), directionalRow(), subtitlesRow())

    private fun availableDevices(): List<String> {
        val now = System.currentTimeMillis()
        if (now - devicesReadAt >= DEVICE_REFRESH_MILLIS) {
            cachedDevices = SoundFix.engine.getAvailableSoundDevices()
            devicesReadAt = now
        }
        return cachedDevices
    }

    private fun deviceRow(): SettingRow {
        val current = SoundFix.currentOutputDevice
        val available = listOf("") + availableDevices()
        val devices = if (current in available) available else available + current
        val labels = devices.map { if (it.isEmpty()) SettingsLabels.text(DEVICE_DEFAULT) else it.removePrefix(SoundEngine.OPEN_AL_SOFT_PREFIX) }
        val selected = devices.indexOf(current)
        return SettingRow(DEVICE_KEY, SettingsLabels.text(DEVICE_LABEL), null, SettingKind.Choice(labels, selected) {
            SoundFix.currentOutputDevice = devices[it]
            reloadSounds()
        })
    }

    private fun directionalRow(): SettingRow =
        SettingRow(DIRECTIONAL_KEY, SettingsLabels.text(DIRECTIONAL_LABEL), SettingsLabels.text(DIRECTIONAL_HINT), SettingKind.Toggle(SoundFix.hrtfEnabled) {
            SoundFix.hrtfEnabled = it
            reloadSounds()
        })

    private fun reloadSounds() {
        val mc = Minecraft.getInstance()
        mc.soundManager.reload(mc.resourceManager)
        mc.options.save()
    }

    private fun subtitlesRow(): SettingRow {
        val hud = SubtitlesHud.getInstance()
        return SettingRow(SUBTITLES_KEY, SettingsLabels.text(SUBTITLES_LABEL), null, SettingKind.Toggle(hud.showSubtitles) {
            hud.showSubtitles = it
            Minecraft.getInstance().options.save()
        })
    }
}
*///?}
