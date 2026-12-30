package org.polyfrost.polyplus.client

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.pausescreen.FocusPauseStyle
import org.polyfrost.polyplus.client.gui.pausescreen.PauseScreenStyle
import org.polyfrost.polyplus.client.gui.pausescreen.PauseWidgetCorner
import org.polyfrost.polyplus.client.gui.widgets.WidgetMigration
import org.polyfrost.polyplus.client.media.SystemMedia

object PolyPlusPauseConfig : Config(
    "${PolyPlusConstants.ID}-pause.json",
    "Pause Screen (OneClient)",
    Category.OTHER,
) {
    @Transient
    private val LOGGER = LogManager.getLogger()

    @JvmStatic @Include
    var migratedFromSplitConfigs = false

    @JvmStatic @Include
    var pauseWidgets = ""

    @JvmStatic @Include
    var pauseWidgetPanels = ""

    @JvmStatic @Include
    var pauseWidgetOrder = ""

    @JvmStatic
    @Dropdown(
        title = "Pause Screen Style",
        description = "Picks how the pause screen looks.",
        options = ["Full", "Spotlight", "Compact", "Classic", "Vanilla"],
        subcategory = "Style",
    )
    var pauseScreenStyle: PauseScreenStyle = PauseScreenStyle.STEP_BACK_FLAT

    @JvmStatic
    @Dropdown(
        title = "Style When Unfocused",
        description = "Picks how the pause screen looks when the game pauses because you clicked out of the window.",
        options = ["Same as above", "Full", "Spotlight", "Compact", "Classic", "Vanilla"],
        subcategory = "Style",
    )
    var focusLossPauseStyle: FocusPauseStyle = FocusPauseStyle.SAME

    @JvmStatic
    @Switch(
        title = "Always pan camera",
        description = "Moves the camera to your player when you pause, even with reduced motion on.",
        subcategory = "Style",
    )
    var spotlightCameraPan = false

    @JvmStatic
    @Switch(
        title = "Player preview",
        description = "Shows your player beside the menu. In Spotlight, it only shows when the camera can't move to you.",
        subcategory = "Style",
    )
    var flatPausePlayerPreview = false

    @JvmStatic
    @Switch(
        title = "Player preview",
        description = "Shows your player with Social and Wardrobe beside the menu.",
        subcategory = "Style",
    )
    var vanillaPausePlayerPanel = false

    @JvmStatic
    @Switch(
        title = "Compact buttons",
        description = "Puts the buttons in rows under the menu instead.",
        subcategory = "Style",
    )
    var compactPauseMenuPanel = false

    @JvmStatic
    @Switch(
        title = "Vignette",
        description = "Darkens the top and bottom edges behind the menu.",
        subcategory = "Style",
    )
    var pauseVignette = true

    @JvmStatic
    @Switch(
        title = "Open animation",
        description = "Fades and slides the menu in when you pause.",
        subcategory = "Style",
    )
    var classicOpenAnimation = true

    @JvmStatic
    @Dropdown(
        title = "Widget position",
        description = "Where the widgets sit on the Classic pause screen.",
        options = ["Top right", "Bottom left"],
        subcategory = "Style",
    )
    var classicWidgetCorner: PauseWidgetCorner = PauseWidgetCorner.BOTTOM_LEFT

    @JvmStatic
    @Dropdown(
        title = "Widget position",
        description = "Where the widgets sit on the Compact pause screen.",
        options = ["Top right", "Bottom left"],
        subcategory = "Style",
    )
    var compactWidgetCorner: PauseWidgetCorner = PauseWidgetCorner.TOP_RIGHT

    @JvmStatic
    @Switch(
        title = "Host World button",
        description = "Swaps Open to LAN for Host World.",
        subcategory = "Menu",
    )
    var replacePauseLanButton = true

    @JvmStatic
    @Switch(
        title = "Pause media",
        description = "Pauses music or videos on your computer while the pause menu is open, and plays them again when you go back to the game.",
        subcategory = "Menu",
    )
    var pauseMediaInMenu = false

    @JvmStatic
    @Switch(
        title = "Cursor on Disconnect",
        description = "Puts the cursor on Disconnect (or Save and Quit) when you pause.",
        subcategory = "Menu",
    )
    var cursorOnQuit = false

    @JvmStatic @Include
    var pauseRecordingWidget = true

    @JvmStatic @Include
    var pausePerformanceWidget = true

    @JvmStatic @Include
    var pauseSceneWidget = true

    @JvmStatic @Include
    var widgetsMigrated = false

    init {
        preload()
        migrateFromSplitConfigs()
        migrateWidgets()
        hideIf("spotlightCameraPan") { pauseScreenStyle != PauseScreenStyle.STEP_BACK }
        hideIf("flatPausePlayerPreview") { !isStepBack(pauseScreenStyle) && !isStepBack(focusLossPauseStyle.style ?: pauseScreenStyle) }
        hideIf("vanillaPausePlayerPanel") { pauseScreenStyle != PauseScreenStyle.VANILLA }
        hideIf("compactPauseMenuPanel") { pauseScreenStyle != PauseScreenStyle.VANILLA }
        addDependency("compactPauseMenuPanel", "vanillaPausePlayerPanel", true)
        hideIf("pauseVignette") { !isStepBack(pauseScreenStyle) && !isStepBack(focusLossPauseStyle.style ?: pauseScreenStyle) }
        hideIf("classicOpenAnimation") { !uses(PauseScreenStyle.CLASSIC) }
        hideIf("classicWidgetCorner") { !uses(PauseScreenStyle.CLASSIC) }
        hideIf("compactWidgetCorner") { !uses(PauseScreenStyle.COMPACT) }
        hideIf("pauseMediaInMenu") { !SystemMedia.supported() }
    }

    private fun uses(style: PauseScreenStyle): Boolean = pauseScreenStyle == style || focusLossPauseStyle.style == style

    private fun isStepBack(style: PauseScreenStyle): Boolean = style == PauseScreenStyle.STEP_BACK || style == PauseScreenStyle.STEP_BACK_FLAT

    private fun migrateFromSplitConfigs() {
        if (migratedFromSplitConfigs) return
        loadPolyPlusOptions("${PolyPlusConstants.ID}.json", "pause screen", LOGGER, ::loadFrom)
        loadPolyPlusOptions("${PolyPlusConstants.ID}-mainmenu.json", "pause screen", LOGGER, ::loadFrom)
        migratedFromSplitConfigs = true
        save()
    }

    private fun migrateWidgets() {
        if (widgetsMigrated) return
        pauseWidgets = WidgetMigration.pause(pauseWidgets, pauseWidgetPanels, pauseRecordingWidget, pausePerformanceWidget, pauseSceneWidget)
        widgetsMigrated = true
        save()
    }
}
