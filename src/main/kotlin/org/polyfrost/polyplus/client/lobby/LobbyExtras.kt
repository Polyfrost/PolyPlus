package org.polyfrost.polyplus.client.lobby

data class LobbyExtras(val lanterns: Boolean, val presents: Boolean, val tree: Boolean, val board: Boolean, val cats: Boolean) {
    fun gifts(festive: Boolean): Boolean = presents || festive && (tree || board)

    fun sameGifts(other: LobbyExtras): Boolean = presents == other.presents && tree == other.tree && board == other.board

    companion object {
        val NONE = LobbyExtras(lanterns = false, presents = false, tree = false, board = false, cats = false)
    }
}
