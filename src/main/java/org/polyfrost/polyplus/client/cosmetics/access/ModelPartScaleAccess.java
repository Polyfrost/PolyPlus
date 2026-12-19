package org.polyfrost.polyplus.client.cosmetics.access;

public interface ModelPartScaleAccess {
    default float polyplus$scaleX() {
        throw new AssertionError("implemented by a mixin");
    }

    default float polyplus$scaleY() {
        throw new AssertionError("implemented by a mixin");
    }

    default float polyplus$scaleZ() {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$setScale(float x, float y, float z) {
        throw new AssertionError("implemented by a mixin");
    }
}
