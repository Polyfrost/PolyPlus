package org.polyfrost.polyplus.client.lobby

interface LobbyReloadAccess {
    fun `polyplus$showsLobby`(): Boolean = throw AssertionError("implemented by a mixin")
}
