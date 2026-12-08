package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.slf4j.LoggerFactory
import org.polyfrost.polyplus.client.lobby.LobbyStage
//? if >= 26.1 {
import net.minecraft.util.LightCoordsUtil
import net.minecraft.client.renderer.entity.EntityRenderDispatcher
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.world.entity.Entity
//?}

/**
 * The lobby's world as its home page frames it: the same resting camera, with everyone standing in it.
 * Without a running lobby it falls back to the village path the other pictures use.
 */
@Composable
internal fun LobbyHomeBackdrop(modifier: Modifier) = LiveSceneCanvas(
    LiveSpot.HOME,
    modifier,
    camera = { place, time ->
        LobbyScene.homeView()?.let { (eye, aim) -> LiveCamera.lookingAt(eye, aim, LobbyStage.CAMERA_FOV.toFloat()) }
            ?: LiveCamera.orbit(place, time * IDLE_TURN, IDLE_DISTANCE, IDLE_HEIGHT)
    },
    drawEntities = { frame, _ -> drawLobbyEntities(frame) },
)

//? if >= 26.1 {
private val failed = HashSet<Int>()

private fun drawLobbyEntities(frame: LiveSceneFrame) = LobbyScene.standingInRig { drawLobbyEntitiesAsRig(frame) }

private fun drawLobbyEntitiesAsRig(frame: LiveSceneFrame) {
    val level = LiveSceneWorld.level() ?: return
    val mc = Minecraft.getInstance()
    val dispatcher = mc.entityRenderDispatcher
    val partial = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
    var drawn = 0
    level.entitiesForRendering().forEach { entity ->
        // The lobby's camera rig is a player of its own, standing where this picture's eye is
        if (entity is LocalPlayer || entity.id in failed) return@forEach
        val state = extract(dispatcher, entity, partial) ?: return@forEach
        state.nameTag = null
        val pos = entity.getPosition(partial)
        state.lightCoords = frame.light(pos.add(0.0, LIGHT_PROBE, 0.0)).let {
            LightCoordsUtil.pack(maxOf(LightCoordsUtil.block(it), MIN_LIGHT), maxOf(LightCoordsUtil.sky(it), MIN_LIGHT))
        }
        val rel = frame.relative(pos)
        runCatching { dispatcher.submit(state, frame.cameraState, rel.x, rel.y, rel.z, frame.pose, frame.collector) }
            .onSuccess { drawn++ }
            .onFailure { skip(entity, "submit", it) }
    }
    if (drawn != lastDrawn) {
        lastDrawn = drawn
        LOGGER.info("[lobby-picture] drawing {} of {} lobby entities", drawn, level.entitiesForRendering().count())
    }
}

/** Without the game's camera first, so nothing culls or fades by where the real camera is; with it when an entity needs one */
private fun extract(dispatcher: EntityRenderDispatcher, entity: Entity, partial: Float): EntityRenderState? {
    val camera = dispatcher.camera
    dispatcher.camera = null
    val bare = try {
        runCatching { dispatcher.extractEntity(entity, partial) }.getOrNull()
    } finally {
        dispatcher.camera = camera
    }
    // Remembered so a broken entity costs one exception, not one every frame
    return bare ?: runCatching { dispatcher.extractEntity(entity, partial) }.onFailure { skip(entity, "extract", it) }.getOrNull()
}

private fun skip(entity: Entity, phase: String, error: Throwable) {
    failed += entity.id
    LOGGER.warn("[lobby-picture] skipping {} that fails to {}", entity.type, phase, error)
}

private var lastDrawn = -1

private val LOGGER = LoggerFactory.getLogger("polyplus/lobby-picture")
//?} else {
/*private fun drawLobbyEntities(frame: LiveSceneFrame) = Unit
*///?}

private const val IDLE_TURN = 4f
private const val IDLE_DISTANCE = 9.0
private const val IDLE_HEIGHT = 2.5
private const val LIGHT_PROBE = 0.5
private const val MIN_LIGHT = 6
//?} else {
/*/^* Without the live world on this version, the lobby is pictured by the same night sky the import page uses ^/
@Composable
internal fun LobbyHomeBackdrop(modifier: Modifier) = LiveImportBackdrop(modifier)
*///?}
