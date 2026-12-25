package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Pose
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
//? if >= 26.4
//import net.minecraft.core.Holder
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
//?} else {
/*import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.item.Items
*///?}
//? if >= 26.3
import net.minecraft.world.item.component.SwingAnimation
import kotlin.math.floor

object LobbyClutch {
    private const val SAFE_FALL = 3.0
    private const val GRAVITY = 0.08
    private const val DRAG = 0.98
    private const val WATER_DRAG = 0.8
    private const val WATER_TOP = 8.0 / 9.0
    private const val LOOK_DOWN = 90f
    private const val TURN_TICKS = 3
    private const val USE_DELAY = 4
    private const val HEARING = 16.0
    private const val FLAGS = 2 or 16
    //? if > 1.8.9 {
    private const val WATER_SINK = GRAVITY / 16.0
    //?} else {
    /*private const val WATER_SINK = 0.02
    *///?}

    private class Clutch(val avatar: LobbyAvatar, val level: ClientLevel, val x: Double, val z: Double, var y: Double, val ground: Double, val water: BlockPos, val camera: Vec3) {
        val yaw = avatar.yBodyRot
        val head = avatar.yHeadRot
        val placeTick = maxOf(1, landingTick(y - water.y - WATER_TOP) - 1)
        var velocity = 0.0
        var tick = 0
        var landedTick = -1
        var turnedTick = -1
        var pitchTarget = LOOK_DOWN
        var pitchSteps = TURN_TICKS
        var replaced: BlockState? = null
    }

    private var clutch: Clutch? = null

    val avatar: LobbyAvatar? get() = clutch?.avatar

    fun start(level: ClientLevel, avatar: LobbyAvatar, from: Vec3, camera: Vec3): Boolean {
        if (LobbySky.mood.realm == LobbyRealm.NETHER) return false
        val ground = LobbyEntrance.landing(level, from) ?: return false
        if (from.y - ground <= SAFE_FALL || ground != floor(ground)) return false
        val cell = LobbyCompat.blockAt(from.x, ground, from.z)
        val landing = level.getBlockState(cell)
        if (!landing.getCollisionShape(level, cell).isEmpty) return false
        val water = if (landing.isAir) cell else cell.above()
        if (!level.getBlockState(water).isAir) return false
        clutch = Clutch(avatar, level, from.x, from.z, from.y, ground, water, camera)
        hold(avatar, Items.WATER_BUCKET)
        return true
    }

    fun tick(): Boolean {
        val c = clutch ?: return false
        c.tick++
        turn(c)
        if (c.tick == c.placeTick) place(c)
        when {
            c.landedTick < 0 -> {
                fall(c)
                if (c.y <= c.ground) c.landedTick = c.tick
            }
            c.turnedTick < 0 -> if (c.tick >= maxOf(c.landedTick, c.placeTick + USE_DELAY)) {
                pickUp(c)
                c.turnedTick = c.tick
            }
            c.tick == c.turnedTick + 1 -> {
                hold(c.avatar, null)
                aim(c, 0f)
            }
            c.tick > c.turnedTick + TURN_TICKS -> {
                clutch = null
                return false
            }
        }
        return true
    }

    fun cancel() {
        val c = clutch ?: return
        clutch = null
        restore(c)
        c.avatar.pose = Pose.STANDING
        hold(c.avatar, null)
        c.avatar.setXRot(0f)
        c.avatar.xRotO = 0f
    }

    private fun landingTick(height: Double): Int {
        var y = height
        var velocity = 0.0
        var tick = 0
        while (true) {
            tick++
            if (y + velocity <= 0.0) return tick
            y += velocity
            velocity = (velocity - GRAVITY) * DRAG
        }
    }

    private fun fall(c: Clutch) {
        val wet = c.replaced != null && c.y < c.water.y + WATER_TOP
        c.y = (c.y + c.velocity).coerceAtLeast(c.ground)
        c.velocity = if (wet) c.velocity * WATER_DRAG - WATER_SINK else (c.velocity - GRAVITY) * DRAG
        c.avatar.place(Vec3(c.x, c.y, c.z), c.yaw)
        c.avatar.yHeadRot = c.head
    }

    private fun aim(c: Clutch, pitch: Float) {
        c.pitchTarget = pitch
        c.pitchSteps = TURN_TICKS
    }

    private fun turn(c: Clutch) {
        val avatar = c.avatar
        if (c.pitchSteps > 0) {
            avatar.setXRot(avatar.xRot + (c.pitchTarget - avatar.xRot) / c.pitchSteps)
            c.pitchSteps--
        }
        avatar.yRot = c.yaw
        avatar.yBodyRot = c.yaw
        avatar.yHeadRot = c.head
    }

    private fun place(c: Clutch) {
        c.replaced = c.level.getBlockState(c.water)
        c.level.setBlock(c.water, Blocks.WATER.defaultBlockState(), FLAGS)
        hold(c.avatar, Items.BUCKET)
        swing(c.avatar)
        //? if > 1.8.9
        sound(c, SoundEvents.BUCKET_EMPTY)
    }

    private fun pickUp(c: Clutch) {
        restore(c)
        hold(c.avatar, Items.WATER_BUCKET)
        swing(c.avatar)
        //? if > 1.8.9
        sound(c, SoundEvents.BUCKET_FILL)
    }

    private fun restore(c: Clutch) {
        val replaced = c.replaced ?: return
        c.replaced = null
        if (c.level.getBlockState(c.water).block === Blocks.WATER) c.level.setBlock(c.water, replaced, FLAGS)
    }

    private fun hold(avatar: LobbyAvatar, item: Item?) {
        //? if > 1.8.9 {
        avatar.setItemInHand(InteractionHand.MAIN_HAND, item?.let(::ItemStack) ?: ItemStack.EMPTY)
        //?} else {
        /*avatar.inventory.items[avatar.inventory.selectedSlot] = item?.let(::ItemStack)
        *///?}
    }

    private fun swing(avatar: LobbyAvatar) {
        //? if >= 26.3 {
        avatar.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false)
        //?} elif > 1.8.9 {
        /*avatar.swing(InteractionHand.MAIN_HAND)
        *///?}
    }

    private fun hearing(c: Clutch): Float = (1.0 - c.camera.distanceTo(Vec3(c.x, c.ground, c.z)) / HEARING).coerceAtLeast(0.0).toFloat()

    //? if > 1.8.9 {
    private fun sound(c: Clutch, event: SoundEvent, volume: Float = 1f, pitch: Float = 1f) {
        //~ if >= 26.4 'event' -> 'Holder.direct(event)'
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(event, pitch, volume * hearing(c)))
    }
    //?}
}
