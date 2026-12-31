package org.polyfrost.polyplus.client.gui.screens.settings

internal class DialogReturn<S : Any> {
    private var dialog: S? = null
    private var host: S? = null

    fun opened(dialog: S, host: S?) {
        this.dialog = dialog
        this.host = host
    }

    fun tracks(screen: S): Boolean = dialog === screen

    fun closed(dialog: S) {
        if (tracks(dialog)) clear()
    }

    fun take(): S? = host.also { clear() }

    private fun clear() {
        dialog = null
        host = null
    }
}
