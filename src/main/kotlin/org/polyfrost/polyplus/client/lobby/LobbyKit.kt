package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
//?} else {
/*import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.resource.Identifier
*///?}
//? if >= 26.3
import net.minecraft.world.item.component.SwingAnimation
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.floor
import kotlin.random.Random

internal object LobbyKit {
    private const val REACT_FLAGS = 1 or 2
    private const val GRAVITY = 0.08
    private const val DRAG = 0.98
    private const val SPLASH_VOLUME = 0.2
    private const val HIGH_SPEED_SPLASH = 0.25f
    private const val SPLASH_PARTICLES = 13
    private const val WIDTH = 0.6

    enum class Cue(val legacy: String?, val volume: Float) {
        BUCKET_EMPTY("game.neutral.swim.splash", 0.5f),
        BUCKET_FILL("game.neutral.swim", 0.5f),
        EAT("random.eat", 0.8f),
        BURP("random.burp", 0.5f),
        FELL("game.player.hurt", 0.7f),
    }

    fun play(cue: Cue) {
        //? if > 1.8.9 {
        //? if >= 1.21.4 {
        val chew = SoundEvents.GENERIC_EAT.value()
        //?} else {
        /*val chew = SoundEvents.GENERIC_EAT
        *///?}
        val event = when (cue) {
            Cue.BUCKET_EMPTY -> SoundEvents.BUCKET_EMPTY
            Cue.BUCKET_FILL -> SoundEvents.BUCKET_FILL
            Cue.EAT -> chew
            Cue.BURP -> SoundEvents.PLAYER_BURP
            Cue.FELL -> SoundEvents.PLAYER_HURT
        }
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(event, 1f, cue.volume))
        //?} else {
        /*val name = cue.legacy ?: return
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier(name), 1f, cue.volume))
        *///?}
    }

    //? if > 1.8.9 {
    fun emit(event: SoundEvent, volume: Float, pitch: Float) {
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(event, pitch, volume))
    }
    //?}

    fun splash(level: ClientLevel, at: Vec3, fall: Double) {
        var speed = 0.0
        var fallen = 0.0
        while (fallen < fall) {
            speed = (speed + GRAVITY) * DRAG
            fallen += speed
        }
        val volume = minOf(1.0, speed * SPLASH_VOLUME).toFloat()
        val pitch = 1f + (Random.nextFloat() - Random.nextFloat()) * 0.4f
        //? if > 1.8.9 {
        val event = if (volume < HIGH_SPEED_SPLASH) SoundEvents.PLAYER_SPLASH else SoundEvents.PLAYER_SPLASH_HIGH_SPEED
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(event, pitch, volume))
        val surface = floor(at.y) + 1.0
        for (kind in listOf(ParticleTypes.BUBBLE, ParticleTypes.SPLASH)) {
            repeat(SPLASH_PARTICLES) {
                val x = at.x + (Random.nextDouble() * 2.0 - 1.0) * WIDTH
                val z = at.z + (Random.nextDouble() * 2.0 - 1.0) * WIDTH
                val sink = if (kind == ParticleTypes.BUBBLE) Random.nextDouble() * 0.2 else 0.0
                level.addParticle(kind, x, surface, z, 0.0, -speed - sink, 0.0)
            }
        }
        //?} else {
        /*Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier("game.neutral.swim.splash"), pitch, volume))
        *///?}
    }

    /** Like [set], but lets the neighbours respond: grass goes snowy, plants lose their support */
    fun react(level: ClientLevel, pos: BlockPos, state: BlockState) {
        level.setBlock(pos, state, REACT_FLAGS)
        //? if > 1.8.9
        LobbyCompat.drainLight(level)
    }

    /** The burst and sound of something getting broken by what is placed over it */
    fun wash(level: ClientLevel, pos: BlockPos, state: BlockState) {
        //? if > 1.8.9 {
        level.addDestroyBlockEffect(pos, state)
        val type = state.soundType
        emit(type.breakSound, (type.volume + 1f) / 2f, type.pitch * 0.8f)
        //?}
    }

    fun placed(state: BlockState) {
        //? if > 1.8.9 {
        val type = state.soundType
        emit(type.placeSound, (type.volume + 1f) / 2f, type.pitch * 0.8f)
        //?}
    }

    fun item(state: BlockState): ItemStack? {
        //? if > 1.8.9 {
        return ItemStack(state.block.asItem()).takeUnless { it.isEmpty }
        //?} else {
        /*return Item.byBlock(state.block)?.let { ItemStack(it, 1, state.block.getMetadataFromState(state)) }
        *///?}
    }

    fun swing(avatar: LobbyAvatar) {
        //? if >= 26.3 {
        avatar.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false)
        //?} elif > 1.8.9 {
        /*avatar.swing(InteractionHand.MAIN_HAND)
        *///?} else {
        /*avatar.swingArm()
        *///?}
    }
}
