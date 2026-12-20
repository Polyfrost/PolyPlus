package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.mixin.client.apollo.ApolloTitleAccessor
import org.polyfrost.polyplus.server.apollo.Title

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
//?} else {
/*import net.minecraft.client.Minecraft
*///?}

/**
 * Apollo titles go through the vanilla title display, so they look like any server title and VanillaHUD's title
 * element still applies. Apollo's scale and interpolation have no vanilla equivalent and are ignored.
 */
object ApolloTitles {
    private const val MAX_TICKS = 20 * 60 * 60

    @Volatile
    @JvmStatic
    var clearOnServerSwitch = false

    /**
     * Vanilla's fade in, stay and fade out ticks for [message]. Both lines share one vanilla timer, so a short line
     * stays for the [otherTicks] the other line still has, 0 when none shows.
     */
    fun times(message: Title.Display, otherTicks: Int): Triple<Int, Int, Int> {
        val vanilla = message.fadeInMs == 0L && message.displayMs == 0L && message.fadeOutMs == 0L
        val fadeIn = if (vanilla) 10 else ticks(message.fadeInMs)
        val stay = if (vanilla) 70 else ticks(message.displayMs)
        val fadeOut = if (vanilla) 20 else ticks(message.fadeOutMs)
        return Triple(fadeIn, maxOf(stay, otherTicks - fadeIn - fadeOut), fadeOut)
    }

    private fun times(message: Title.Display, shown: ApolloTitleAccessor): Triple<Int, Int, Int> {
        val other = if (message.subtitle) shown.`polyplus$title`() else shown.`polyplus$subtitle`()
        //? if > 1.8.9 {
        val visible = other != null && other.string.isNotEmpty()
        //?} else {
        /*val visible = !other.isNullOrEmpty()
        *///?}
        return times(message, if (visible) shown.`polyplus$titleTime`() else 0)
    }

    fun ticks(ms: Long): Int = (ms / 50).coerceIn(0, MAX_TICKS.toLong()).toInt()

    fun show(message: Title.Display) {
        //? if > 1.8.9 {
        val target = target() ?: return
        val text = ApolloOverlayRenderer.parse(message.textJson)
        val (fadeIn, stay, fadeOut) = times(message, target as ApolloTitleAccessor)
        target.setTimes(fadeIn, stay, fadeOut)
        if (message.subtitle) {
            target.setSubtitle(text)
            // vanilla only draws a subtitle under a title, so keep (or start) one
            target.setTitle((target as ApolloTitleAccessor).`polyplus$title`() ?: Component.empty())
        } else {
            target.setTitle(text)
        }
        //?} else {
        /*val gui = Minecraft.getInstance().gui ?: return
        val text = ApolloOverlayRenderer.parse(message.textJson)
        // 1.8.9's setTitles takes one thing at a time: times, a title or a subtitle
        val (fadeIn, stay, fadeOut) = times(message, gui as ApolloTitleAccessor)
        gui.setTitles(null, null, fadeIn, stay, fadeOut)
        if (message.subtitle) {
            gui.setTitles(null, text, -1, -1, -1)
            // vanilla only draws a subtitle under a title, so keep (or start) one
            gui.setTitles((gui as ApolloTitleAccessor).`polyplus$title`() ?: "", null, -1, -1, -1)
        } else {
            gui.setTitles(text, null, -1, -1, -1)
        }
        *///?}
    }

    fun clear() {
        //? if > 1.8.9 {
        val target = target() ?: return
        //? if >= 1.21.11 {
        target.clearTitles()
        //?} else {
        /*target.clear()
        *///?}
        //?} else {
        /*Minecraft.getInstance().gui?.setTitles(null, null, -1, -1, -1)
        *///?}
    }

    //? if > 1.8.9 {
    //? if >= 26.2 {
    private fun target() = Minecraft.getInstance().gui?.hud
    //?} else {
    /*private fun target() = Minecraft.getInstance().gui
    *///?}
    //?}
}
