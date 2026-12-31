package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Pose
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.client.particle.ItemPickupParticle
import net.minecraft.nbt.CompoundTag
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
//? if >= 26.4
//import net.minecraft.core.Holder
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.vehicle.VehicleEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
//?} else {
/*import net.minecraft.client.entity.particle.EntityPickupParticle
import net.minecraft.entity.ItemEntity
import net.minecraft.entity.vehicle.BoatEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.item.Items
import net.minecraft.resource.Identifier
*///?}
//? if >= 26.3
import net.minecraft.world.item.component.SwingAnimation
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

object LobbyClutch {
    private enum class Kind { WATER, BOAT }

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
    private const val ENTITY_REACH = 3.0
    private const val SIT_TICKS = 20
    private const val CROUCH_TICKS = 3
    private const val HURT_TICKS = 10
    private const val BOAT_DAMAGE = 10f
    private const val BOAT_BREAKS = 40f
    private const val PICKUP_REACH = 1.0
    private const val PICKUP_GIVE_UP = 40
    private const val WALK_SPEED = 0.2158
    private const val HOLD_TICKS = 10
    //? if > 1.8.9 {
    private const val BLOCK_REACH = 4.5
    private const val WATER_SINK = GRAVITY / 16.0
    private const val BOAT_HEIGHT = 0.5625
    private const val PUNCH_TICKS = 5
    //?} else {
    /*private const val BLOCK_REACH = 5.0
    private const val WATER_SINK = 0.02
    private const val BOAT_HEIGHT = 0.6
    private const val PUNCH_TICKS = 3
    private const val BOAT_ID = 0x434C5401
    private const val ITEM_ID = 0x434C5402
    *///?}

    private enum class Stage { FALLING, RIDING, PUNCHING, COLLECTING, HOLDING, LANDED, MISSED }

    private class Clutch(var kind: Kind, val avatar: LobbyAvatar, val level: ClientLevel, var x: Double, var z: Double, var y: Double, val ground: Double, val water: BlockPos, val camera: Vec3, val fallen: Double) {
        var yaw = avatar.yBodyRot
        var head = avatar.yHeadRot
        var placeTick = waterTick(y - water.y - WATER_TOP)
        var velocity = 0.0
        var tick = 0
        var stage = Stage.FALLING
        var stageTick = 0
        var pitchTarget = LOOK_DOWN
        var pitchSteps = TURN_TICKS
        var yawTarget = yaw
        var yawSteps = 0
        var replaced: BlockState? = null
        var boat: Entity? = null
        var item: ItemEntity? = null
    }

    private var clutch: Clutch? = null

    val avatar: LobbyAvatar? get() = clutch?.avatar

    fun start(level: ClientLevel, avatar: LobbyAvatar, from: Vec3, camera: Vec3): Boolean {
        val ground = LobbyEntrance.landing(level, from) ?: return false
        if (from.y - ground <= SAFE_FALL || ground != floor(ground)) return false
        val cell = LobbyCompat.blockAt(from.x, ground, from.z)
        val landing = level.getBlockState(cell)
        if (!landing.getCollisionShape(level, cell).isEmpty) return false
        val water = if (landing.isAir) cell else cell.above()
        if (!level.getBlockState(water).isAir) return false
        val c = Clutch(Kind.WATER, avatar, level, from.x, from.z, from.y, ground, water, camera, from.y - ground)
        if (LobbySky.mood.realm == LobbyRealm.NETHER) {
            c.kind = Kind.BOAT
            c.placeTick = boatTick(c) ?: return false
        }
        clutch = c
        //? if > 1.8.9 {
        hold(avatar, if (c.kind == Kind.BOAT) Items.OAK_BOAT else Items.WATER_BUCKET)
        //?} else {
        /*hold(avatar, if (c.kind == Kind.BOAT) Items.BOAT else Items.WATER_BUCKET)
        *///?}
        return true
    }

    fun tick(): Boolean {
        val c = clutch ?: return false
        c.tick++
        c.stageTick++
        turn(c)
        val going = when (c.kind) {
            Kind.WATER -> water(c)
            Kind.BOAT -> boat(c)
        }
        if (going) return true
        clutch = null
        return false
    }

    fun cancel() {
        val c = clutch ?: return
        clutch = null
        restore(c)
        if (c.avatar.vehicle != null) dismount(c.avatar)
        c.boat?.let { LobbyCompat.removeEntity(c.level, it) }
        c.item?.let { LobbyCompat.removeEntity(c.level, it) }
        c.avatar.stride(null)
        c.avatar.pose = Pose.STANDING
        hold(c.avatar, null)
        c.avatar.setXRot(0f)
        c.avatar.xRotO = 0f
    }

    private fun water(c: Clutch): Boolean {
        if (c.tick == c.placeTick) place(c)
        when (c.stage) {
            Stage.FALLING -> {
                fall(c)
                if (c.y <= c.ground) next(c, Stage.LANDED)
            }
            Stage.LANDED -> if (c.tick >= c.placeTick + USE_DELAY) {
                pickUp(c)
                next(c, Stage.HOLDING)
            }
            else -> {
                if (c.stageTick == 1) {
                    hold(c.avatar, null)
                    aim(c, 0f)
                }
                return c.stageTick < 1 + TURN_TICKS
            }
        }
        return true
    }

    private fun boat(c: Clutch): Boolean {
        when (c.stage) {
            Stage.FALLING -> {
                if (c.tick == c.placeTick && !placeBoat(c)) return miss(c)
                if (c.tick == c.placeTick + 1) {
                    if (!mount(c)) return miss(c)
                    next(c, Stage.RIDING)
                    aim(c, 0f)
                    return true
                }
                fall(c)
            }
            Stage.RIDING -> if (c.stageTick == SIT_TICKS) getOut(c)
            Stage.PUNCHING -> {
                if (c.stageTick == CROUCH_TICKS) c.avatar.pose = Pose.STANDING
                if (c.stageTick >= TURN_TICKS && (c.stageTick - TURN_TICKS) % PUNCH_TICKS == 0) punch(c)
                settle(c)
            }
            Stage.COLLECTING -> {
                settle(c)
                val item = c.item
                when {
                    item == null || !item.isAlive || c.stageTick >= PICKUP_GIVE_UP -> collect(c)
                    !touching(c.avatar, item) -> approach(c, item)
                    !item.hasPickUpDelay() -> collect(c)
                    else -> c.avatar.stride(null)
                }
            }
            Stage.HOLDING -> {
                settle(c)
                if (c.stageTick == HOLD_TICKS) {
                    hold(c.avatar, null)
                    aim(c, 0f)
                }
                return c.stageTick < HOLD_TICKS + TURN_TICKS
            }
            Stage.MISSED -> {
                fall(c)
                if (c.y > c.ground) return true
                LobbyEntrance.land(c.level, Vec3(c.x, c.ground, c.z), c.fallen)
                return false
            }
            Stage.LANDED -> return false
        }
        return true
    }

    private fun next(c: Clutch, stage: Stage) {
        c.stage = stage
        c.stageTick = 0
    }

    private fun miss(c: Clutch): Boolean {
        c.boat?.let { LobbyCompat.removeEntity(c.level, it) }
        c.boat = null
        hold(c.avatar, null)
        next(c, Stage.MISSED)
        fall(c)
        return true
    }

    private fun heights(c: Clutch): List<Double> {
        val ys = arrayListOf(c.y)
        var y = c.y
        var velocity = 0.0
        while (y > c.ground) {
            y = (y + velocity).coerceAtLeast(c.ground)
            velocity = (velocity - GRAVITY) * DRAG
            ys += y
        }
        return ys
    }

    private fun boatTick(c: Clutch): Int? {
        val ys = heights(c)
        val top = c.ground + BOAT_HEIGHT
        val eye = c.avatar.eyeHeight.toDouble()
        for (tick in ys.size - 1 downTo 2) {
            val mountY = ys[tick - 1]
            if (mountY <= top || mountY + eye - top > ENTITY_REACH) continue
            if (ys[tick - 2] + eye - c.ground > BLOCK_REACH) continue
            return tick - 1
        }
        return null
    }

    private fun landingTick(height: Double, from: Double = 0.0): Int {
        var y = height
        var velocity = from
        var tick = 0
        while (true) {
            tick++
            if (y + velocity <= 0.0) return tick
            y += velocity
            velocity = (velocity - GRAVITY) * DRAG
        }
    }

    private fun waterTick(height: Double, from: Double = 0.0): Int = maxOf(1, landingTick(height, from) - 1)

    private fun fall(c: Clutch) {
        val wet = c.replaced != null && c.y < c.water.y + WATER_TOP
        c.y = (c.y + c.velocity).coerceAtLeast(c.ground)
        c.velocity = if (wet) c.velocity * WATER_DRAG - WATER_SINK else (c.velocity - GRAVITY) * DRAG
        c.avatar.place(Vec3(c.x, c.y, c.z), c.yaw)
        c.avatar.yHeadRot = c.head
    }

    private fun settle(c: Clutch) {
        if (c.boat == null && c.y > c.ground) fall(c)
    }

    private fun aim(c: Clutch, pitch: Float, yaw: Float? = null) {
        c.pitchTarget = pitch
        c.pitchSteps = TURN_TICKS
        if (yaw == null) return
        c.yawTarget = yaw
        c.yawSteps = TURN_TICKS
    }

    private fun turn(c: Clutch) {
        val avatar = c.avatar
        if (c.pitchSteps > 0) {
            avatar.setXRot(avatar.xRot + (c.pitchTarget - avatar.xRot) / c.pitchSteps)
            c.pitchSteps--
        }
        if (c.yawSteps > 0) {
            c.yaw += Mth.wrapDegrees(c.yawTarget - c.yaw) / c.yawSteps
            c.head += Mth.wrapDegrees(c.yawTarget - c.head) / c.yawSteps
            c.yawSteps--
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

    private fun placeBoat(c: Clutch): Boolean {
        //? if > 1.8.9 {
        val tag = CompoundTag()
        //? if >= 1.21.2 {
        tag.putString("id", "minecraft:oak_boat")
        //?} else {
        /*tag.putString("id", "minecraft:boat")
        *///?}
        val boat = LobbyEntities.create(c.level, tag) ?: return false
        LobbyCompat.snapEntity(boat, Vec3(c.x, c.ground, c.z), c.avatar.yRot)
        if (!c.level.noCollision(boat, boat.boundingBox)) return false
        LobbyEntities.enter(c.level, boat)
        if (c.level.getEntity(boat.id) !== boat) return false
        swing(c.avatar)
        //?} else {
        /*val cell = LobbyCompat.blockAt(c.x, c.ground - 1.0, c.z)
        val boat = BoatEntity(c.level, cell.x + 0.5, cell.y + 1.0, cell.z + 0.5)
        boat.yaw = (((floor(c.avatar.yaw * 4.0 / 360.0 + 0.5).toInt()) and 3) - 1) * 90f
        if (c.level.getCollisions(boat, boat.shape.grown(-0.1, -0.1, -0.1)).isNotEmpty()) return false
        boat.id = BOAT_ID
        c.level.forceEntity(boat.id, boat)
        *///?}
        c.boat = boat
        hold(c.avatar, null)
        return true
    }

    private fun mount(c: Clutch): Boolean {
        val boat = c.boat ?: return false
        c.avatar.startRiding(boat)
        if (c.avatar.vehicle !== boat) return false
        swing(c.avatar)
        return true
    }

    private fun dismount(avatar: LobbyAvatar) {
        //? if > 1.8.9 {
        val spot = avatar.vehicle?.getDismountLocationForPassenger(avatar)
        avatar.stopRiding()
        spot?.let { avatar.place(it, avatar.yBodyRot) }
        //?} else {
        /*val boat = avatar.vehicle
        avatar.startRiding(null)
        boat?.let { avatar.place(Vec3(it.x, it.y + it.height, it.z), avatar.yBodyRot) }
        *///?}
    }

    private fun getOut(c: Clutch) {
        val boat = c.boat ?: return
        dismount(c.avatar)
        c.x = c.avatar.x
        c.y = c.avatar.y
        c.z = c.avatar.z
        c.velocity = 0.0
        c.avatar.pose = Pose.CROUCHING
        next(c, Stage.PUNCHING)
        val eye = c.avatar.eyeHeight.toDouble()
        val dx = boat.x - c.x
        val dz = boat.z - c.z
        val dy = boat.y + BOAT_HEIGHT / 2.0 - (c.y + eye)
        val yaw = (Math.toDegrees(atan2(dz, dx)) - 90.0).toFloat()
        val pitch = (-Math.toDegrees(atan2(dy, sqrt(dx * dx + dz * dz)))).toFloat()
        aim(c, pitch, yaw)
    }

    private fun punch(c: Clutch) {
        val boat = c.boat ?: return
        //? if > 1.8.9 {
        swing(c.avatar)
        sound(c, SoundEvents.PLAYER_ATTACK_STRONG)
        boat as VehicleEntity
        boat.setHurtDir(-boat.hurtDir)
        boat.setHurtTime(HURT_TICKS)
        boat.setDamage(boat.damage + BOAT_DAMAGE)
        if (boat.damage <= BOAT_BREAKS) return
        LobbyCompat.removeEntity(c.level, boat)
        val item = ItemEntity(c.level, boat.x, boat.y, boat.z, ItemStack(Items.OAK_BOAT))
        item.setDefaultPickUpDelay()
        LobbyEntities.enter(c.level, item)
        //?} else {
        /*c.avatar.swingArm()
        boat as BoatEntity
        boat.setDamagedSwingDirection(-boat.damagedSwingDirection)
        boat.setDamagedTimer(HURT_TICKS)
        boat.setDamage(boat.damage + BOAT_DAMAGE)
        if (boat.damage <= BOAT_BREAKS) return
        LobbyCompat.removeEntity(c.level, boat)
        val item = ItemEntity(c.level, boat.x, boat.y, boat.z, ItemStack(Items.BOAT))
        item.setDefaultPickUpDelay()
        item.id = ITEM_ID
        c.level.forceEntity(item.id, item)
        *///?}
        c.boat = null
        c.item = item
        next(c, Stage.COLLECTING)
    }

    private fun touching(avatar: LobbyAvatar, item: ItemEntity): Boolean {
        //? if > 1.8.9 {
        val reach = avatar.bbWidth / 2.0 + PICKUP_REACH + item.bbWidth / 2.0
        //?} else {
        /*val reach = avatar.width / 2.0 + PICKUP_REACH + item.width / 2.0
        *///?}
        return abs(item.x - avatar.x) <= reach && abs(item.z - avatar.z) <= reach &&
            item.y + item.bbHeight >= avatar.y - PICKUP_REACH / 2.0 && item.y <= avatar.y + avatar.bbHeight + PICKUP_REACH / 2.0
    }

    private fun approach(c: Clutch, item: ItemEntity) {
        val dx = item.x - c.avatar.x
        val dz = item.z - c.avatar.z
        val distance = sqrt(dx * dx + dz * dz)
        if (distance < 1.0E-3) return
        val step = Vec3(dx / distance * WALK_SPEED, 0.0, dz / distance * WALK_SPEED)
        c.avatar.walk(step)
        c.avatar.stride(step)
        c.x = c.avatar.x
        c.z = c.avatar.z
        c.yawTarget = (Math.toDegrees(atan2(dz, dx)) - 90.0).toFloat()
        c.yawSteps = TURN_TICKS
    }

    private fun collect(c: Clutch) {
        c.avatar.stride(null)
        val item = c.item
        c.item = null
        if (item != null && item.isAlive) {
            val mc = Minecraft.getInstance()
            if (LobbyScene.particlesAllowed()) {
                //? if >= 1.21.10 {
                mc.particleEngine.add(ItemPickupParticle(c.level, mc.entityRenderDispatcher.extractEntity(item, 1f), c.avatar, item.deltaMovement))
                //?} elif > 1.8.9 {
                /*mc.particleEngine.add(ItemPickupParticle(mc.entityRenderDispatcher, mc.renderBuffers(), c.level, item, c.avatar))
                *///?} else {
                /*mc.particleEngine.add(EntityPickupParticle(c.level, item, c.avatar, 0.5f))
                *///?}
            }
            val pitch = ((Random.nextFloat() - Random.nextFloat()) * 0.7f + 1f) * 2f
            //? if > 1.8.9 {
            sound(c, SoundEvents.ITEM_PICKUP, 0.2f, pitch)
            //?} else {
            /*sound(c, "random.pop", 0.2f, pitch)
            *///?}
            LobbyCompat.removeEntity(c.level, item)
        }
        //? if > 1.8.9 {
        hold(c.avatar, Items.OAK_BOAT)
        //?} else {
        /*hold(c.avatar, Items.BOAT)
        *///?}
        next(c, Stage.HOLDING)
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
    //?} else {
    /*private fun sound(c: Clutch, name: String, volume: Float = 1f, pitch: Float = 1f) {
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier(name), pitch, volume * hearing(c)))
    }
    *///?}
}
