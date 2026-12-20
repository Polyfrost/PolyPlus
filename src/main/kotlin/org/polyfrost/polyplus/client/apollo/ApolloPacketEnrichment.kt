package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Items
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PlayerInteractEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment.Kind
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ModuleOptions

/**
 * Sends Apollo's packet enrichment messages, each only after the server switched it on: attacks on other players,
 * chat and inventory opening and closing (seen as the open screen changing between ticks), and using an item or a
 * bucket. Replies go back on the channel the server's options came on.
 */
object ApolloPacketEnrichment {
    @Volatile
    private var kinds: Set<Kind> = emptySet()

    @Volatile
    private var json = false
    private var chatOpen = false
    private var inventoryOpen = false

    fun initialize() {
        ApolloFeatures.on<ModuleOptions> {
            if (it.module != ApolloEnrichment.MODULE) return@on
            kinds = ApolloEnrichment.enabled(kinds, it.enable, it.properties)
            json = ApolloBridge.handlingJson
        }
        ApolloFeatures.onReset {
            kinds = emptySet()
            chatOpen = false
            inventoryOpen = false
        }
        eventHandler { event: PlayerInteractEvent -> if (event.action == PlayerInteractEvent.Action.RIGHT) onUse() }
        eventHandler { _: TickEvent.End -> tick() }
    }

    /** For the rig: the kinds the server switched on. */
    fun enabledKinds(): Set<Kind> = kinds

    private fun send(message: ByteArray) {
        ApolloBridge.reply(json, message)
    }

    /** From [org.polyfrost.polyplus.mixin.client.apollo.MixinApolloAttack]: Apollo only describes attacks on players. */
    @JvmStatic
    fun onAttack(player: Any, entity: Any) {
        if (Kind.ATTACK !in kinds) return
        val attacker = player as? LocalPlayer ?: return
        val target = entity as? Player ?: return
        send(ApolloEnrichment.attack(System.currentTimeMillis(), state(target), state(attacker), attacker.distanceTo(target).toDouble(), json))
    }

    private fun onUse() {
        if (Kind.USE_ITEM !in kinds && Kind.USE_ITEM_BUCKET !in kinds) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val mainHand = !player.mainHandItem.isEmpty
        val stack = if (mainHand) player.mainHandItem else player.offhandItem
        if (stack.isEmpty) return
        val now = System.currentTimeMillis()
        val state = state(player)
        if (Kind.USE_ITEM in kinds) send(ApolloEnrichment.useItem(now, state, mainHand, json))
        if (Kind.USE_ITEM_BUCKET in kinds && stack.item is BucketItem) {
            val target = if (stack.item === Items.BUCKET && mc.hitResult !is EntityHitResult) sourceHit(player) else mc.hitResult
            send(ApolloEnrichment.useBucket(now, state, hit(target), json))
        }
    }

    /** What an empty bucket scoops from: unlike the crosshair target, it stops at fluid sources. */
    private fun sourceHit(player: LocalPlayer): HitResult {
        val eye = player.eyePosition
        val end = eye.add(player.getViewVector(1f).scale(player.blockInteractionRange()))
        return player.level().clip(ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player))
    }

    private fun tick() {
        if (kinds.isEmpty() || Minecraft.getInstance().player == null) return
        val screen = ClientPlatform.currentScreen()
        val chat = screen is ChatScreen
        val inventory = screen is InventoryScreen || screen is CreativeModeInventoryScreen
        if (chat != chatOpen) {
            chatOpen = chat
            screenChanged(if (chat) Kind.CHAT_OPEN else Kind.CHAT_CLOSE)
        }
        if (inventory != inventoryOpen) {
            inventoryOpen = inventory
            screenChanged(if (inventory) Kind.INVENTORY_OPEN else Kind.INVENTORY_CLOSE)
        }
    }

    private fun screenChanged(kind: Kind) {
        if (kind !in kinds) return
        val player = Minecraft.getInstance().player ?: return
        send(ApolloEnrichment.screen(kind, System.currentTimeMillis(), state(player), json))
    }

    private fun state(player: Player): ApolloEnrichment.PlayerState {
        var jumping = false
        var forward = 0f
        var strafe = 0f
        if (player is LocalPlayer) {
            val input = player.input
            //? if >= 1.21.4 {
            jumping = input.keyPresses.jump()
            val move = input.getMoveVector()
            forward = move.y
            strafe = move.x
            //?} else {
            /*jumping = input.jumping
            forward = input.forwardImpulse
            strafe = input.leftImpulse
            *///?}
        }
        return ApolloEnrichment.PlayerState(
            player.uuid, ApolloWorld.current, player.x, player.y, player.z, player.yRot, player.xRot,
            player.isShiftKeyDown, player.isSprinting, jumping, forward, strafe,
        )
    }

    private fun hit(result: HitResult?): ApolloEnrichment.Hit {
        val world = ApolloWorld.current
        return when (result) {
            is BlockHitResult -> if (result.type == HitResult.Type.MISS) {
                ApolloEnrichment.Hit.Miss
            } else {
                val pos = result.blockPos
                ApolloEnrichment.Hit.Block(world, result.location.x, result.location.y, result.location.z, pos.x, pos.y, pos.z, result.direction.ordinal)
            }
            is EntityHitResult -> ApolloEnrichment.Hit.Entity(world, result.location.x, result.location.y, result.location.z, result.entity.id, result.entity.uuid)
            else -> ApolloEnrichment.Hit.Miss
        }
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity
import net.minecraft.client.gui.screen.game.ChatScreen
import net.minecraft.client.gui.screen.game.inventory.PlayerInventoryScreen
import net.minecraft.entity.living.player.PlayerEntity
import net.minecraft.item.BucketItem
import net.minecraft.item.Items
import net.minecraft.world.HitResult
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PlayerInteractEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment.Kind
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ModuleOptions

// 1.8.9: Apollo's packet enrichment messages, like the newer versions. 1.8.9 has no off hand, so item use is always
// the main hand.
object ApolloPacketEnrichment {
    private const val BUCKET_REACH = 5.0

    @Volatile
    private var kinds: Set<Kind> = emptySet()

    @Volatile
    private var json = false
    private var chatOpen = false
    private var inventoryOpen = false

    fun initialize() {
        ApolloFeatures.on<ModuleOptions> {
            if (it.module != ApolloEnrichment.MODULE) return@on
            kinds = ApolloEnrichment.enabled(kinds, it.enable, it.properties)
            json = ApolloBridge.handlingJson
        }
        ApolloFeatures.onReset {
            kinds = emptySet()
            chatOpen = false
            inventoryOpen = false
        }
        eventHandler { event: PlayerInteractEvent -> if (event.action == PlayerInteractEvent.Action.RIGHT) onUse() }
        eventHandler { _: TickEvent.End -> tick() }
    }

    // For the rig: the kinds the server switched on.
    fun enabledKinds(): Set<Kind> = kinds

    private fun send(message: ByteArray) {
        ApolloBridge.reply(json, message)
    }

    // From MixinApolloAttack: Apollo only describes attacks on players.
    @JvmStatic
    fun onAttack(player: Any, entity: Any) {
        if (Kind.ATTACK !in kinds) return
        val attacker = player as? LocalClientPlayerEntity ?: return
        val target = entity as? PlayerEntity ?: return
        send(ApolloEnrichment.attack(System.currentTimeMillis(), state(target), state(attacker), attacker.distanceTo(target).toDouble(), json))
    }

    private fun onUse() {
        if (Kind.USE_ITEM !in kinds && Kind.USE_ITEM_BUCKET !in kinds) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val stack = player.getItemInHand() ?: return
        val now = System.currentTimeMillis()
        val state = state(player)
        if (Kind.USE_ITEM in kinds) send(ApolloEnrichment.useItem(now, state, true, json))
        if (Kind.USE_ITEM_BUCKET in kinds && stack.item is BucketItem) {
            val crosshair = mc.crosshairTarget
            val target = if (stack.item === Items.BUCKET && crosshair?.type != HitResult.Type.ENTITY) sourceHit(player) else crosshair
            send(ApolloEnrichment.useBucket(now, state, hit(target), json))
        }
    }

    // What an empty bucket scoops from: unlike the crosshair target, it stops at fluid sources.
    private fun sourceHit(player: LocalClientPlayerEntity): HitResult? {
        val eye = player.getEyePosition(1f)
        val look = player.getRotationVector(1f)
        val end = eye.add(look.x * BUCKET_REACH, look.y * BUCKET_REACH, look.z * BUCKET_REACH)
        return player.world.rayTrace(eye, end, true, false, false)
    }

    private fun tick() {
        val mc = Minecraft.getInstance()
        if (kinds.isEmpty() || mc.player == null) return
        val screen = mc.screen
        val chat = screen is ChatScreen
        val inventory = screen is PlayerInventoryScreen
        if (chat != chatOpen) {
            chatOpen = chat
            screenChanged(if (chat) Kind.CHAT_OPEN else Kind.CHAT_CLOSE)
        }
        if (inventory != inventoryOpen) {
            inventoryOpen = inventory
            screenChanged(if (inventory) Kind.INVENTORY_OPEN else Kind.INVENTORY_CLOSE)
        }
    }

    private fun screenChanged(kind: Kind) {
        if (kind !in kinds) return
        val player = Minecraft.getInstance().player ?: return
        send(ApolloEnrichment.screen(kind, System.currentTimeMillis(), state(player), json))
    }

    private fun state(player: PlayerEntity): ApolloEnrichment.PlayerState {
        val input = (player as? LocalClientPlayerEntity)?.input
        return ApolloEnrichment.PlayerState(
            player.getUuid(), ApolloWorld.current, player.x, player.y, player.z, player.yaw, player.pitch,
            player.isSneaking, player.isSprinting, input?.jumping ?: false, input?.movementForward ?: 0f, input?.movementSideways ?: 0f,
        )
    }

    private fun hit(result: HitResult?): ApolloEnrichment.Hit {
        val world = ApolloWorld.current
        if (result == null) return ApolloEnrichment.Hit.Miss
        val at = result.facePos
        return when (result.type) {
            HitResult.Type.BLOCK -> {
                val pos = result.getPos()
                ApolloEnrichment.Hit.Block(world, at.x, at.y, at.z, pos.x, pos.y, pos.z, result.face.ordinal)
            }
            HitResult.Type.ENTITY -> ApolloEnrichment.Hit.Entity(world, at.x, at.y, at.z, result.entity.networkId, null)
            else -> ApolloEnrichment.Hit.Miss
        }
    }
}
*///?}
