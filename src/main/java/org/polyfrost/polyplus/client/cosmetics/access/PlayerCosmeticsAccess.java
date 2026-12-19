package org.polyfrost.polyplus.client.cosmetics.access;

import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment;

public interface PlayerCosmeticsAccess {

    default CosmeticEquipment polyplus$cosmeticEquipment() {
        throw new AssertionError("implemented by a mixin");
    }
}
