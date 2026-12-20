package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.Screen
//?} else {
/*import net.minecraft.client.gui.screens.Screen
*///?}
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigDestination
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPages
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsMemory

@OptIn(ExperimentalOneConfigUiApi::class)
object SoundTweaksCompat {
    private const val CONFIG_ID = "soundtweaks.json"

    const val BUTTON_KEY = "polyplus.soundTweaks"
    const val ROW_KEY = "polyplus.soundTweaks.row"
    const val TOOLTIP_KEY = "polyplus.soundTweaks.tooltip"

    @JvmStatic
    fun available(): Boolean = Mods.soundTweaks

    @JvmStatic
    fun openFrom(host: Screen?) = SettingsMemory.openReturningTo(host, ::open)

    internal fun openFromSettings(host: Screen?) = SettingsMemory.returnOnClose(host, ::open)

    private fun open() = OneConfigUI.open(OneConfigDestination.ModConfig(OneConfigPages.modConfig(CONFIG_ID)))
}
