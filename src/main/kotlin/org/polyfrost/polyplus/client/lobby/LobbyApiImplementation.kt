package org.polyfrost.polyplus.client.lobby

import net.minecraft.world.level.Level
import org.polyfrost.polyplus.api.lobby.LobbyHandle
import org.polyfrost.polyplus.api.lobby.LobbyImplementation
import org.polyfrost.polyplus.api.lobby.LobbyInputs
import org.polyfrost.polyplus.api.lobby.LobbyListener
import org.polyfrost.polyplus.api.lobby.LobbyMode
import org.polyfrost.polyplus.api.lobby.LobbyPhase
import org.polyfrost.polyplus.api.lobby.LobbyState

internal class LobbyApiImplementation : LobbyImplementation {
    override fun isAvailable(): Boolean = LobbyScene.available()

    override fun phase(): LobbyPhase = LobbyScene.apiPhase()

    override fun addListener(listener: LobbyListener) = LobbyEvents.add(listener)

    override fun removeListener(listener: LobbyListener) = LobbyEvents.remove(listener)

    override fun isLobbyLevel(level: Level?): Boolean = LobbyScene.isSceneLevel(level)

    override fun isRendering(): Boolean = LobbyScene.terrainActive()

    override fun isBuilding(): Boolean = LobbyScene.building

    override fun state(): LobbyState? = LobbyScene.state()

    override fun isSceneAvailable(sceneId: String): Boolean = LobbyScene.findScene(sceneId) != null

    override fun start(sceneId: String, inputs: LobbyInputs, mode: LobbyMode): LobbyHandle? = LobbyScene.startSession(sceneId, inputs, mode)
}
