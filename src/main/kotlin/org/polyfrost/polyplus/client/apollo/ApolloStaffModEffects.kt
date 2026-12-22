package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.StaffMod

/**
 * What the Apollo staff mods do once granted and on: BHop jumps whenever the player is on the ground and moving
 * forward; X-ray finds ores around the player, which [ApolloWorldRenderer] marks in the world through walls.
 */
object ApolloStaffModEffects {
    private const val XRAY_RADIUS = 20
    // two x-slices of the cube a tick, so a full scan takes about a second without a spike
    private const val XRAY_SLICES_PER_TICK = 2
    private const val MAX_ORES = 512

    class Ore(val x: Double, val y: Double, val z: Double, val argb: Int)

    private val oreColors: Map<Block, Int> by lazy {
        mapOf(
            Blocks.COAL_ORE to 0xFF3A3A3A.toInt(), Blocks.DEEPSLATE_COAL_ORE to 0xFF3A3A3A.toInt(),
            Blocks.IRON_ORE to 0xFFD8AF93.toInt(), Blocks.DEEPSLATE_IRON_ORE to 0xFFD8AF93.toInt(),
            Blocks.COPPER_ORE to 0xFFE0734D.toInt(), Blocks.DEEPSLATE_COPPER_ORE to 0xFFE0734D.toInt(),
            Blocks.GOLD_ORE to 0xFFFCEE4B.toInt(), Blocks.DEEPSLATE_GOLD_ORE to 0xFFFCEE4B.toInt(), Blocks.NETHER_GOLD_ORE to 0xFFFCEE4B.toInt(),
            Blocks.REDSTONE_ORE to 0xFFFF0000.toInt(), Blocks.DEEPSLATE_REDSTONE_ORE to 0xFFFF0000.toInt(),
            Blocks.LAPIS_ORE to 0xFF1D47C9.toInt(), Blocks.DEEPSLATE_LAPIS_ORE to 0xFF1D47C9.toInt(),
            Blocks.DIAMOND_ORE to 0xFF4AEDD9.toInt(), Blocks.DEEPSLATE_DIAMOND_ORE to 0xFF4AEDD9.toInt(),
            Blocks.EMERALD_ORE to 0xFF17DD62.toInt(), Blocks.DEEPSLATE_EMERALD_ORE to 0xFF17DD62.toInt(),
            Blocks.NETHER_QUARTZ_ORE to 0xFFEAE5DE.toInt(), Blocks.ANCIENT_DEBRIS to 0xFF6B4B3E.toInt(),
        )
    }

    @Volatile
    private var ores: List<Ore> = emptyList()
    private var pending = ArrayList<Ore>()
    private var nextSlice = XRAY_RADIUS + 1
    private var centerX = 0
    private var centerY = 0
    private var centerZ = 0
    private var scanned: Any? = null
    private val pos = BlockPos.MutableBlockPos()

    fun initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientTickEvents.EndTick { tick(it) })
        ApolloStaffMods.onXrayChanged = {
            ores = emptyList()
            scanned = null
        }
    }

    fun ores(): List<Ore> = ores

    private fun tick(mc: Minecraft) {
        val player = mc.player ?: return
        if (ApolloStaffMods.isEnabled(StaffMod.Mod.BHOP) && ClientPlatform.currentScreen() == null && player.onGround() && player.input.hasForwardImpulse() &&
            !player.isShiftKeyDown && !player.isInWater && !player.isPassenger && !player.abilities.flying
        ) {
            player.isSprinting = true
            player.jumpFromGround()
        }
        if (!ApolloStaffMods.isEnabled(StaffMod.Mod.XRAY)) {
            if (ores.isNotEmpty()) ores = emptyList()
            return
        }
        val level = mc.level ?: return
        if (scanned !== level || nextSlice > XRAY_RADIUS) {
            if (scanned !== level) ores = emptyList()
            scanned = level
            val center = player.blockPosition()
            centerX = center.x
            centerY = center.y
            centerZ = center.z
            pending = ArrayList()
            nextSlice = -XRAY_RADIUS
        }
        repeat(XRAY_SLICES_PER_TICK) {
            if (nextSlice > XRAY_RADIUS) return@repeat
            val x = centerX + nextSlice++
            scan@ for (dy in -XRAY_RADIUS..XRAY_RADIUS) {
                for (dz in -XRAY_RADIUS..XRAY_RADIUS) {
                    pos.set(x, centerY + dy, centerZ + dz)
                    val color = oreColors[level.getBlockState(pos).block] ?: continue
                    pending += Ore(x + 0.5, pos.y + 0.5, pos.z + 0.5, color)
                    if (pending.size >= MAX_ORES) {
                        nextSlice = XRAY_RADIUS + 1
                        break@scan
                    }
                }
            }
        }
        if (nextSlice > XRAY_RADIUS) ores = pending
    }
}
//?} else {
/*import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.client.Minecraft
import net.minecraft.util.math.BlockPos
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.mixin.client.apollo.ApolloLivingEntityInvoker
import org.polyfrost.polyplus.server.apollo.StaffMod

// 1.8.9: what the Apollo staff mods do once granted and on, like the newer versions: BHop jumps whenever the player is
// on the ground and moving forward; X-ray finds ores around the player, which ApolloWorldRenderer marks in the world through walls.
object ApolloStaffModEffects {
    private const val XRAY_RADIUS = 20
    // two x-slices of the cube a tick, so a full scan takes about a second without a spike
    private const val XRAY_SLICES_PER_TICK = 2
    private const val MAX_ORES = 512

    class Ore(val x: Double, val y: Double, val z: Double, val argb: Int)

    private val oreColors: Map<Block, Int> by lazy {
        mapOf(
            Blocks.COAL_ORE to 0xFF3A3A3A.toInt(),
            Blocks.IRON_ORE to 0xFFD8AF93.toInt(),
            Blocks.GOLD_ORE to 0xFFFCEE4B.toInt(),
            Blocks.REDSTONE_ORE to 0xFFFF0000.toInt(), Blocks.LIT_REDSTONE_ORE to 0xFFFF0000.toInt(),
            Blocks.LAPIS_ORE to 0xFF1D47C9.toInt(),
            Blocks.DIAMOND_ORE to 0xFF4AEDD9.toInt(),
            Blocks.EMERALD_ORE to 0xFF17DD62.toInt(),
            Blocks.QUARTZ_ORE to 0xFFEAE5DE.toInt(),
        )
    }

    @Volatile
    private var ores: List<Ore> = emptyList()
    private var pending = ArrayList<Ore>()
    private var nextSlice = XRAY_RADIUS + 1
    private var centerX = 0
    private var centerY = 0
    private var centerZ = 0
    private var scanned: Any? = null
    private val pos = BlockPos.Mutable()

    fun initialize() {
        eventHandler { _: TickEvent.End -> tick(Minecraft.getInstance()) }
        ApolloStaffMods.onXrayChanged = {
            ores = emptyList()
            scanned = null
        }
    }

    fun ores(): List<Ore> = ores

    private fun tick(mc: Minecraft) {
        val player = mc.player ?: return
        if (ApolloStaffMods.isEnabled(StaffMod.Mod.BHOP) && mc.screen == null && player.onGround && player.input.movementForward > 0f &&
            !player.isSneaking && !player.isInWater && player.vehicle == null && !player.abilities.flying
        ) {
            player.isSprinting = true
            (player as ApolloLivingEntityInvoker).`polyplus$jump`()
        }
        if (!ApolloStaffMods.isEnabled(StaffMod.Mod.XRAY)) {
            if (ores.isNotEmpty()) ores = emptyList()
            return
        }
        val world = mc.world ?: return
        if (scanned !== world || nextSlice > XRAY_RADIUS) {
            if (scanned !== world) ores = emptyList()
            scanned = world
            val center = BlockPos(player)
            centerX = center.x
            centerY = center.y
            centerZ = center.z
            pending = ArrayList()
            nextSlice = -XRAY_RADIUS
        }
        repeat(XRAY_SLICES_PER_TICK) {
            if (nextSlice > XRAY_RADIUS) return@repeat
            val x = centerX + nextSlice++
            scan@ for (dy in -XRAY_RADIUS..XRAY_RADIUS) {
                for (dz in -XRAY_RADIUS..XRAY_RADIUS) {
                    pos.set(x, centerY + dy, centerZ + dz)
                    val color = oreColors[world.getBlockState(pos).block] ?: continue
                    pending += Ore(x + 0.5, pos.y + 0.5, pos.z + 0.5, color)
                    if (pending.size >= MAX_ORES) {
                        nextSlice = XRAY_RADIUS + 1
                        break@scan
                    }
                }
            }
        }
        if (nextSlice > XRAY_RADIUS) ores = pending
    }
}
*///?}
