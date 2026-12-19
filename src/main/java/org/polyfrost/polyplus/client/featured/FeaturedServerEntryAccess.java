package org.polyfrost.polyplus.client.featured;

public interface FeaturedServerEntryAccess {
    default FeaturedServerRowRegistry.Row polyplus$featuredRow() {
        throw new AssertionError("implemented by a mixin");
    }
    default void polyplus$setFeaturedRow(FeaturedServerRowRegistry.Row row) {
        throw new AssertionError("implemented by a mixin");
    }
}
