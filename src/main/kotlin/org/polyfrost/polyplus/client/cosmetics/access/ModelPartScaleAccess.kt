package org.polyfrost.polyplus.client.cosmetics.access

interface ModelPartScaleAccess {
    fun `polyplus$scaleX`(): Float = throw AssertionError("implemented by a mixin")

    fun `polyplus$scaleY`(): Float = throw AssertionError("implemented by a mixin")

    fun `polyplus$scaleZ`(): Float = throw AssertionError("implemented by a mixin")

    fun `polyplus$setScale`(x: Float, y: Float, z: Float): Unit = throw AssertionError("implemented by a mixin")
}
