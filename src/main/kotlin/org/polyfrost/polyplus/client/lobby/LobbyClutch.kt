package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
//? if > 1.8.9 {
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
//?} else {
/*import net.minecraft.item.ItemStack
import net.minecraft.item.Items
*///?}
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import kotlin.random.Random

internal class LobbyClutch private constructor(
    private val level: ClientLevel,
    private val avatar: LobbyAvatar,
    private val spot: Vec3,
    private val fall: Double,
) {
    val lead = Random.nextInt(1, 4)
    private val scoopAt = Random.nextInt(1, FLOW_DELAY - lead)
    private val stowAt = scoopAt + REPLACE_DELAY
    private val pos = LobbyCompat.blockAt(spot)
    private var original: List<Pair<BlockPos, BlockState>>? = null
    private var scooped = false

    fun pitch(after: Int): Float? = LOOK_DOWN.takeIf { after < scoopAt }

    fun draw() = avatar.hand(ItemStack(Items.WATER_BUCKET))

    fun deploy() {
        if (original != null) return
        val there = level.getBlockState(pos)
        val above = level.getBlockState(pos.above())
        original = buildList {
            add(pos to there)
            if (!there.isAir && above.block == there.block && above.canBeReplaced()) add(pos.above() to above)
        }
        if (!there.isAir) LobbyKit.wash(level, pos, there)
        LobbyKit.react(level, pos, Blocks.WATER.defaultBlockState())
        avatar.hand(ItemStack(Items.BUCKET))
        LobbyKit.swing(avatar)
        LobbyKit.play(LobbyKit.Cue.BUCKET_EMPTY)
    }

    fun impact() = LobbyKit.splash(level, spot, fall)

    fun tick(after: Int): Boolean {
        if (after == scoopAt) {
            LobbyKit.react(level, pos, Blocks.AIR.defaultBlockState())
            scooped = true
            draw()
            LobbyKit.swing(avatar)
            LobbyKit.play(LobbyKit.Cue.BUCKET_FILL)
        }
        val displaced = original?.firstOrNull()?.second?.takeUnless { it.isAir }
        if (displaced != null && after == stowAt) avatar.hand(LobbyKit.item(displaced))
        if (displaced != null && after == stowAt + REPLACE_DELAY) {
            LobbyKit.swing(avatar)
            LobbyKit.placed(displaced)
            restore()
        }
        return after >= if (displaced == null) stowAt else stowAt + REPLACE_DELAY + 2
    }

    fun clear() {
        restore()
        avatar.hand(null)
    }

    private fun restore() {
        val saved = original ?: return
        original = null
        for ((cell, state) in saved) {
            if (cell == pos && scooped && state.isAir) continue
            LobbyKit.react(level, cell, state)
        }
    }

    companion object {
        private const val LOOK_DOWN = 80f
        private const val FLOW_DELAY = 5
        private const val REPLACE_DELAY = 6

        fun plan(level: ClientLevel, avatar: LobbyAvatar, from: Vec3, spot: Vec3): LobbyClutch? {
            val fall = from.y - spot.y
            if (fall <= LobbyEntrance.SAFE_FALL || LobbySky.mood.realm != LobbyRealm.OVERWORLD) return null
            //? if > 1.8.9
            if (!LobbyRegistries.componentsBound()) return null
            val there = level.getBlockState(LobbyCompat.blockAt(spot))
            if (!there.canBeReplaced() || !there.fluidState.isEmpty) return null
            return LobbyClutch(level, avatar, spot, fall)
        }
    }
}
