package org.polyfrost.polyplus.client.featured

interface FeaturedServerEntryAccess {
    fun `polyplus$featuredRow`(): FeaturedServerRowRegistry.Row? = throw AssertionError("implemented by a mixin")

    fun `polyplus$setFeaturedRow`(row: FeaturedServerRowRegistry.Row): Unit = throw AssertionError("implemented by a mixin")
}
