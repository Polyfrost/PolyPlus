package org.polyfrost.polyplus.client.gui.widgets

import org.polyfrost.polyplus.api.pause.PauseImplementation
import org.polyfrost.polyplus.api.pause.PauseWidget

internal class PauseApiImplementation : PauseImplementation {
    override fun register(widget: PauseWidget): Boolean = ShellWidgetRegistry.registerLegacy(widget)

    override fun unregister(id: String): Boolean {
        if (ShellWidgetRegistry.isBuiltIn(id)) return false
        if (ShellWidgetRegistry.find(id) !is LegacyPauseShellWidget) return false
        return ShellWidgetRegistry.unregister(id)
    }

    override fun get(id: String): PauseWidget? = (ShellWidgetRegistry.find(id) as? LegacyPauseShellWidget)?.delegate

    override fun all(): List<PauseWidget> = ShellWidgetRegistry.registered().mapNotNull { (it as? LegacyPauseShellWidget)?.delegate }

    override fun isBuiltIn(id: String): Boolean = ShellWidgetRegistry.isBuiltIn(id)

    override fun isAdded(id: String): Boolean = ShellWidgetRegistry.contains(WidgetSurface.PAUSE, id)
}
