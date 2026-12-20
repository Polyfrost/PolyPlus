package org.polyfrost.polyplus.client.gui

//? if > 1.8.9 {
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.backend.PolyCanvas
import org.polyfrost.compose.minecraft.canvas.InlinePolyCanvas
import net.fabricmc.fabric.api.event.Event
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import org.polyfrost.polyplus.client.PolyPlusBadge
import org.polyfrost.polyplus.client.PolyPlusMainMenuConfig
import org.polyfrost.polyplus.mixin.client.access.ScreenAccessor
import java.util.WeakHashMap
//?} else
//import net.minecraft.client.gui.widget.ButtonWidget

object VanillaMenuButton {
    private const val SIZE = 20
    private const val MARGIN = 4

    //? if > 1.8.9 {
    private val LATE_PHASE: Identifier = Identifier.fromNamespaceAndPath("polyplus", "late_screen_widgets")
    private const val GAP = 2
    private const val ICON = 12
    private const val BADGE_RADIUS = 2.5f
    private val BADGE_COLOR = Color(0xFFE5484D)
    private val added = WeakHashMap<Screen, Button>()

    fun register() {
        ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE)
        ScreenEvents.AFTER_INIT.register(LATE_PHASE) { _, screen, _, _ ->
            val vanillaTitle = screen is TitleScreen && !MainMenuReplacement.replacesTitleScreen()
            if (vanillaTitle || MainMenuReplacement.isMenu(screen)) MenuIntegrations.onMenuInit(screen)
            // AFTER_INIT also fires on resize, and OptionsScreen only re-lays out its widgets there instead of rebuilding them
            added[screen]?.takeIf { it in screen.children() }?.let {
                it.x = screen.width - SIZE - MARGIN
                return@register
            }
            val button = when {
                screen is OptionsScreen -> optionsButton(screen.width)
                vanillaTitle -> lobbyButton(screen.width)
                else -> return@register
            }
            (screen as ScreenAccessor).polyplusAddRenderableWidget(button)
            added[screen] = button
            if (vanillaTitle) addMenuIntegrations(screen, button.x)
        }
    }

    private fun addMenuIntegrations(screen: Screen, right: Int) {
        if (PolyPlusMainMenuConfig.hideMainMenuModButtons) return
        val placed = MenuIntegrations.buttons().mapIndexed { index, entry ->
            val button = Button.builder(Component.empty()) { entry.onClick(screen) }
                .tooltip(Tooltip.create(Component.literal(entry.tooltip)))
                .bounds(right - (index + 1) * (SIZE + GAP), MARGIN, SIZE, SIZE)
                .build()
            (screen as ScreenAccessor).polyplusAddRenderableWidget(button)
            entry to button
        }
        if (placed.isEmpty()) return
        //? if >= 26.4 {
        ScreenEvents.afterExtract(screen).register { _, ctx -> InlinePolyCanvas.draw(ctx) { drawIcons(it, screen, placed) } }
        //?} elif >= 26.1 {
        /*ScreenEvents.afterExtract(screen).register { _, ctx, _, _, _ -> InlinePolyCanvas.draw(ctx) { drawIcons(it, screen, placed) } }
        *///?} else {
        /*ScreenEvents.afterRender(screen).register { _, ctx, _, _, _ -> InlinePolyCanvas.draw(ctx) { drawIcons(it, screen, placed) } }
        *///?}
    }

    private val drawScope by lazy { CanvasDrawScope() }
    private val white by lazy { ColorFilter.tint(Color.White) }

    private fun drawIcons(canvas: PolyCanvas, screen: Screen, placed: List<Pair<ModIntegrationButton, Button>>) {
        if (screen.width <= 0) return
        val window = Minecraft.getInstance().window
        val scale = window.width / screen.width.toFloat()
        drawScope.draw(Density(1f), LayoutDirection.Ltr, canvas, Size(window.width.toFloat(), window.height.toFloat())) {
            for ((entry, button) in placed) {
                val painter = entry.painter ?: continue
                val inset = (SIZE - ICON) / 2f
                translate((button.x + inset) * scale, (button.y + inset) * scale) {
                    with(painter) { draw(Size(ICON * scale, ICON * scale), colorFilter = white) }
                }
                if (entry.badge() > 0) {
                    drawCircle(BADGE_COLOR, BADGE_RADIUS * scale, Offset((button.x + SIZE - 1) * scale, (button.y + 1) * scale))
                }
            }
        }
    }

    private fun optionsButton(screenWidth: Int): Button =
        Button.builder(PolyPlusBadge.badgeIcon) { PolyPlusOneConfigIntegration.openOneClientSettings() }
            .tooltip(Tooltip.create(Component.translatableWithFallback("polyplus.options.oneclient", "OneClient settings")))
            .bounds(screenWidth - SIZE - MARGIN, MARGIN, SIZE, SIZE)
            .build()

    private fun lobbyButton(screenWidth: Int): Button {
        val unavailable = MainMenuReplacement.lobbyUnavailable()
        val tooltip = if (unavailable) {
            Component.translatable("polyplus.mainmenu.oneClientUnavailable")
        } else {
            Component.translatable("polyplus.mainmenu.switchToOneClient")
        }
        return Button.builder(PolyPlusBadge.badgeIcon) { MainMenuReplacement.switchToLobby() }
            .tooltip(Tooltip.create(tooltip))
            .bounds(screenWidth - SIZE - MARGIN, MARGIN, SIZE, SIZE)
            .build()
            .also { it.active = !unavailable }
    }
    //?} else {
    /*const val LEGACY_BUTTON_ID = 0x504C5553

    fun register() {}

    @JvmStatic
    fun legacyButtons(screenWidth: Int): List<ButtonWidget> =
        if (MainMenuReplacement.replacesTitleScreen()) emptyList()
        else listOf(ButtonWidget(LEGACY_BUTTON_ID, screenWidth - SIZE - MARGIN, MARGIN, SIZE, SIZE, "OC").also { it.active = !MainMenuReplacement.lobbyUnavailable() })

    @JvmStatic
    fun onLegacyButton(id: Int): Boolean {
        if (id != LEGACY_BUTTON_ID) return false
        MainMenuReplacement.switchToLobby()
        return true
    }

    const val LEGACY_OPTIONS_BUTTON_ID = 0x504C5554

    @JvmStatic
    fun legacyOptionsButton(screenWidth: Int): ButtonWidget =
        ButtonWidget(LEGACY_OPTIONS_BUTTON_ID, screenWidth - SIZE - MARGIN, MARGIN, SIZE, SIZE, "OC")

    @JvmStatic
    fun onLegacyOptionsButton(id: Int): Boolean {
        if (id != LEGACY_OPTIONS_BUTTON_ID) return false
        PolyPlusOneConfigIntegration.openOneClientSettings()
        return true
    }
    *///?}
}
