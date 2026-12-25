package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.vertex.PoseStack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.atan
import kotlin.math.tan
import org.polyfrost.compose.render.RenderContext
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.entity.LivingEntityRenderer
//? if >= 1.21.11 {
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.world.entity.animal.equine.Variant
//?} else {
/*import net.minecraft.client.model.PlayerModel
*///?}
//? if >= 1.21.4 && < 1.21.11 {
/*import net.minecraft.world.entity.animal.horse.Variant
*///?}
//? if >= 26.1 {
import net.minecraft.util.LightCoordsUtil
//?} else {
/*import net.minecraft.client.renderer.LightTexture as LightCoordsUtil
*///?}
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
//? if >= 1.21.4 {
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.entity.state.HorseRenderState
import net.minecraft.world.entity.HumanoidArm
import org.polyfrost.polyplus.client.cosmetics.access.AvatarEmoteRenderAccess
import org.polyfrost.polyplus.client.emotes.playback.EmoteController
//?}
//? if >= 26.2 {
import net.minecraft.world.entity.EntityTypes
//?} elif >= 1.21.5 {
/*import net.minecraft.world.entity.EntityType as EntityTypes
*///?}
//? if >= 1.21.10 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState
//?} elif >= 1.21.4 {
/*import net.minecraft.client.renderer.entity.state.PlayerRenderState as AvatarRenderState
*///?}
//? if < 1.21.10 {
/*import net.minecraft.client.Camera
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.world.entity.LivingEntity
*///?}
//? if >= 1.21.4 && < 1.21.10 {
/*import net.minecraft.client.renderer.entity.EntityRenderer
*///?}

//? if >= 1.21.10 {
internal typealias LiveDraw = EntityRenderState
//?} elif >= 1.21.4 {
/*internal class LiveDraw(val state: EntityRenderState, val entity: LivingEntity, val partial: Float)
*///?} else {
/*internal class LiveDraw(val entity: LivingEntity, val partial: Float)
*///?}

//? if >= 1.21.4 {
internal typealias LivePlayerModel = PlayerModel
//?} else {
/*internal typealias LivePlayerModel = PlayerModel<*>
*///?}

internal class LivePlayerStage(
    private val tweak: LiveTweak,
    private val ours: Boolean,
    private val pause: LivePauseShot? = null,
) : RenderBlocksContent {
    var horseOpacity = LiveOurs.HORSE_OPACITY
    private val mountBackdrop = if (tweak == LiveTweak.MOUNT && ours) LiveMountBackdrop() else null
    val actor = LivePlayerActor(tweak, ours)

    private val scene = LiveScene(if (tweak == LiveTweak.SKIN_LAYERS) LiveSpot.STANDING else LiveSpot.RIDING_PATH)
    private val startNanos = System.nanoTime()

    override fun render(renderer: RenderBlocksRenderer, target: RenderTarget, width: Int, height: Int, aspect: Float, nowNanos: Long): Boolean {
        mountBackdrop?.beginFrame()
        val place = scene.place()
        actor.place = place
        actor.onLobbyGround = scene.onLobbyGround
        val mc = Minecraft.getInstance()
        val partial = LivePlayerScene.partial()
        val player = actor.player
        val base = LivePlayerSkins.base()
        if (player == null) return scene.render(target, aspect, idleCamera(place)) { }
        if (pause != null) {
            player.shownSkin = base
            return renderPause(mc, target, aspect, place, player, actor.position(player, partial), partial, pause)
        }
        player.shownSkin = when (tweak) {
            LiveTweak.CAPES -> LivePlayerSkins.withCape(base)
            LiveTweak.SKIN_LAYERS -> LivePlayerSkins.layered(base)
            else -> base
        }
        val pos = actor.position(player, partial)
        val time = ((nowNanos - startNanos) / NANOS_PER_SECOND).toFloat()
        return when (tweak) {
            LiveTweak.CAPES -> renderCapes(mc, target, aspect, player, pos, partial)
            LiveTweak.SKIN_LAYERS -> renderSkinLayers(mc, target, aspect, place, player, pos, partial, time)
            LiveTweak.SPRINT -> renderSprint(mc, target, aspect, place, player, pos, partial)
            LiveTweak.MOUNT -> renderMount(mc, target, aspect, player, partial)
            else -> false
        }
    }

    override fun release(): List<AutoCloseable> = listOfNotNull(scene, mountBackdrop)

    override fun drawOverlay(ctx: RenderContext, width: Float, height: Float) {
        mountBackdrop?.draw(ctx, width, height)
    }

    private fun idleCamera(place: LiveSpotPlace): LiveCamera = LiveCamera.orbit(place, 0f, IDLE_DISTANCE, IDLE_HEIGHT)

    private fun renderCapes(mc: Minecraft, target: RenderTarget, aspect: Float, player: LivePlayerAvatar, pos: Vec3, partial: Float): Boolean {
        val yaw = Mth.rotLerp(partial, player.yRotO, player.yRot)
        val camera = follow(pos, yaw + CAPE_ORBIT, CAPE_DISTANCE, CAPE_HEIGHT, CAPE_TARGET, LiveCamera.DEFAULT_FOV)
        actor.eye = camera.position
        val draw = actor.extract(player, partial) ?: return scene.render(target, aspect, camera) { }
        //? if >= 1.21.4 {
        val state = LivePlayerRenderer.stateOf(draw) as? AvatarRenderState ?: return scene.render(target, aspect, camera) { }
        state.nameTag = null
        state.showCape = true
        //?}
        val model = LivePlayerRenderer.playerModel(mc, player)
        return LivePlayerMods.withSkinLayers(model, null) {
            LivePlayerMods.withWaveyCapes(ours) {
                scene.render(target, aspect, camera) { frame -> submit(mc, frame, draw, pos) }
            }
        }
    }

    private fun renderSkinLayers(
        mc: Minecraft,
        target: RenderTarget,
        aspect: Float,
        place: LiveSpotPlace,
        player: LivePlayerAvatar,
        pos: Vec3,
        partial: Float,
        time: Float,
    ): Boolean {
        val angle = SKIN_ORBIT + SKIN_SWAY * sin(time * TAU / SKIN_PERIOD)
        val camera = LiveCamera.orbit(place, angle, SKIN_DISTANCE, SKIN_HEIGHT, SKIN_TARGET, SKIN_FOV)
        actor.eye = camera.position
        val draw = actor.extract(player, partial) ?: return scene.render(target, aspect, camera) { }
        //? if >= 1.21.4 {
        val state = LivePlayerRenderer.stateOf(draw) as? AvatarRenderState ?: return scene.render(target, aspect, camera) { }
        state.nameTag = null
        state.skin = player.skin
        LivePlayerMods.attachEntity(state, null)
        //?}
        val model = LivePlayerRenderer.playerModel(mc, player)
        return LivePlayerMods.withSkinLayers(model, if (ours) player.skin else null) {
            scene.render(target, aspect, camera) { frame -> submit(mc, frame, draw, pos) }
        }
    }

    /**
     * The world behind a pause menu preview. Full keeps the player's own view; Spotlight steps the camera back and
     * round to face the player, who stands left of centre so the menu on the right doesn't cover them
     */
    private fun renderPause(
        mc: Minecraft,
        target: RenderTarget,
        aspect: Float,
        place: LiveSpotPlace,
        player: LivePlayerAvatar,
        pos: Vec3,
        partial: Float,
        shot: LivePauseShot,
    ): Boolean {
        if (shot.tag == null) {
            // Looking back across the lobby, the open side, rather than at the wall the player stands facing
            val eye = LiveCamera(pos.add(0.0, PAUSE_EYES, 0.0), place.yaw + PAUSE_LOOK_TURN, PAUSE_LOOK_PITCH)
            actor.eye = eye.position
            return scene.render(target, aspect, eye) { }
        }
        val framed = LiveCamera.orbit(place, PAUSE_ORBIT, PAUSE_DISTANCE, PAUSE_HEIGHT, PAUSE_TARGET, PAUSE_FOV.toFloat())
        val half = tan(Math.toRadians(PAUSE_FOV / 2.0))
        // Turning right by this angle slides the player from the middle to PAUSE_PLAYER_X across the picture
        val turn = Math.toDegrees(atan((0.5 - PAUSE_PLAYER_X) * 2.0 * half * aspect)).toFloat()
        val camera = LiveCamera(framed.position, framed.yaw + turn, framed.pitch, PAUSE_FOV.toFloat())
        actor.eye = camera.position
        shot.tag.place(camera, pos.add(0.0, PAUSE_TAG_HEIGHT, 0.0), aspect)
        val draw = actor.extract(player, partial) ?: return scene.render(target, aspect, camera) { }
        //? if >= 1.21.4 {
        val state = LivePlayerRenderer.stateOf(draw) as? AvatarRenderState ?: return scene.render(target, aspect, camera) { }
        state.nameTag = null
        //?}
        val model = LivePlayerRenderer.playerModel(mc, player)
        return LivePlayerMods.withSkinLayers(model, null) {
            scene.render(target, aspect, camera) { frame -> submit(mc, frame, draw, pos) }
        }
    }

    private fun renderSprint(
        mc: Minecraft,
        target: RenderTarget,
        aspect: Float,
        place: LiveSpotPlace,
        player: LivePlayerAvatar,
        pos: Vec3,
        partial: Float,
    ): Boolean {
        val camera = follow(pos, place.yaw + SIDE_ANGLE, SPRINT_DISTANCE, SPRINT_HEIGHT, SPRINT_TARGET, LiveCamera.DEFAULT_FOV * actor.fovScale(partial))
        actor.eye = camera.position
        val draw = actor.extract(player, partial) ?: return scene.render(target, aspect, camera) { }
        //? if >= 1.21.4 {
        val state = LivePlayerRenderer.stateOf(draw) as? AvatarRenderState ?: return scene.render(target, aspect, camera) { }
        state.nameTag = null
        //?}
        val model = LivePlayerRenderer.playerModel(mc, player)
        return LivePlayerMods.withSkinLayers(model, null) {
            scene.render(target, aspect, camera) { frame -> submit(mc, frame, draw, pos) }
        }
    }

    private fun renderMount(mc: Minecraft, target: RenderTarget, aspect: Float, player: LivePlayerAvatar, partial: Float): Boolean {
        val camera = LiveCamera(
            player.getEyePosition(partial),
            Mth.rotLerp(partial, player.yRotO, player.yRot),
            Mth.lerp(partial, player.xRotO, player.xRot),
            mc.options.fov().get().toFloat() * actor.fovScale(partial),
        )
        val horse = actor.horse ?: return scene.render(target, aspect, camera) { }
        val horsePos = actor.position(horse, partial)
        val opacity = if (ours) (horseOpacity / FULL_OPACITY).coerceIn(0f, 1f) else 1f
        val backdrop = mountBackdrop?.takeIf { opacity > 0f && opacity < 1f }?.also { it.opacity = opacity }
        actor.eye = camera.position
        val draw = actor.extract(horse, partial)
        return scene.render(target, aspect, camera, backdrop) draw@{ frame ->
            if (draw == null || opacity == 0f) return@draw
            //? if >= 1.21.4 {
            val state = LivePlayerRenderer.stateOf(draw)
            state.nameTag = null
            LivePlayerMods.mountOpacity(state, FULL_OPACITY)
            if (state is HorseRenderState) {
                state.variant = Variant.CHESTNUT
                state.isInvisible = false
                state.isInvisibleToPlayer = false
            }
            //?} else {
            /*horse.isInvisible = false
            *///?}
            submit(mc, frame, draw, horsePos)
        }
    }

    private fun follow(pos: Vec3, angle: Float, distance: Double, height: Double, targetHeight: Double, fov: Float): LiveCamera {
        val rad = Math.toRadians(angle.toDouble())
        val eye = pos.add(-sin(rad) * distance, height, cos(rad) * distance)
        return LiveCamera.lookingAt(eye, pos.add(0.0, targetHeight, 0.0), fov)
    }

    private fun submit(mc: Minecraft, frame: LiveSceneFrame, draw: LiveDraw, pos: Vec3) {
        //? if >= 1.21.10 {
        val scene = if (actor.physicsLit) draw.lightCoords else frame.light(pos.add(0.0, LIGHT_PROBE, 0.0))
        draw.lightCoords = LightCoordsUtil.pack(
            maxOf(LightCoordsUtil.block(scene), MIN_LIGHT),
            maxOf(LightCoordsUtil.sky(scene), MIN_LIGHT),
        )
        val rel = frame.relative(pos)
        mc.entityRenderDispatcher.submit(draw, frame.cameraState, rel.x, rel.y, rel.z, frame.pose, frame.collector)
        //?} else {
        /*val scene = if (actor.physicsLit) {
            mc.entityRenderDispatcher.getPackedLightCoords(draw.entity, draw.partial)
        } else {
            frame.light(pos.add(0.0, LIGHT_PROBE, 0.0))
        }
        val light = LightCoordsUtil.pack(
            maxOf(LightCoordsUtil.block(scene), MIN_LIGHT),
            maxOf(LightCoordsUtil.sky(scene), MIN_LIGHT),
        )
        val rel = frame.relative(pos)
        runCatching { LivePlayerRenderer.draw(mc, draw, rel, frame.pose, frame.buffers, light, actor.physicsLit) }
            .onFailure { LivePlayerAvatars.warn("draw", it) }
        *///?}
    }

    private companion object {
        const val TAU = (PI * 2.0).toFloat()
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val FULL_OPACITY = 100f
        const val LIGHT_PROBE = 0.5
        const val MIN_LIGHT = 14
        const val IDLE_DISTANCE = 3.5
        const val IDLE_HEIGHT = 1.4
        const val CAPE_ORBIT = 150f
        const val CAPE_DISTANCE = 3.4
        const val CAPE_HEIGHT = 1.7
        const val CAPE_TARGET = 1.1
        const val SKIN_ORBIT = -60f
        const val SKIN_SWAY = 18f
        const val SKIN_PERIOD = 12f
        const val SKIN_DISTANCE = 2.0
        const val SKIN_HEIGHT = 1.6
        const val SKIN_TARGET = 1.4
        const val SKIN_FOV = 50f
        const val SIDE_ANGLE = 90f
        const val SPRINT_DISTANCE = 4.2
        const val SPRINT_HEIGHT = 1.3
        const val SPRINT_TARGET = 0.95
        const val PAUSE_EYES = 1.62
        const val PAUSE_LOOK_PITCH = 8f
        const val PAUSE_LOOK_TURN = 180f
        const val PAUSE_ORBIT = -30f
        const val PAUSE_DISTANCE = 4.6
        const val PAUSE_HEIGHT = 2.0
        const val PAUSE_TARGET = 1.0
        const val PAUSE_FOV = 60.0
        const val PAUSE_PLAYER_X = 0.34
        const val PAUSE_TAG_HEIGHT = 2.05
    }
}

internal object LivePlayerRenderer {
    fun playerModel(mc: Minecraft, player: LivePlayerAvatar): LivePlayerModel? =
        //? if >= 1.21.4 {
        (mc.entityRenderDispatcher.getRenderer(player) as? LivingEntityRenderer<*, *, *>)?.model as? LivePlayerModel
        //?} else {
        /*(mc.entityRenderDispatcher.getRenderer(player) as? LivingEntityRenderer<*, *>)?.model as? LivePlayerModel
        *///?}

    //? if >= 1.21.10 {
    fun stateOf(draw: LiveDraw): EntityRenderState = draw
    //?} elif >= 1.21.4 {
    /*fun stateOf(draw: LiveDraw): EntityRenderState = draw.state
    *///?}

    //? if >= 1.21.4 {
    fun avatarState(): AvatarRenderState = AvatarRenderState().apply {
        (this as? AvatarEmoteRenderAccess)?.`polyplus$bindEmoteController`(EmoteController())
        LivePlayerMods.mountOpacity(this, FULL_OPACITY)
        //? if >= 1.21.5 {
        entityType = EntityTypes.PLAYER
        //?}
        mainArm = HumanoidArm.RIGHT
        leftArmPose = HumanoidModel.ArmPose.EMPTY
        rightArmPose = HumanoidModel.ArmPose.EMPTY
        id = STATE_ID
        boundingBoxWidth = PLAYER_WIDTH
        boundingBoxHeight = PLAYER_HEIGHT
        eyeHeight = PLAYER_EYES
    }

    fun horseState(): HorseRenderState = HorseRenderState().apply {
        LivePlayerMods.mountOpacity(this, FULL_OPACITY)
        //? if >= 1.21.5 {
        entityType = EntityTypes.HORSE
        //?}
        variant = Variant.CHESTNUT
        isRidden = true
        animateTail = true
        boundingBoxWidth = HORSE_WIDTH
        boundingBoxHeight = HORSE_HEIGHT
    }
    //?}

    //? if < 1.21.10 {
    /*private val standIn: Camera by lazy {
        (LivePlayerAvatars.unsafe().allocateInstance(Camera::class.java) as Camera).also {
            it.position = Vec3(0.0, STAND_IN_HEIGHT, 0.0)
        }
    }

    fun <T> withStandInCamera(block: () -> T): T {
        val dispatcher = Minecraft.getInstance().entityRenderDispatcher
        val saved = dispatcher.camera
        dispatcher.camera = standIn
        try {
            return block()
        } finally {
            dispatcher.camera = saved
        }
    }

    *///?}

    //? if >= 1.21.5 && < 1.21.10 {
    /*// the dispatcher returns the renderer made for this entity
    @Suppress("UNCHECKED_CAST")
    fun rendererOf(entity: LivingEntity): EntityRenderer<LivingEntity, EntityRenderState> =
        Minecraft.getInstance().entityRenderDispatcher.getRenderer(entity) as EntityRenderer<LivingEntity, EntityRenderState>

    fun draw(mc: Minecraft, draw: LiveDraw, rel: Vec3, pose: PoseStack, buffers: MultiBufferSource, light: Int, physics: Boolean) {
        val dispatcher = mc.entityRenderDispatcher
        dispatcher.setRenderShadow(physics && mc.level === draw.entity.level())
        try {
            dispatcher.render(draw.state, rel.x, rel.y, rel.z, pose, buffers, light)
        } finally {
            dispatcher.setRenderShadow(true)
        }
    }
    *///?} elif = 1.21.4 {
    /*// the dispatcher returns the renderer made for this entity
    @Suppress("UNCHECKED_CAST")
    fun rendererOf(entity: LivingEntity): EntityRenderer<LivingEntity, EntityRenderState> =
        Minecraft.getInstance().entityRenderDispatcher.getRenderer(entity) as EntityRenderer<LivingEntity, EntityRenderState>

    fun draw(mc: Minecraft, draw: LiveDraw, rel: Vec3, pose: PoseStack, buffers: MultiBufferSource, light: Int, physics: Boolean) {
        val renderer = rendererOf(draw.entity)
        val offset = renderer.getRenderOffset(draw.state)
        pose.pushPose()
        try {
            pose.translate(rel.x + offset.x, rel.y + offset.y, rel.z + offset.z)
            renderer.render(draw.state, pose, buffers, light)
        } finally {
            pose.popPose()
        }
    }
    *///?} elif = 1.21.1 {
    /*fun draw(mc: Minecraft, draw: LiveDraw, rel: Vec3, pose: PoseStack, buffers: MultiBufferSource, light: Int, physics: Boolean) {
        val entity = draw.entity
        val yaw = Mth.rotLerp(draw.partial, entity.yRotO, entity.yRot)
        withStandInCamera {
            mc.entityRenderDispatcher.render(entity, rel.x, rel.y, rel.z, yaw, draw.partial, pose, buffers, light)
        }
    }
    *///?}

    //? if >= 1.21.4 {
    private const val STATE_ID = Int.MIN_VALUE + 7
    private const val FULL_OPACITY = 100f
    private const val PLAYER_WIDTH = 0.6f
    private const val PLAYER_HEIGHT = 1.8f
    private const val PLAYER_EYES = 1.62f
    private const val HORSE_WIDTH = 1.3964844f
    private const val HORSE_HEIGHT = 1.6f
    //?}
    //? if < 1.21.10 {
    /*private const val STAND_IN_HEIGHT = 1.0E9
    *///?}
}
//?}
