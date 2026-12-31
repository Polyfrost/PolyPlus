package org.polyfrost.polyplus.api.pause

// the mod's side of PauseWidgets, found through META-INF/services
internal interface PauseImplementation {
    fun register(widget: PauseWidget): Boolean

    fun unregister(id: String): Boolean

    fun get(id: String): PauseWidget?

    fun all(): List<PauseWidget>

    fun isBuiltIn(id: String): Boolean

    fun isAdded(id: String): Boolean
}
