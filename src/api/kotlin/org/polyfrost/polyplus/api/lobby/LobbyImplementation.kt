package org.polyfrost.polyplus.api.lobby

import net.minecraft.world.level.Level

// the mod's side of LobbyApi, found through META-INF/services
internal interface LobbyImplementation {
    fun isAvailable(): Boolean

    fun phase(): LobbyPhase

    fun addListener(listener: LobbyListener)

    fun removeListener(listener: LobbyListener)

    fun isLobbyLevel(level: Level?): Boolean

    fun isRendering(): Boolean

    fun isBuilding(): Boolean

    fun state(): LobbyState?

    fun isSceneAvailable(sceneId: String): Boolean

    fun start(sceneId: String, inputs: LobbyInputs, mode: LobbyMode): LobbyHandle?
}
