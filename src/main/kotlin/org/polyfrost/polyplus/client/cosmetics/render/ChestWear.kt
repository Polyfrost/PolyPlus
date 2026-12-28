package org.polyfrost.polyplus.client.cosmetics.render

enum class ChestWear {
    None,
    Item,
    Sleeves;

    companion object {
        fun of(equipped: Boolean, sleevesDrawn: Boolean): ChestWear = when {
            sleevesDrawn -> Sleeves
            equipped -> Item
            else -> None
        }
    }
}
