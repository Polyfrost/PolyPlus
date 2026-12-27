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
        title = "polyplus.config.pause.pauseScreenStyle",
        description = "polyplus.config.pause.pauseScreenStyle.description",
        options = ["polyplus.config.option.full", "polyplus.config.option.spotlight", "polyplus.config.option.compact", "polyplus.config.option.classic", "polyplus.config.option.vanilla"],
        subcategory = "polyplus.config.subcategory.style",
    )
    var pauseScreenStyle: PauseScreenStyle = PauseScreenStyle.STEP_BACK_FLAT

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.pause.focusLossPauseStyle",
        description = "polyplus.config.pause.focusLossPauseStyle.description",
        options = ["polyplus.config.option.sameAsAbove", "polyplus.config.option.full", "polyplus.config.option.spotlight", "polyplus.config.option.compact", "polyplus.config.option.classic", "polyplus.config.option.vanilla"],
        subcategory = "polyplus.config.subcategory.style",
    )
    var focusLossPauseStyle: FocusPauseStyle = FocusPauseStyle.SAME

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.spotlightCameraPan",
        description = "polyplus.config.pause.spotlightCameraPan.description",
        subcategory = "polyplus.config.subcategory.style",
    )
    var spotlightCameraPan = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.flatPausePlayerPreview",
        description = "polyplus.config.pause.flatPausePlayerPreview.description",
        subcategory = "polyplus.config.subcategory.style",
    )
    var flatPausePlayerPreview = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.vanillaPausePlayerPanel",
        description = "polyplus.config.pause.vanillaPausePlayerPanel.description",
        subcategory = "polyplus.config.subcategory.style",
    )
    var vanillaPausePlayerPanel = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.compactPauseMenuPanel",
        description = "polyplus.config.pause.compactPauseMenuPanel.description",
        subcategory = "polyplus.config.subcategory.style",
    )
    var compactPauseMenuPanel = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.pauseVignette",
        description = "polyplus.config.pause.pauseVignette.description",
        subcategory = "polyplus.config.subcategory.style",
    )
    var pauseVignette = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.classicOpenAnimation",
        description = "polyplus.config.pause.classicOpenAnimation.description",
        subcategory = "polyplus.config.subcategory.style",
    )
    var classicOpenAnimation = true

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.pause.classicWidgetCorner",
        description = "polyplus.config.pause.classicWidgetCorner.description",
        options = ["polyplus.config.option.topRight", "polyplus.config.option.bottomLeft"],
        subcategory = "polyplus.config.subcategory.style",
    )
    var classicWidgetCorner: PauseWidgetCorner = PauseWidgetCorner.BOTTOM_LEFT

    @JvmStatic
    @Dropdown(
        title = "polyplus.config.pause.compactWidgetCorner",
        description = "polyplus.config.pause.compactWidgetCorner.description",
        options = ["polyplus.config.option.topRight", "polyplus.config.option.bottomLeft"],
        subcategory = "polyplus.config.subcategory.style",
    )
    var compactWidgetCorner: PauseWidgetCorner = PauseWidgetCorner.TOP_RIGHT

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.replacePauseLanButton",
        description = "polyplus.config.pause.replacePauseLanButton.description",
        subcategory = "polyplus.config.subcategory.menu",
    )
    var replacePauseLanButton = true

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.pauseMediaInMenu",
        description = "polyplus.config.pause.pauseMediaInMenu.description",
        subcategory = "polyplus.config.subcategory.menu",
    )
    var pauseMediaInMenu = false

    @JvmStatic
    @Switch(
        title = "polyplus.config.pause.cursorOnQuit",
        description = "polyplus.config.pause.cursorOnQuit.description",
        subcategory = "polyplus.config.subcategory.menu",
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
