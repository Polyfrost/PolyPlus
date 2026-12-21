package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Items
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.mixin.client.apollo.ApolloItemInvoker
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment.Kind
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ModuleOptions

/**
 * Sends Apollo's packet enrichment messages, each only after the server switched it on: attacks on other players,
 * chat and inventory opening and closing (seen as the open screen changing between ticks), and using an item or a
 * bucket.
 */
object ApolloPacketEnrichment {
    @Volatile
    private var kinds: Set<Kind> = emptySet()

    private var attackedPick: HitResult? = null
    private var chatOpen = false
    private var inventoryOpen = false

    fun initialize() {
        ApolloFeatures.on<ModuleOptions> {
            if (it.module != ApolloEnrichment.MODULE) return@on
            kinds = ApolloEnrichment.enabled(kinds, it.enable, it.properties)
        }
        ApolloFeatures.onReset {
            kinds = emptySet()
            chatOpen = false
            inventoryOpen = false
            attackedPick = null
        }
        eventHandler { _: TickEvent.End -> tick() }
    }

    /** For the rig: the kinds the server switched on. */
    fun enabledKinds(): Set<Kind> = kinds

    private fun send(message: (json: Boolean) -> ByteArray) {
        val json = ApolloBridge.handlingJson
        ApolloBridge.reply(json, message(json))
    }

    /**
     * From [org.polyfrost.polyplus.mixin.client.apollo.MixinApolloInteraction]: Apollo only describes attacks on players.
     * Like Lunar Client, only an attack on the player under the crosshair is sent, once per pick, with the squared
     * distance from the hit point to the target's feet.
     */
    @JvmStatic
    fun onAttack(player: Any, entity: Any) {
        if (Kind.ATTACK !in kinds) return
        val attacker = player as? LocalPlayer ?: return
        val target = entity as? Player ?: return
        val pick = Minecraft.getInstance().hitResult as? EntityHitResult ?: return
        if (pick.entity !== target || pick === attackedPick) return
        attackedPick = pick
        send { ApolloEnrichment.attack(System.currentTimeMillis(), state(target), state(attacker), pick.distanceTo(target), it) }
    }

    /** From [org.polyfrost.polyplus.mixin.client.apollo.MixinApolloInteraction], where Lunar Client sends it. */
    @JvmStatic
    fun onUseItem(player: Any, hand: InteractionHand) {
        if (Kind.USE_ITEM !in kinds) return
        val user = player as? LocalPlayer ?: return
        send { ApolloEnrichment.useItem(System.currentTimeMillis(), state(user), hand == InteractionHand.MAIN_HAND, it) }
    }

    /** From [org.polyfrost.polyplus.mixin.client.apollo.MixinApolloInteraction], once no block or entity took the click. */
    @JvmStatic
    fun onItemUsed(player: Any, hand: InteractionHand) {
        if (Kind.USE_ITEM_BUCKET !in kinds) return
        val user = player as? LocalPlayer ?: return
        val item = user.getItemInHand(hand).item
        if (item !is BucketItem || user.isSpectator) return
        val fluid = if (item === Items.BUCKET) ClipContext.Fluid.SOURCE_ONLY else ClipContext.Fluid.NONE
        val target = ApolloItemInvoker.`polyplus$getPlayerPOVHitResult`(user.level(), user, fluid)
        send { ApolloEnrichment.useBucket(System.currentTimeMillis(), state(user), hit(target), it) }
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
        send { ApolloEnrichment.screen(kind, System.currentTimeMillis(), state(player), it) }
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

    private fun hit(result: BlockHitResult): ApolloEnrichment.Hit {
        if (result.type == HitResult.Type.MISS) return ApolloEnrichment.Hit.Miss
        val at = result.location
        val pos = result.blockPos
        return ApolloEnrichment.Hit.Block(ApolloWorld.current, at.x, at.y, at.z, pos.x, pos.y, pos.z, result.direction.ordinal)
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
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.mixin.client.apollo.ApolloItemInvoker
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment.Kind
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ModuleOptions

// 1.8.9: Apollo's packet enrichment messages, like the newer versions. 1.8.9 has no off hand, so item use is always
// the main hand.
object ApolloPacketEnrichment {
    @Volatile
    private var kinds: Set<Kind> = emptySet()

    private var attackedPick: HitResult? = null
    private var chatOpen = false
    private var inventoryOpen = false

    fun initialize() {
        ApolloFeatures.on<ModuleOptions> {
            if (it.module != ApolloEnrichment.MODULE) return@on
            kinds = ApolloEnrichment.enabled(kinds, it.enable, it.properties)
        }
        ApolloFeatures.onReset {
            kinds = emptySet()
            chatOpen = false
            inventoryOpen = false
            attackedPick = null
        }
        eventHandler { _: TickEvent.End -> tick() }
    }

    // For the rig: the kinds the server switched on.
    fun enabledKinds(): Set<Kind> = kinds

    private fun send(message: (json: Boolean) -> ByteArray) {
        val json = ApolloBridge.handlingJson
        ApolloBridge.reply(json, message(json))
    }

    // From MixinApolloInteraction: Apollo only describes attacks on players.
    @JvmStatic
    fun onAttack(player: Any, entity: Any) {
        if (Kind.ATTACK !in kinds) return
        val attacker = player as? LocalClientPlayerEntity ?: return
        val target = entity as? PlayerEntity ?: return
        val pick = Minecraft.getInstance().crosshairTarget ?: return
        if (pick.type != HitResult.Type.ENTITY || pick.entity !== target || pick === attackedPick) return
        attackedPick = pick
        val distance = attacker.getEyePosition(1f).distanceTo(pick.facePos ?: return)
        send { ApolloEnrichment.attack(System.currentTimeMillis(), state(target), state(attacker), distance, it) }
    }

    // From MixinApolloInteraction, once no block or entity took the click.
    @JvmStatic
    fun onItemUsed(player: Any) {
        val user = player as? LocalClientPlayerEntity ?: return
        if (Kind.USE_ITEM in kinds) send { ApolloEnrichment.useItem(System.currentTimeMillis(), state(user), true, it) }
        if (Kind.USE_ITEM_BUCKET !in kinds) return
        val item = user.getItemInHand()?.item
        if (item !is BucketItem || user.isSpectator) return
        val target = (item as ApolloItemInvoker).`polyplus$getUseTarget`(user.world, user, item === Items.BUCKET)
        send { ApolloEnrichment.useBucket(System.currentTimeMillis(), state(user), hit(target), it) }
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
        send { ApolloEnrichment.screen(kind, System.currentTimeMillis(), state(player), it) }
    }

    private fun state(player: PlayerEntity): ApolloEnrichment.PlayerState {
        val input = (player as? LocalClientPlayerEntity)?.input
        return ApolloEnrichment.PlayerState(
            player.getUuid(), ApolloWorld.current, player.x, player.y, player.z, player.yaw, player.pitch,
            player.isSneaking, player.isSprinting, input?.jumping ?: false, input?.movementForward ?: 0f, input?.movementSideways ?: 0f,
        )
    }

    private fun hit(result: HitResult?): ApolloEnrichment.Hit {
        if (result?.type != HitResult.Type.BLOCK) return ApolloEnrichment.Hit.Miss
        val at = result.facePos
        val pos = result.getPos()
        return ApolloEnrichment.Hit.Block(ApolloWorld.current, at.x, at.y, at.z, pos.x, pos.y, pos.z, result.face.ordinal)
    }
}
*///?}
