package org.polyfrost.polyplus.client.cosmetics.access;

import org.polyfrost.polyplus.client.cosmetics.capes.CapeCache;

public interface PlayerCapeAccess {

    default CapeCache polyplus$capeCache() {
        throw new AssertionError("implemented by a mixin");
    }
}
