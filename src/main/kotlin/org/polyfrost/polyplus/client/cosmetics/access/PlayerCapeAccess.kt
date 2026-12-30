package org.polyfrost.polyplus.client.cosmetics.access

import org.polyfrost.polyplus.client.cosmetics.capes.CapeCache

interface PlayerCapeAccess {
    fun `polyplus$capeCache`(): CapeCache = throw AssertionError("implemented by a mixin")
}
