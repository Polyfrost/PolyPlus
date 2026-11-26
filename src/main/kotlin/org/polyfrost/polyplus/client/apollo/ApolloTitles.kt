package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.Title

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
//?}

/**
 * Apollo titles go through the vanilla title display, so they look like any server title and VanillaHUD's title
 * element still applies. Apollo's scale and interpolation have no vanilla equivalent and are ignored.
 */
object ApolloTitles {
    private const val MAX_TICKS = 20 * 60 * 60

    @Volatile
    @JvmStatic
    var clearOnServerSwitch = false

    //? if > 1.8.9 {
    private var lastTitle: Component? = null
    //?}

    fun ticks(ms: Long): Int = (ms / 50).coerceIn(0, MAX_TICKS.toLong()).toInt()

    fun show(message: Title.Display) {
        //? if > 1.8.9 {
        val target = target() ?: return
        val text = ApolloOverlayRenderer.parse(message.textJson)
        if (message.fadeInMs == 0L && message.displayMs == 0L && message.fadeOutMs == 0L) {
            target.resetTitleTimes()
        } else {
            target.setTimes(ticks(message.fadeInMs), ticks(message.displayMs), ticks(message.fadeOutMs))
        }
        if (message.subtitle) {
            target.setSubtitle(text)
            // vanilla only draws a subtitle under a title, so keep (or start) one
            target.setTitle(lastTitle ?: Component.empty())
        } else {
            lastTitle = text
            target.setTitle(text)
        }
        //?}
    }

    fun clear() {
        //? if > 1.8.9 {
        lastTitle = null
        val target = target() ?: return
        //? if >= 26.1 {
        target.clearTitles()
        //?} else {
        /*target.setTimes(0, 0, 0)
        target.setTitle(Component.empty())
        *///?}
        //?}
    }

    //? if > 1.8.9 {
    //? if >= 26.2 {
    private fun target() = Minecraft.getInstance().gui?.hud
    //?} else {
    /*private fun target() = Minecraft.getInstance().gui
    *///?}
    //?}
}
