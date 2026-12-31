package org.polyfrost.polyplus.client.pets

import net.minecraft.resources.Identifier
import org.joml.Matrix4f
import org.polyfrost.polyplus.client.cosmetics.colors.CosmeticColors
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticEffects
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignals
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin
import org.polyfrost.polyplus.client.gui.preview.PreviewTryOn
import org.polyfrost.polyplus.client.render.PoseStack
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

//? if >= 1.21.10 {
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.texture.OverlayTexture
import org.polyfrost.polyplus.client.render.Pose
import org.polyfrost.polyplus.client.render.VertexConsumer
//?} elif > 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.texture.OverlayTexture
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.gui.preview.PlayerPreviewSource
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import net.minecraft.world.entity.HumanoidArm
*///?} elif = 1.8.9 {
/*import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.polyfrost.polyplus.client.render.VertexConsumer
*///?}

object PetPreview {
    private const val PLAYER_HALF_WIDTH = 0.5f
    private const val SIDE_GAP = 0.2f
    private const val FALLBACK_SIDE = -1f
    private const val FACING_CAMERA = PI.toFloat()
    private const val PAIR_TURN = 0.4f
    private const val PAIR_MARGIN = 0.5f
    private const val FULL_BRIGHT = 0xF000F0

    private val root = FloatArray(PetScene.ROOT_FLOATS)
    private val probe = FloatArray(PetScene.ROOT_FLOATS)
    private val extents = WeakHashMap<PetAsset, PetExtent>()
    private val owner = PetOwner()
    private val eye = Matrix4f()

    private class Painted {
        var colors: Map<String, Int>? = null
        var generation = -1
        var colorway = Int.MIN_VALUE
        var paint: PetPaint? = null
    }

    private val painted = WeakHashMap<PetAsset, Painted>()

    private fun colors(asset: PetAsset): Map<String, Int>? =
        CosmeticColors.get(ClientPlatform.localPlayerUuid(), asset.id, preview = true)

    private fun texture(asset: PetAsset, preview: PetScene.Preview, colors: Map<String, Int>?): Identifier? {
        val reaction = preview.colorway()
        val colorway = if (reaction >= 0) reaction else asset.colorway
        val last = painted.getOrPut(asset) { Painted() }
        val now = System.nanoTime()
        val held = last.paint
        if (held == null || held.expired(now) || last.colors !== colors || last.generation != asset.paintGeneration ||
            last.colorway != colorway
        ) {
            last.colors = colors
            last.generation = asset.paintGeneration
            last.colorway = colorway
            last.paint = asset.paint(colorway, colors, now)
        }
        val paint = last.paint ?: return null
        paint.drawnFrame = PetFrames.frame
        return paint.texture
    }

    private fun seat(asset: PetAsset, yawDegrees: Float, leftHanded: Boolean, limbSwing: Float, limbAmount: Float): Boolean {
        if (asset.archetype != PetArchetype.Shoulder) return false
        owner.renderBodyYaw = yawDegrees
        owner.renderHeadYaw = yawDegrees
        owner.renderPitch = 0f
        owner.limbSwing = limbSwing
        owner.limbAmount = min(limbAmount, 1f)
        owner.leftHanded = leftHanded
        owner.signals = PreviewTryOn.previewSignals()
        PetPose.shoulder(root, owner, PetPose.shoulderAnchor(asset.anchor, owner), 0f, 0f, 0f, asset.scale)
        return true
    }

    private fun frame(scene: PetScene, asset: PetAsset, colors: Map<String, Int>?, eye: Matrix4f, slim: Boolean): PetScene.Preview? {
        val signals = PreviewTryOn.previewSignals()
        val events = signals.events(PlayerSignals.READER_PETS) or PreviewTryOn.equipEvents(asset.id)
        return scene.framePreview(root, asset.archetype, signals, events, signals.flag(PlayerSignals.IS_IN_COMBAT), colors, eye, slim)
    }

    private fun eye(pose: Matrix4f, side: Float): Matrix4f {
        eye.set(pose)
        eye.translate(side, 0f, 0f)
        return eye
    }

    fun extent(pet: PetAsset): PetExtent? {
        val asset = PetAssets.current(pet)
        extents[asset]?.let { return it }
        val scene = asset.scene() ?: return null
        PetScene.root(probe, 0f, 0f, 0f, 0f, asset.scale)
        val signals = PreviewTryOn.previewSignals()
        val preview = scene.framePreview(probe, asset.archetype, signals, 0, false, colors(asset), null) ?: return null
        return scene.extent(preview)?.also { extents[asset] = it }
    }

    private fun side(asset: PetAsset, yawRadians: Float): Float {
        val extent = extent(asset) ?: return FALLBACK_SIDE
        return -(PLAYER_HALF_WIDTH + SIDE_GAP + extent.reach(yawRadians, 1f, 0f))
    }

    private fun pairFar(pet: PetAsset?): Float {
        val asset = pet?.let(PetAssets::current) ?: return 0f
        if (asset.archetype == PetArchetype.Shoulder) return 0f
        val extent = extent(asset) ?: return 0f
        var span = 0f
        for (turn in -1..1) {
            val yaw = FACING_CAMERA + turn * PAIR_TURN
            span = max(span, extent.reach(yaw, 1f, 0f) + extent.reach(yaw, -1f, 0f))
        }
        return PLAYER_HALF_WIDTH + SIDE_GAP + span
    }

    @JvmStatic
    fun pairShift(pet: PetAsset?): Float = max(0f, pairFar(pet) - PLAYER_HALF_WIDTH) / 2f

    private fun pairFit(pet: PetAsset?, width: Float): Float {
        val far = pairFar(pet)
        if (far <= 0f) return 1f
        return min(1f, width / (far + PLAYER_HALF_WIDTH + PAIR_MARGIN))
    }

    /**
     * Pixels per block for a preview `h` pixels tall whose player is `height` blocks tall, shrunk so a standing pet fits beside it.
     * [bottomFade] is the fraction of the preview's height that fades out at its bottom edge.
     */
    @JvmStatic
    fun pairScale(pet: PetAsset?, w: Int, h: Int, modelScale: Float, verticalAnchor: Float, height: Float, bottomFade: Float): Float {
        val base = h * modelScale
        val scale = base * pairFit(pet, w / base)
        if (pairFar(pet) <= 0f) return scale
        // a bust framing cuts the player at the waist, which hides a pet standing at their feet
        val head = h * verticalAnchor - base * height / 2f
        return min(scale, (h * (1f - bottomFade) - head) / height)
    }

    /** Screen y of the player's middle once [pairScale] shrank the preview from `h * modelScale`. */
    @JvmStatic
    fun pairCentre(h: Int, modelScale: Float, verticalAnchor: Float, height: Float, bottomFade: Float, scale: Float): Float {
        val base = h * modelScale
        val centre = h * verticalAnchor
        if (scale >= base || centre + base * height / 2f <= h * (1f - bottomFade)) return centre
        // shrinking about the middle would drop the head of a bust framing towards the bottom edge, so the head stays put
        return centre - (base - scale) * height / 2f
    }

    //? if >= 1.21.10 {
    private val draws = ArrayList<PreviewDraw>()
    private var used = 0

    private class PreviewDraw : SubmitNodeCollector.CustomGeometryRenderer {
        var preview: PetScene.Preview? = null
        var light = 0
        var skin = false

        override fun render(pose: Pose, buffer: VertexConsumer) {
            preview?.emit(pose, buffer, light, OverlayTexture.NO_OVERLAY, skin)
        }
    }

    @JvmStatic
    fun submit(
        pet: PetAsset,
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        light: Int,
        yawDegrees: Float,
        leftHanded: Boolean,
        limbSwing: Float,
        limbAmount: Float,
        skin: PreviewSkin,
    ) {
        val asset = PetAssets.current(pet)
        val scene = asset.scene() ?: return
        val seated = seat(asset, yawDegrees, leftHanded, limbSwing, limbAmount)
        val yaw = Math.toRadians(yawDegrees.toDouble()).toFloat()
        if (!seated) PetScene.root(root, 0f, 0f, 0f, yaw, asset.scale)
        val side = if (seated) 0f else side(asset, yaw)
        val colors = colors(asset)
        val preview = frame(scene, asset, colors, eye(poseStack.last().pose(), side), skin.slim) ?: return
        val texture = texture(asset, preview, colors) ?: return
        poseStack.pushPose()
        poseStack.translate(side, 0f, 0f)
        collector.submitCustomGeometry(poseStack, PetRenderHook.renderType(texture), nextDraw(preview, light))
        if (asset.ownerSkin) collector.submitCustomGeometry(poseStack, PetRenderHook.skinType(skin.texture), nextDraw(preview, light, skin = true))
        asset.glowTexture?.let { glow ->
            collector.submitCustomGeometry(poseStack, PetRenderHook.glowType(glow), nextDraw(preview, FULL_BRIGHT))
        }
        if (scene.hasEffects) CosmeticEffects.submitPreview(preview, preview.model, poseStack, collector)
        poseStack.popPose()
    }

    private fun nextDraw(preview: PetScene.Preview, light: Int, skin: Boolean = false): PreviewDraw {
        if (used >= draws.size) draws += PreviewDraw()
        val draw = draws[used]
        used = (used + 1) % MAX_PENDING
        draw.preview = preview
        draw.light = light
        draw.skin = skin
        return draw
    }

    private const val MAX_PENDING = 16
    //?}

    //? if > 1.8.9 && < 1.21.10 {
    /*@JvmStatic
    fun equipped(source: PlayerPreviewSource): PetAsset? = when (source) {
        is PlayerPreviewSource.Override -> source.pet
        PlayerPreviewSource.LocalLive -> CosmeticCatalog.localEquipped().equipped[BodySlot.Pet]?.let { PetAssets.get(it) }
    }

    @JvmStatic
    fun renderEquipped(source: PlayerPreviewSource, poseStack: PoseStack, buffers: MultiBufferSource, yawDegrees: Float, skin: PreviewSkin) {
        val asset = equipped(source) ?: return
        val leftHanded = source == PlayerPreviewSource.LocalLive && Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT
        render(asset, poseStack, buffers, yawDegrees, leftHanded, 0f, 0f, skin)
    }

    @JvmStatic
    fun render(
        pet: PetAsset,
        poseStack: PoseStack,
        buffers: MultiBufferSource,
        yawDegrees: Float,
        leftHanded: Boolean,
        limbSwing: Float,
        limbAmount: Float,
        skin: PreviewSkin,
    ) {
        val asset = PetAssets.current(pet)
        val scene = asset.scene() ?: return
        val seated = seat(asset, yawDegrees, leftHanded, limbSwing, limbAmount)
        val yaw = Math.toRadians(yawDegrees.toDouble()).toFloat()
        if (!seated) PetScene.root(root, 0f, 0f, 0f, yaw, asset.scale)
        val side = if (seated) 0f else side(asset, yaw)
        val colors = colors(asset)
        val preview = frame(scene, asset, colors, eye(poseStack.last().pose(), side), skin.slim) ?: return
        val texture = texture(asset, preview, colors) ?: return
        poseStack.pushPose()
        poseStack.translate(side, 0f, 0f)
        preview.emit(poseStack.last(), buffers.getBuffer(PetRenderHook.renderType(texture)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY)
        if (asset.ownerSkin) {
            preview.emit(poseStack.last(), buffers.getBuffer(PetRenderHook.skinType(skin.texture)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, skin = true)
        }
        asset.glowTexture?.let { glow ->
            preview.emit(poseStack.last(), buffers.getBuffer(PetRenderHook.glowType(glow)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY)
        }
        if (scene.hasEffects) CosmeticEffects.drawPreview(preview, preview.model, poseStack, buffers)
        poseStack.popPose()
    }
    *///?}

    //? if = 1.8.9 {
    /*private val poses = PoseStack()
    private val modelView = BufferUtils.createFloatBuffer(16)

    @JvmStatic
    fun draw(pet: PetAsset, yawDegrees: Float, skin: PreviewSkin) {
        val asset = PetAssets.current(pet)
        val scene = asset.scene() ?: return
        val seated = seat(asset, yawDegrees, false, 0f, 0f)
        val yaw = Math.toRadians(yawDegrees.toDouble()).toFloat()
        if (seated) {
            for (i in 4 until 12) root[i] = -root[i]
        } else {
            PetScene.guiRoot(root, yaw, asset.scale)
        }
        val side = if (seated) 0f else side(asset, yaw)
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelView)
        val colors = colors(asset)
        val preview = frame(scene, asset, colors, eye(Matrix4f(modelView).mul(poses.last().pose()), side), skin.slim) ?: return
        val texture = texture(asset, preview, colors) ?: return
        poses.pushPose()
        poses.translate(side, 0f, 0f)
        val pose = poses.last()
        VertexConsumer.draw(texture, PetTextures.isTranslucent(texture)) { buffer -> preview.emit(pose, buffer, FULL_BRIGHT, 0) }
        if (asset.ownerSkin) VertexConsumer.draw(skin.texture, true) { buffer -> preview.emit(pose, buffer, FULL_BRIGHT, 0, skin = true) }
        asset.glowTexture?.let { glow ->
            VertexConsumer.draw(glow, true, additive = true) { buffer -> preview.emit(pose, buffer, FULL_BRIGHT, 0) }
        }
        if (scene.hasEffects) CosmeticEffects.drawPreview(preview, Matrix4f(pose.pose()).mul(preview.model))
        poses.popPose()
    }
    *///?}
}
