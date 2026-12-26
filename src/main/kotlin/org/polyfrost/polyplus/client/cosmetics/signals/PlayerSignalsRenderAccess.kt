package org.polyfrost.polyplus.client.cosmetics.signals

interface PlayerSignalsRenderAccess {
    fun `polyplus$signals`(): PlayerSignalRecord? = throw AssertionError("implemented by a mixin")

    fun `polyplus$setSignals`(record: PlayerSignalRecord?): Unit = throw AssertionError("implemented by a mixin")
}
