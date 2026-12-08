package org.polyfrost.polyplus.client.lobby

import java.nio.ByteBuffer

interface GlassRegistry {
    fun put(key: Any, panel: LobbyGlass.Panel)

    fun putFloating(key: Any, panel: LobbyGlass.Panel)

    fun remove(key: Any)
}

object LobbyGlass : GlassRegistry {
    private const val MAX_PANELS = 12
    private const val RADIUS_ROWS = 3
    const val BLOCK_BYTES = (1 + MAX_PANELS + RADIUS_ROWS) * 4 * Float.SIZE_BYTES

    data class Panel(val centerX: Float, val centerY: Float, val halfWidth: Float, val halfHeight: Float, val radius: Float)

    private data class OnboardingPanel(val key: Any, val bounds: Panel, val amount: () -> Float)

    private val panels = LinkedHashMap<Any, Panel>()
    private val floating = LinkedHashMap<Any, Panel>()
    private val laid = LinkedHashMap<Any, Panel>()
    private var onboarding: OnboardingPanel? = null

    var pageFrost = 0f
    var chrome = 0f

    override fun put(key: Any, panel: Panel) {
        panels[key] = panel
    }

    override fun putFloating(key: Any, panel: Panel) {
        floating[key] = panel
    }

    fun shown(): List<Panel> = panels.values + floating.values

    fun layout(key: Any, panel: Panel) {
        laid[key] = panel
    }

    fun laidOut(): List<Panel> = laid.values.toList()

    override fun remove(key: Any) {
        panels.remove(key)
        floating.remove(key)
        laid.remove(key)
        if (onboarding?.key === key) onboarding = null
    }

    fun putOnboarding(key: Any, bounds: Panel, amount: () -> Float) {
        onboarding = OnboardingPanel(key, bounds, amount)
    }

    fun write(target: ByteBuffer) {
        val preview = onboarding
        val first = if (preview == null) 0 else 1
        val shown = minOf(first + floating.size + panels.size, MAX_PANELS)
        // The onboarding preview occupies the first slot so its blur can move with the panel animation.
        target.putFloat(pageFrost).putFloat(chrome).putFloat(shown.toFloat()).putFloat(preview?.amount?.invoke() ?: 1f)
        if (preview != null) target.putBounds(preview.bounds)
        var bounds = writeBounds(target, floating.values, first)
        bounds = writeBounds(target, panels.values, bounds)
        repeat(MAX_PANELS - bounds) { target.putFloat(0f).putFloat(0f).putFloat(0f).putFloat(0f) }
        if (preview != null) target.putFloat(preview.bounds.radius)
        var radii = writeRadii(target, floating.values, first)
        radii = writeRadii(target, panels.values, radii)
        repeat(RADIUS_ROWS * 4 - radii) { target.putFloat(0f) }
    }

    private fun writeBounds(target: ByteBuffer, source: Collection<Panel>, start: Int): Int {
        var written = start
        for (panel in source) {
            if (written >= MAX_PANELS) break
            target.putBounds(panel)
            written++
        }
        return written
    }

    private fun ByteBuffer.putBounds(panel: Panel) {
        putFloat(panel.centerX).putFloat(panel.centerY).putFloat(panel.halfWidth).putFloat(panel.halfHeight)
    }

    private fun writeRadii(target: ByteBuffer, source: Collection<Panel>, start: Int): Int {
        var written = start
        for (panel in source) {
            if (written >= RADIUS_ROWS * 4) break
            target.putFloat(panel.radius)
            written++
        }
        return written
    }
}
