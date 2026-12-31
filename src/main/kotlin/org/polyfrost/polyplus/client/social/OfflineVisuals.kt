package org.polyfrost.polyplus.client.social

//? if >= 26.3 {
import net.minecraft.client.Minecraft
import net.minecraft.util.Mth
import net.minecraft.util.Util
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.alchemy.Potions
import net.minecraft.world.entity.player.Player
//?}
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus

class OfflineVisualsMachine {
    enum class Phase { Normal, DrinkingPotion, Invisible, DrinkingMilk }

    var phase = Phase.Normal
        private set
    var ticksLeft = 0
        private set

    private var pending: Boolean? = null

    val isDrinking get() = phase == Phase.DrinkingPotion || phase == Phase.DrinkingMilk
    val looksOffline get() = phase == Phase.Invisible || phase == Phase.DrinkingMilk
    val ticksUsed get() = if (isDrinking) DRINK_TICKS - ticksLeft else 0

    fun requested(offline: Boolean) {
        pending = offline
    }

    fun tick(hasPlayer: Boolean, screenOpen: Boolean, steadyOffline: Boolean) {
        if (!hasPlayer) {
            pending = null
            settle(steadyOffline)
            return
        }
        // A failed request reverts the status flow; drop the stale pick so no drink plays for it.
        if (pending != null && pending != steadyOffline) pending = null

        if (isDrinking && --ticksLeft <= 0) {
            settle(phase == Phase.DrinkingPotion)
        }

        val target = pending
        if (target != null) {
            if (screenOpen) return
            pending = null
            if (target == looksOffline) settle(target) else startDrink(target)
            return
        }

        if (!isDrinking && looksOffline != steadyOffline) settle(steadyOffline)
    }

    private fun startDrink(offline: Boolean) {
        phase = if (offline) Phase.DrinkingPotion else Phase.DrinkingMilk
        ticksLeft = DRINK_TICKS
    }

    private fun settle(offline: Boolean) {
        phase = if (offline) Phase.Invisible else Phase.Normal
        ticksLeft = 0
    }

    companion object {
        const val DRINK_TICKS = 20
    }
}

object OfflineVisuals {
    private const val SOUND_INTERVAL = 4
    private const val PARTICLE_INTERVAL = 3
    private const val LOBBY_GRACE_NANOS = 500_000_000L

    val machine = OfflineVisualsMachine()

    @Volatile
    private var lobbyTickedNanos = Long.MIN_VALUE / 2

    // Only picks made while the 3D lobby is running animate; anything else snaps when the lobby next shows.
    fun requested(status: PlayerStatus) {
        if (System.nanoTime() - lobbyTickedNanos <= LOBBY_GRACE_NANOS) machine.requested(status == PlayerStatus.Offline)
    }

    //? if >= 26.3 {
    private const val FADE_SECONDS = 0.35
    private const val ARM_SECONDS = 0.3
    // Same alpha vanilla uses for translucent invisible teammates.
    private const val TRANSLUCENT_ALPHA = 0x26

    private val potionStack: ItemStack by lazy { PotionContents.createItemStack(Items.POTION, Potions.INVISIBILITY) }
    private val milkStack: ItemStack by lazy { ItemStack(Items.MILK_BUCKET) }
    private val particle: ParticleOptions by lazy {
        MobEffects.INVISIBILITY.value().createParticleOptions(MobEffectInstance(MobEffects.INVISIBILITY, 600))
    }
    private var tickCount = 0
    // The lobby's own avatar for you; set while the 3D lobby is ticking.
    private var lobbyAvatar: Player? = null
    private var wardrobeView = false

    private val seeThrough = RealTimeEase(FADE_SECONDS)
    private val arm = RealTimeEase(ARM_SECONDS)
    private var heldDrink: ItemStack = ItemStack.EMPTY

    // Eases in wall-clock time so it stays smooth whatever the tick or frame rate.
    private class RealTimeEase(private val seconds: Double) {
        private var value = 0.0
        private var last = 0L

        fun toward(target: Double): Float {
            val now = Util.getNanos()
            val step = if (last == 0L) 1.0 else (now - last) / 1_000_000_000.0 / seconds
            last = now
            value = if (value < target) minOf(target, value + step) else maxOf(target, value - step)
            return (value * value * (3.0 - 2.0 * value)).toFloat()
        }
    }

    // Your lobby avatar, but only while its level is the one being rendered, so world players never match.
    private fun shownAvatar(): Player? = lobbyAvatar?.takeIf { it.level() === Minecraft.getInstance().level }

    @JvmStatic
    fun isLocalPlayer(entity: Any?): Boolean = entity != null && entity === shownAvatar()

    @JvmStatic
    fun isLocalPlayerId(id: Int): Boolean = shownAvatar()?.id == id

    // 0 = fully opaque, 1 = fully see-through; fades between the two.
    @JvmStatic
    fun seeThroughAmount(): Float = seeThrough.toward(if (machine.looksOffline && !wardrobeView) 1.0 else 0.0)

    @JvmStatic
    fun isTranslucent(): Boolean = seeThroughAmount() > 0f

    @JvmStatic
    fun translucentTint(): Int {
        val alpha = Mth.lerp(seeThroughAmount(), 255f, TRANSLUCENT_ALPHA.toFloat()).toInt()
        return (alpha shl 24) or 0xFFFFFF
    }

    @JvmStatic
    fun isDrinking(): Boolean = machine.isDrinking

    // How far the drinking arm is raised; eases up at the start and back down after the last sip.
    @JvmStatic
    fun armAmount(): Float {
        if (machine.isDrinking) heldDrink = drinkStack()
        val amount = arm.toward(if (machine.isDrinking) 1.0 else 0.0)
        if (amount <= 0f) heldDrink = ItemStack.EMPTY
        return amount
    }

    // The bottle or bucket stays in hand while the arm lowers.
    @JvmStatic
    fun heldDrinkStack(): ItemStack = heldDrink

    @JvmStatic
    fun drinkStack(): ItemStack = when (machine.phase) {
        OfflineVisualsMachine.Phase.DrinkingPotion -> potionStack
        OfflineVisualsMachine.Phase.DrinkingMilk -> milkStack
        else -> ItemStack.EMPTY
    }

    @JvmStatic
    fun ticksUsing(): Int = machine.ticksUsed

    // Called from the 3D lobby's tick (inside its level swap) with your lobby avatar, or null while it's hidden.
    // `clear` is true only on the bare lobby view with every menu, panel and camera move finished.
    @JvmStatic
    // `standing` is false while the avatar hasn't run into its spot yet (e.g. right after switching lobbies).
    fun tickLobby(avatar: Player?, clear: Boolean, wardrobe: Boolean, standing: Boolean) {
        lobbyTickedNanos = System.nanoTime()
        lobbyAvatar = avatar
        wardrobeView = wardrobe
        machine.tick(avatar != null, !clear, steadyOffline())
        if (avatar != null) effects(avatar, standing)
    }

    private fun steadyOffline() = PlayerStatusRepository.status.value == PlayerStatus.Offline

    private fun effects(player: Player, standing: Boolean) {
        tickCount++
        if (machine.isDrinking && machine.ticksLeft % SOUND_INTERVAL == 0) playDrinkSound(player)
        val showParticles = standing && machine.phase == OfflineVisualsMachine.Phase.Invisible && !wardrobeView
        if (showParticles && tickCount % PARTICLE_INTERVAL == 0) spawnParticle(player)
    }

    private fun playDrinkSound(player: Player) {
        val pitch = 0.9f + player.random.nextFloat() * 0.1f
        player.level().playLocalSound(player.x, player.y, player.z, SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.5f, pitch, false)
    }

    private fun spawnParticle(player: Player) {
        val box = player.boundingBox
        val random = player.random
        val x = box.minX + random.nextDouble() * box.xsize
        val y = box.minY + random.nextDouble() * box.ysize
        val z = box.minZ + random.nextDouble() * box.zsize
        player.level().addParticle(particle, x, y, z, 1.0, 1.0, 1.0)
    }
    //?}
}
