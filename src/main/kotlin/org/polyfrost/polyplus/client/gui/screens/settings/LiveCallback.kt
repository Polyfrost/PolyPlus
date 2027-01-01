package org.polyfrost.polyplus.client.gui.screens.settings

/**
 * A callback of a row that stays on screen while mods may replace the option behind it.
 * After [follow], calls go to the callback of the newer row that looks the same.
 */
internal class LiveCallback<T>(private val run: (T) -> Unit) : (T) -> Unit {
    private var newer: LiveCallback<T>? = null

    fun follow(callback: LiveCallback<T>) {
        if (callback !== this) newer = callback
    }

    override fun invoke(value: T) {
        var newest = this
        while (true) newest = newest.newer ?: break
        newest.run(value)
    }
}
