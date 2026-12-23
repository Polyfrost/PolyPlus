package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.FeaturedItems
import org.polyfrost.polyplus.client.gui.marketplace.bundlePieces
import org.polyfrost.polyplus.client.network.http.responses.CosmeticStoreInfo
import org.polyfrost.polyplus.client.network.http.responses.StoreVariant

class FeaturedItemsTest {
    private val ears = CosmeticStoreInfo(1, "Ears", basePrice = 4.99f, variants = listOf(StoreVariant(1), StoreVariant(2)))
    private val tail = CosmeticStoreInfo(3, "Tail", basePrice = 7.99f)
    private val free = CosmeticStoreInfo(4, "Free", basePrice = 0f)

    @Test
    fun `rotates daily through paid items the player does not own`() {
        val items = listOf(ears, tail, free)
        assertEquals(listOf(1, 3, 1), (0L..2L).map { FeaturedItems.ofTheDay(items, emptySet(), it)?.id })
        assertEquals(3, FeaturedItems.ofTheDay(items, setOf(2), 0)?.id)
        assertNull(FeaturedItems.ofTheDay(items, setOf(2, 3), 0))
    }

    @Test
    fun `a bundle lists each item once whatever its colours`() {
        assertEquals(listOf(1, 3), bundlePieces(listOf(ears, tail), listOf(1, 2, 3, 99)).map { it.info.id })
    }
}
