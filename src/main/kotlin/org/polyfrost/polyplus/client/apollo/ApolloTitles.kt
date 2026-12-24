package org.polyfrost.polyplus.client.apollo

import net.minecraft.client.Minecraft
//? if > 1.8.9
import net.minecraft.network.chat.Component
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.mixin.client.apollo.ApolloTitleAccessor
import org.polyfrost.polyplus.server.apollo.Title

/**
 * Apollo titles go through the vanilla title display, so they look like any server title and VanillaHUD's title
 * element still applies. Like Lunar Client, one scale multiplies vanilla's title and subtitle size and steps toward the
 * interpolation scale by the interpolation rate every tick; MixinApolloTitleScale applies it.
 */
object ApolloTitles {
    @Volatile private var scale = 1f
    @Volatile private var interpolationScale = 0f
    @Volatile private var rate = 0f

    @Volatile
    @JvmStatic
    var clearOnServerSwitch = false

    /** Vanilla's fade in, stay and fade out ticks for [message]; all zero shows nothing, as on Lunar Client. */
    fun times(message: Title.Display): Triple<Int, Int, Int> = Triple(ticks(message.fadeInMs), ticks(message.displayMs), ticks(message.fadeOutMs))

    /** One tick of Lunar Client's title scale animation, which only runs from a scale between 0 and 1. */
    fun step(scale: Float, target: Float, rate: Float): Float {
        if (target == 0f || rate == 0f || scale > 1f || scale < 0f) return scale
        return if (target > scale) minOf(target, scale + rate) else maxOf(target, scale - rate)
    }

    /** The factor for vanilla's title and subtitle scale. */
    @JvmStatic
    fun scale(): Float = scale

    fun tick() {
        if (scale == 1f && interpolationScale == 0f && rate == 0f) return
        //? if > 1.8.9 {
        val shown = target() as? ApolloTitleAccessor
        val empty = shown == null || (shown.`polyplus$title`() == null && shown.`polyplus$subtitle`() == null)
        //?} else {
        /*val shown = Minecraft.getInstance().gui as? ApolloTitleAccessor
        val empty = shown == null || (shown.`polyplus$title`().isNullOrEmpty() && shown.`polyplus$subtitle`().isNullOrEmpty())
        *///?}
        if (empty) {
            scale = 1f
            interpolationScale = 0f
            rate = 0f
        }
        scale = step(scale, interpolationScale, rate)
    }

    private fun ticks(ms: Long): Int = (ms / 50).toInt()

    fun show(message: Title.Display) {
        if (!PolyPlusConfig.apolloEnabled) return
        val subtitle = message.subtitle ?: return
        val (fadeIn, stay, fadeOut) = times(message)
        //? if > 1.8.9 {
        val target = target() ?: return
        val text = ApolloOverlayRenderer.parse(message.textJson)
        target.setTimes(fadeIn, stay, fadeOut)
        if (subtitle) target.setSubtitle(text) else target.setTitle(text)
        // vanilla only starts the timer for a title and draws nothing without one, so a subtitle alone needs both
        if (subtitle) {
            val shown = target as ApolloTitleAccessor
            if (shown.`polyplus$title`() == null) target.setTitle(Component.empty()) else shown.`polyplus$setTitleTime`(fadeIn + stay + fadeOut)
        }
        //?} else {
        /*val gui = Minecraft.getInstance().gui ?: return
        val text = ApolloOverlayRenderer.parse(message.textJson)
        gui.setTitles(null, null, fadeIn, stay, fadeOut)
        if (subtitle) gui.setTitles(null, text, -1, -1, -1) else gui.setTitles(text, null, -1, -1, -1)
        if (subtitle) (gui as ApolloTitleAccessor).`polyplus$setTitleTime`(fadeIn + stay + fadeOut)
        *///?}
        scale = message.scale
        interpolationScale = message.interpolationScale
        rate = message.interpolationRate
    }

    fun clear() {
        scale = 1f
        interpolationScale = 0f
        rate = 0f
        //? if > 1.8.9 {
        val target = target() ?: return
        //? if >= 1.21.11 {
        target.clearTitles()
        //?} else {
        /*target.clear()
        *///?}
        target.resetTitleTimes()
        //?} else {
        /*val gui = Minecraft.getInstance().gui ?: return
        gui.setTitles(null, null, -1, -1, -1)
        gui.resetTitleTimes()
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
