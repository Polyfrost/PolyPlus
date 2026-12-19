package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.core.SectionPos
import net.minecraft.sounds.SoundEvents
//? if >= 26.4
import net.minecraft.core.Holder
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.shapes.CollisionContext
//?} else {
/*import net.minecraft.resources.Identifier
import net.minecraft.world.phys.HitResult as VanillaHitResult
*///?}
import kotlin.math.abs

object LobbyLights {
    private const val REACH = 96.0
    private const val AIM_STEPS = 3
    private const val MIN_DETERMINANT = 1.0e-9
    private const val CLICK_VOLUME = 0.3f
    private const val ON_PITCH = 0.6f
    private const val OFF_PITCH = 0.5f

    //? if > 1.8.9
    private const val FLAGS = 2 or 16

    private val off = HashSet<Long>()
    private var level: ClientLevel? = null
    private var engine: Any? = null
    private var projector: LobbyScene.Projector? = null
    private var eye = Vec3(0.0, 0.0, 0.0)
    private var look = Vec3(0.0, 0.0, 1.0)
    private var right = Vec3(-1.0, 0.0, 0.0)
    private var pending: BlockPos? = null

    private fun ready(): Boolean = LobbyScene.showing() && LobbyScene.revealStarted() && !LobbyScene.introPlaying() && !LobbyWardrobe.open

    @JvmStatic
    fun emission(owner: Any, pos: Long, original: Int): Int = if (original > 0 && owner === engine && off.isNotEmpty() && pos in off) 0 else original

    internal fun sight(level: ClientLevel, projector: LobbyScene.Projector, eye: Vec3, look: Vec3, right: Vec3) {
        if (level !== this.level) {
            reset()
            this.level = level
            engine = owner(level)
        }
        this.projector = projector
        this.eye = eye
        this.look = look
        this.right = right
    }

    fun click(x: Double, y: Double): Boolean {
        val level = level ?: return false
        if (!ready() || !LobbyScene.isSceneLevel(level)) return false
        val direction = aim(x * 2.0 - 1.0, 1.0 - y * 2.0) ?: return false
        val pos = target(level, eye, eye.add(direction.x * REACH, direction.y * REACH, direction.z * REACH)) ?: return false
        if (LobbyScene.unrevealed(pos.x, pos.z)) return false
        val lighting = pos.asLong() in off
        if (!lighting && level.getBlockState(pos).lightEmission <= 0) return false
        pending = pos
        sound(lighting)
        return true
    }

    fun tick(level: ClientLevel) {
        val pos = pending ?: return
        pending = null
        if (level !== this.level) return
        val key = pos.asLong()
        val lighting = key in off
        if (lighting) off -= key else off += key
        //? if > 1.8.9
        light(level, pos, lighting)
        relight(level, pos)
    }

    fun reset() {
        off.clear()
        level = null
        engine = null
        projector = null
        pending = null
    }

    private fun aim(ndcX: Double, ndcY: Double): Vec3? {
        val projector = projector ?: return null
        val up = right.cross(look)
        if (!project(projector, 0.0, 0.0, up)) return null
        val centerX = projector.x
        val centerY = projector.y
        if (!project(projector, 1.0, 0.0, up)) return null
        val acrossX = projector.x - centerX
        val acrossY = projector.y - centerY
        if (!project(projector, 0.0, 1.0, up)) return null
        val upX = projector.x - centerX
        val upY = projector.y - centerY
        val determinant = acrossX * upY - upX * acrossY
        if (abs(determinant) < MIN_DETERMINANT) return null
        var a = 0.0
        var b = 0.0
        var seenX = centerX
        var seenY = centerY
        repeat(AIM_STEPS) {
            val errorX = ndcX - seenX
            val errorY = ndcY - seenY
            a += (errorX * upY - upX * errorY) / determinant
            b += (acrossX * errorY - errorX * acrossY) / determinant
            if (!project(projector, a, b, up)) return null
            seenX = projector.x
            seenY = projector.y
        }
        return Vec3(look.x + right.x * a + up.x * b, look.y + right.y * a + up.y * b, look.z + right.z * a + up.z * b)
    }

    private fun project(projector: LobbyScene.Projector, a: Double, b: Double, up: Vec3): Boolean {
        projector.project(
            eye.x + look.x + right.x * a + up.x * b,
            eye.y + look.y + right.y * a + up.y * b,
            eye.z + look.z + right.z * a + up.z * b,
        )
        return projector.x.isFinite() && projector.y.isFinite()
    }

    private fun sound(lighting: Boolean) {
        val pitch = if (lighting) ON_PITCH else OFF_PITCH
        //? if > 1.8.9 {
        //~ if >= 26.4 'SoundEvents.LEVER_CLICK' -> 'Holder.direct(SoundEvents.LEVER_CLICK)'
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.LEVER_CLICK), pitch, CLICK_VOLUME))
        //?} else {
        /*Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier.fromNamespaceAndPath("random.click"), pitch, CLICK_VOLUME))
        *///?}
    }

    //? if > 1.8.9 {
    private fun owner(level: ClientLevel): Any = level.lightEngine.getLayerListener(LightLayer.BLOCK)

    private fun target(level: ClientLevel, from: Vec3, to: Vec3): BlockPos? {
        val hit = level.clip(ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()))
        return if (hit.type == HitResult.Type.BLOCK) hit.blockPos else null
    }

    private fun light(level: ClientLevel, pos: BlockPos, lighting: Boolean) {
        val state = level.getBlockState(pos)
        if (!state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT) == lighting) return
        level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lighting), FLAGS)
    }

    private fun relight(level: ClientLevel, pos: BlockPos) {
        level.lightEngine.checkBlock(pos)
        LobbyCompat.drainLight(level)
        level.setSectionDirtyWithNeighbors(SectionPos.blockToSectionCoord(pos.x), SectionPos.blockToSectionCoord(pos.y), SectionPos.blockToSectionCoord(pos.z))
    }
    //?} else {
    /*private fun owner(level: ClientLevel): Any = level

    private fun target(level: ClientLevel, from: Vec3, to: Vec3): BlockPos? {
        val hit = level.rayTrace(from, to) ?: return null
        return if (hit.type == VanillaHitResult.Type.BLOCK) hit.pos else null
    }

    private fun relight(level: ClientLevel, pos: BlockPos) {
        level.checkLight(pos)
    }
    *///?}
}
