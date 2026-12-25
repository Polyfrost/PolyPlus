package org.polyfrost.polyplus.client.cosmetics.access

import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment

interface PlayerCosmeticsAccess {
    fun `polyplus$cosmeticEquipment`(): CosmeticEquipment = throw AssertionError("implemented by a mixin")
}
