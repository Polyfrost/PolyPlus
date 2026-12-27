package org.polyfrost.polyplus.api.pause

import androidx.compose.runtime.Composable
import net.minecraft.client.gui.screens.Screen
import org.jetbrains.annotations.ApiStatus
import java.util.function.Function

/**
 * A widget for the column of cards in PolyPlus's pause menu. Register it with [PauseWidgets.register].
 *
 * The composable functions are called on the render thread. A widget that throws while it's drawn is hidden until the
 * menu is opened again, and after three times until the game restarts.
 */
@ApiStatus.Experimental
public interface PauseWidget {
    /**
     * A unique lowercase `namespace:path`, with your mod ID as the namespace. The player's settings refer to the widget by
     * it, so keep it the same between versions.
     */
    public val id: String

    /**
     * The name in the widget settings. If it's blank, the ID is shown.
     */
    public val title: String

    /**
     * The resource path of an SVG icon for the widget settings, or an empty string for none. It's drawn in the color of
     * the text.
     */
    public val icon: String

    /**
     * Whether the widget has something to show right now. While it's false, the widget is left out of the menu and its
     * settings.
     *
     * The menu asks when it opens and every two seconds while it's open. The widget settings only ask when they open or
     * the list of widgets changes. Don't rely on being on the render thread here.
     */
    public fun isAvailable(): Boolean = true

    /**
     * The content of the widget in the bar that older versions of PolyPlus had. Now it's only drawn by the default
     * [Card].
     */
    @Deprecated("The pause menu no longer shows a widget bar. Implement Card instead.")
    @Composable
    public fun Bar(context: PauseWidgetContext)

    /**
     * The content of the widget. PolyPlus draws the background and padding around it, and gives it the width of the
     * column. The card is at least 52 dp high and grows with its content.
     */
    @Composable
    public fun Card(context: PauseWidgetContext) {
        // Card falls back to the deprecated Bar so widgets that only implement Bar keep working
        @Suppress("DEPRECATION")
        Bar(context)
    }

    /**
     * Whether the widget is drawn with [Panel] instead of [Card], in a card that is at least 124 dp high.
     */
    public val supportsPanel: Boolean get() = false

    /**
     * The content of the widget if [supportsPanel] is true.
     */
    @Deprecated("Pause widgets now live in one column. Panel still renders as a large card there.")
    @Composable
    public fun Panel(context: PauseWidgetContext) {
        Card(context)
    }
}

/**
 * What a [PauseWidget] can do with the pause menu it's drawn in. Use it only on the render thread.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface PauseWidgetContext {
    /**
     * The open pause menu, for example as the parent of another screen.
     */
    public val pauseScreen: Screen

    /**
     * Whether the player wants fewer animations. Leave out movement that isn't needed if so.
     */
    public val reducedMotion: Boolean

    /**
     * Opens the screen that [factory] returns. It's called right away and gets the pause menu, so that the new screen can
     * go back to it. Null closes the pause menu.
     *
     * An exception from [factory] is logged, and the pause menu stays open.
     */
    public fun openScreen(factory: Function<Screen, Screen?>)

    /**
     * Goes back to the game. Does nothing if another screen has been opened in the meantime.
     */
    public fun closePauseScreen()
}
