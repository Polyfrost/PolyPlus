package org.polyfrost.polyplus.client.cosmetics.capes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.cosmetics.CapeResolver

object CapeOrder {
    private val DEFAULT_ORDER = listOf(
        CapeProvider.POLYPLUS,
        CapeProvider.BETTER_CLOAKS,
        CapeProvider.WYNNTILS,
        CapeProvider.MOJANG,
    )

    @Volatile
    private var order: Array<CapeProvider>? = null

    @Volatile
    private var enabled = BooleanArray(CapeProvider.entries.size) { true }

    var revision by mutableIntStateOf(0)
        private set

    fun order(): List<CapeProvider> = resolved().toList()

    fun available(): List<CapeProvider> = resolved().filter { CapeSources.of(it)?.available() == true }

    fun isEnabled(provider: CapeProvider): Boolean {
        resolved()
        return enabled[provider.ordinal]
    }

    fun setEnabled(provider: CapeProvider, value: Boolean) {
        resolved()
        if (enabled[provider.ordinal] == value) return
        enabled = enabled.copyOf().also { it[provider.ordinal] = value }
        save()
    }

    fun move(provider: CapeProvider, toIndex: Int) {
        if (provider == CapeProvider.POLYPLUS) return
        val visible = available().toMutableList()
        if (!visible.remove(provider)) return
        visible.add(toIndex.coerceIn(1, visible.size), provider)
        setOrder(visible)
    }

    fun setOrder(providers: List<CapeProvider>) {
        val current = resolved()
        val listed = providers.filter { it != CapeProvider.POLYPLUS }.distinct()
        val slots = current.indices.filter { current[it] in listed }
        if (slots.size != listed.size) return
        val next = current.copyOf()
        slots.forEachIndexed { i, slot -> next[slot] = listed[i] }
        if (next.contentEquals(current)) return
        order = next
        save()
    }

    internal fun resolved(): Array<CapeProvider> = order ?: load()

    @Synchronized
    private fun load(): Array<CapeProvider> {
        order?.let { return it }
        val merged = merge(PolyPlusCosmeticsConfig.capeOrder)
        val off = PolyPlusCosmeticsConfig.disabledCapeProviders.split(',').mapNotNull { CapeProvider.of(it.trim()) }.toSet()
        enabled = BooleanArray(CapeProvider.entries.size) { CapeProvider.entries[it] !in off }
        return merged.toTypedArray().also { order = it }
    }

    /** The [saved] order with every provider in it. Better Cloaks goes above Minecraft in an order from before it was added. */
    internal fun merge(saved: String): List<CapeProvider> {
        val known = saved.split(',').mapNotNullTo(ArrayList()) { CapeProvider.of(it.trim()) }
        val mojang = known.indexOf(CapeProvider.MOJANG)
        if (mojang >= 0 && CapeProvider.BETTER_CLOAKS !in known) known.add(mojang, CapeProvider.BETTER_CLOAKS)
        return (listOf(CapeProvider.POLYPLUS) + known + DEFAULT_ORDER + CapeProvider.entries).distinct()
    }

    private fun save() {
        val current = resolved()
        PolyPlusCosmeticsConfig.capeOrder = current.joinToString(",") { it.id }
        PolyPlusCosmeticsConfig.disabledCapeProviders = CapeProvider.entries.filter { !enabled[it.ordinal] }.joinToString(",") { it.id }
        PolyPlusCosmeticsConfig.save()
        revision++
        CapeResolver.invalidate()
    }
}
