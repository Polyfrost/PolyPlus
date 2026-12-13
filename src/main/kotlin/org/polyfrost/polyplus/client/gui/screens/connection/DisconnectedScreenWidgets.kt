package org.polyfrost.polyplus.client.gui.screens.connection

//? if > 1.8.9 {
import net.minecraft.client.gui.components.AbstractWidget

/** Widgets the vanilla disconnect screen built itself, before other mods' init hooks ran. */
interface DisconnectedScreenWidgets {
    fun polyplusBaseWidgets(): Set<AbstractWidget>
}
//?}
