package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.features.LagSpikes

class LagSpikesTest {
    private fun frame(className: String, method: String = "run") = StackTraceElement(className, method, null, 1)

    private val mods = mapOf("net.minecraft" to "minecraft", "me.jellysquid" to "sodium", "org.polyfrost" to "polyplus")
    private val modOf = { f: StackTraceElement ->
        LagSpikes.mixinMod(f.methodName) ?: mods.entries.firstOrNull { f.className.startsWith(it.key) }?.value ?: "unknown"
    }

    @Test
    fun `blames the first mod frame below vanilla and lwjgl`() {
        val stack = arrayOf(
            frame("org.lwjgl.opengl.GL11C", "nglDrawElements"),
            frame("net.minecraft.client.renderer.LevelRenderer"),
            frame("me.jellysquid.mods.sodium.Renderer"),
            frame("net.minecraft.client.Minecraft"),
        )
        assertEquals("sodium", LagSpikes.culprit(stack, modOf)?.second)
    }

    @Test
    fun `mixin handlers count for the mod that injected them`() {
        val stack = arrayOf(
            frame("java.util.HashMap", "get"),
            frame("net.minecraft.client.Minecraft", "handler\$zza000\$polyplus\$onTick"),
            frame("net.minecraft.client.Minecraft"),
        )
        assertEquals("polyplus", LagSpikes.culprit(stack, modOf)?.second)
        assertNull(LagSpikes.mixinMod("lambda\$render\$0"))
        assertNull(LagSpikes.mixinMod("mixinextras\$bridge\$render\$41"))
    }

    // Shapes from MixinExtras 0.5.3 (bundled with Fabric Loader 0.18.5): the handler calls an
    // Operation lambda, which calls the synthetic bridge, which runs the wrapped code.
    @Test
    fun `wrapper handlers forwarding to the original are not blamed`() {
        val tab = "net.minecraft.client.gui.components.PlayerTabOverlay"
        val modern = arrayOf(
            frame("net.minecraft.client.gui.Font", "drawInBatch"),
            frame(tab, "mixinextras\$bridge\$render\$41"),
            frame(tab, "wrapMethod\$zza000\$polyplus\$drawBadges"),
            frame(tab, "render"),
            frame("me.jellysquid.mods.sodium.Renderer"),
        )
        assertEquals("sodium", LagSpikes.culprit(modern, modOf)?.second)

        // Java 8 keeps the lambda proxy frame between the bridge and the handler
        val legacy = arrayOf(
            frame("net.minecraft.client.gui.Font", "drawInBatch"),
            frame(tab, "mixinextras\$bridge\$drawWithShadow\$40"),
            frame("$tab\$\$Lambda\$2/1027727301", "call"),
            frame(tab, "wrapOperation\$zza000\$polyplus\$tabBadge"),
            frame(tab, "render"),
        )
        assertEquals("minecraft", LagSpikes.culprit(legacy, modOf)?.second)
        assertEquals("drawInBatch", LagSpikes.culprit(legacy, modOf)?.first?.methodName)
    }

    @Test
    fun `wrapper handlers doing their own work are blamed`() {
        val tab = "net.minecraft.client.gui.components.PlayerTabOverlay"
        val stack = arrayOf(
            frame("org.polyfrost.polyplus.client.PolyPlusBadge", "blitTab"),
            frame(tab, "wrapMethod\$zza000\$polyplus\$drawBadges"),
            frame(tab, "render"),
        )
        assertEquals("polyplus", LagSpikes.culprit(stack, modOf)?.second)
        val handlerOnTop = arrayOf(frame(tab, "wrapMethod\$zza000\$polyplus\$drawBadges"), frame(tab, "render"))
        assertEquals("polyplus", LagSpikes.culprit(handlerOnTop, modOf)?.second)
    }

    @Test
    fun `pure vanilla stacks fall back to the top vanilla frame`() {
        val stack = arrayOf(frame("java.lang.Object", "wait"), frame("net.minecraft.A", "top"), frame("net.minecraft.B"))
        val culprit = LagSpikes.culprit(stack, modOf)
        assertEquals("minecraft", culprit?.second)
        assertEquals("top", culprit?.first?.methodName)
    }

    @Test
    fun `unmapped library frames do not hide the mod calling them`() {
        val stack = arrayOf(
            frame("it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap", "get"),
            frame("me.jellysquid.mods.sodium.Renderer"),
            frame("net.minecraft.client.Minecraft"),
        )
        assertEquals("sodium", LagSpikes.culprit(stack, modOf)?.second)
    }

    @Test
    fun `multi-second freezes count but minimized gaps do not`() {
        val now = System.nanoTime()
        try {
            LagSpikes.clear()
            LagSpikes.frameEnded(now, 31_000_000_000L)
            assertNull(LagSpikes.drain())
            LagSpikes.frameEnded(now, 5_000_000_000L)
            val report = LagSpikes.drain()
            assertEquals(1, report?.slowFrames)
            assertEquals(5_000L, report?.worstMs)
        } finally {
            LagSpikes.pause()
            LagSpikes.clear()
        }
    }
}
