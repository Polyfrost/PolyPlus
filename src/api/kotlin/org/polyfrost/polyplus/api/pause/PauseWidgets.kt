package org.polyfrost.polyplus.api.pause

import org.jetbrains.annotations.ApiStatus
import java.util.Optional
import java.util.ServiceLoader

/**
 * Adds widgets from other mods to PolyPlus's pause menu.
 *
 * A registered widget is offered in the menu's widget settings and only shows up once the player has added it there.
 * PolyPlus remembers that by the widget's ID, also while the widget isn't registered.
 *
 * It works from any client entrypoint on, even if PolyPlus's own hasn't run yet, and from any thread. The exception is
 * [isAdded], which needs the player's settings: before PolyPlus has loaded them, it answers for the default ones.
 */
@ApiStatus.Experimental
public object PauseWidgets {
    /**
     * The version of the installed API, which goes up whenever something is added.
     */
    // a const would be inlined into callers, which have to read the installed API version
    @Suppress("MayBeConstant")
    @JvmField
    public val API_VERSION: Int = 1

    // not set by the entrypoint, because other mods' entrypoints can run first
    private val implementation: PauseImplementation =
        ServiceLoader.load(PauseImplementation::class.java, PauseWidgets::class.java.classLoader).first()

    /**
     * Makes [widget] available to the player. Its [id][PauseWidget.id], [title][PauseWidget.title],
     * [icon][PauseWidget.icon], and [supportsPanel][PauseWidget.supportsPanel] are read once, here.
     *
     * @return false if the ID is not a lowercase `namespace:path`, belongs to a built-in widget, or is already
     * registered. The log says why in most cases.
     */
    @JvmStatic
    public fun register(widget: PauseWidget): Boolean = implementation.register(widget)

    /**
     * Takes back [register]. If the player had added the widget, it returns to its place when it's registered again.
     *
     * @return whether there was such a widget. Built-in ones can't be unregistered.
     */
    @JvmStatic
    public fun unregister(id: String): Boolean = implementation.unregister(id)

    /**
     * The widget that was registered with this ID. Empty for built-in ones.
     */
    @JvmStatic
    public fun get(id: String): Optional<PauseWidget> = Optional.ofNullable(implementation.get(id))

    /**
     * All registered widgets in the order they were registered, without the built-in ones.
     */
    @JvmStatic
    public fun all(): List<PauseWidget> = implementation.all()

    /**
     * Whether the ID belongs to one of PolyPlus's own widgets, such as `polyplus:media`.
     */
    @JvmStatic
    public fun isBuiltIn(id: String): Boolean = implementation.isBuiltIn(id)

    /**
     * Whether the player has added the widget to the pause menu, built-in ones included. This says nothing about whether
     * it's registered or [available][PauseWidget.isAvailable].
     */
    @JvmStatic
    public fun isAdded(id: String): Boolean = implementation.isAdded(id)
}
