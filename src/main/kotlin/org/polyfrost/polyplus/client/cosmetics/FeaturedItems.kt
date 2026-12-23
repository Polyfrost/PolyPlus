package org.polyfrost.polyplus.client.cosmetics

import org.polyfrost.polyplus.client.network.http.responses.CosmeticStoreInfo
import org.polyfrost.polyplus.client.network.http.responses.CosmeticType

/** Store items staff picked by giving them the "editor" tag, which the website shows as Editor's Pick. */
object FeaturedItems {
    private const val TAG = "editor"
    private const val LIMIT = 8

    @Volatile
    private var cached: List<CosmeticStoreInfo> = emptyList()

    suspend fun load(): List<CosmeticStoreInfo> {
        val response = CosmeticStore.search(perPage = LIMIT, sort = CosmeticStore.Sort.Popularity, tags = listOf(TAG)).getOrNull() ?: return cached
        return response.results.filter { it.type != CosmeticType.Unknown }.also { cached = it }
    }
}
