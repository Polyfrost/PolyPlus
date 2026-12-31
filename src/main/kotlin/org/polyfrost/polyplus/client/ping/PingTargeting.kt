package org.polyfrost.polyplus.client.ping

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.language.I18n
import net.minecraft.world.entity.Entity
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import kotlin.math.max

//? if >= 1.21.11 {
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart
//?} else if > 1.8.9 {
/*import net.minecraft.world.entity.boss.EnderDragonPart
*///?} else {
/*import net.minecraft.entity.living.mob.monster.boss.EnderDragonPart
*///?}

//? if > 1.8.9 {
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.vehicle.ContainerEntity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import org.polyfrost.polyplus.client.lobby.LobbyCompat
//?} else {
/*import net.minecraft.world.level.block.Block
import net.minecraft.entity.Entities
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.player.Player
import net.minecraft.entity.vehicle.InventoryMinecartEntity
import net.minecraft.world.phys.AABB
import net.minecraft.core.Direction
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.HitResult as VanillaHitResult
*///?}

internal class PingHit(
    val kind: PingKind,
    val x: Double,
    val y: Double,
    val z: Double,
    val target: PingTarget?,
    val label: String?,
)

internal object PingTargeting {
    private const val MIN_REACH = 64.0
    private const val ENTITY_MARGIN = 0.3
    private const val LABEL_LIFT = 0.25
    private const val LOOK_MATCH = 0.9999f

    private val DANGER_BLOCKS = setOf(
        "lava", "flowing_lava", "fire", "soul_fire", "cactus", "magma_block", "tnt", "powder_snow",
        "sweet_berry_bush", "wither_rose", "campfire", "soul_campfire", "pointed_dripstone",
    )
    private val CONTAINER_BLOCKS = setOf(
        "chest", "trapped_chest", "barrel", "ender_chest", "furnace", "lit_furnace", "blast_furnace", "smoker",
        "hopper", "dispenser", "dropper", "brewing_stand", "crafter", "decorated_pot", "chiseled_bookshelf",
    )
    private val ORE_BLOCKS = setOf("ancient_debris")
    private val LEGACY_KEY = Regex("(?:entity|item|tile)\\.(?:[A-Za-z0-9_]+\\.)*?([A-Za-z0-9_]+)\\.name")
    private val WORD_BREAK = Regex("(?<=[a-z0-9])(?=[A-Z])|_")

    fun wheelLabel(label: String?, target: PingTarget?): String? {
        val text = localLabel(label)
        if (label == null || text == null || !PauseText.hasPackGlyphs(text)) return text
        val shown = if (LEGACY_KEY.matches(label)) PauseText.translate(label) else PauseText.withoutPackGlyphs(text)
        return shown.ifEmpty {
            targetKeys(target).firstNotNullOfOrNull { key -> PauseText.translate(key).takeUnless { it.isEmpty() || it == key } }
        }
    }

    private fun targetKeys(target: PingTarget?): List<String> {
        //? if > 1.8.9 {
        val id = target?.id?.replace(':', '.')?.replace('/', '.') ?: return emptyList()
        return when (target.type) {
            PingTargetType.BLOCK -> listOf("block.$id")
            PingTargetType.ITEM -> listOf("item.$id", "block.$id")
            PingTargetType.ENTITY -> listOf("entity.$id")
            else -> emptyList()
        }
        //?} else {
        /*val key = when (target?.type) {
            PingTargetType.BLOCK -> target.id?.let(Block::byKey)?.translationKey
            PingTargetType.ITEM -> PingMarkers.itemOf(target.entityId?.let { Minecraft.getInstance().level?.getEntity(it) })?.translationKey
            PingTargetType.ENTITY -> target.id?.let { "entity.$it" }
            else -> null
        }
        return listOfNotNull(key?.let { "$it.name" })
        *///?}
    }

    fun localLabel(label: String?): String? {
        val match = label?.let { LEGACY_KEY.matchEntire(it) } ?: return label
        val translated = I18n.get(label)
        if (translated.isNotBlank() && translated != label) return translated
        return match.groupValues[1].split(WORD_BREAK).filter { it.isNotEmpty() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercaseChar() } }
    }

    private fun isContainer(path: String) = path in CONTAINER_BLOCKS || path.endsWith("shulker_box")

    private fun isOre(path: String) = path.endsWith("_ore") || path in ORE_BLOCKS

    fun reach(): Double = max(MIN_REACH, viewDistance())

    fun viewDistance(): Double {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        val chunks = mc.options.effectiveRenderDistance
        //?} else {
        /*val chunks = mc.options.viewDistance
        *///?}
        return chunks * 16.0
    }

    private fun blockHit(id: String, label: String, hitX: Double, hitY: Double, hitZ: Double, bx: Int, by: Int, bz: Int, top: Boolean): PingHit {
        val path = id.substringAfter(':')
        val target = PingTarget(PingTargetType.BLOCK, id)
        return when {
            path in DANGER_BLOCKS -> PingHit(PingKind.DANGER, hitX, hitY, hitZ, target, label)
            isContainer(path) || isOre(path) -> PingHit(PingKind.LOOT, bx + 0.5, by + 0.5, bz + 0.5, target, label)
            top -> PingHit(PingKind.GO, bx + 0.5, hitY, bz + 0.5, target, label)
            else -> PingHit(PingKind.GO, hitX, hitY, hitZ, target, label)
        }
    }

    //? if > 1.8.9 {
    fun raycast(partialTicks: Float): PingHit? {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return null
        val camera = mc.cameraEntity ?: mc.player ?: return null
        val reach = reach()
        val view = LobbyCompat.camera(mc.gameRenderer)
        val viewLook = Vector3f(0f, 0f, -1f).rotate(view.rotation())
        val entityLook = camera.getViewVector(partialTicks)
        val detached = viewLook.x * entityLook.x + viewLook.y * entityLook.y + viewLook.z * entityLook.z < LOOK_MATCH
        val eye = if (detached) LobbyCompat.cameraPosition(mc.gameRenderer) else camera.getEyePosition(partialTicks)
        val look = if (detached) Vec3(viewLook.x.toDouble(), viewLook.y.toDouble(), viewLook.z.toDouble()) else entityLook
        val end = eye.add(look.x * reach, look.y * reach, look.z * reach)

        if (!detached) (mc.hitResult as? EntityHitResult)?.let { vanilla ->
            val entity = vanilla.entity
            if (pingable(entity, camera)) return entityHit(owner(entity), vanilla.location)
        }

        val blocks = level.clip(ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, camera))
        val blockMissed = blocks.type == HitResult.Type.MISS
        var nearest = if (blockMissed) reach * reach else blocks.location.distanceToSqr(eye)
        var picked: Entity? = null
        var pickedAt = eye

        val area = (if (detached) AABB(eye, end) else camera.boundingBox.expandTowards(look.x * reach, look.y * reach, look.z * reach)).inflate(1.0)
        val candidates = level.getEntities(camera, area) { pingable(it, camera) }
        val sight = viewDistance() * viewDistance()
        for (entity in candidates) {
            val box = entity.boundingBox.inflate(max(entity.pickRadius.toDouble(), ENTITY_MARGIN))
            val at = if (box.contains(eye)) eye else box.clip(eye, end).orElse(null) ?: continue
            val distance = at.distanceToSqr(eye)
            if (distance < nearest && distance <= sight) {
                nearest = distance
                picked = entity
                pickedAt = at
            }
        }

        picked?.let { return entityHit(owner(it), pickedAt) }
        if (blockMissed) return null
        val pos = blocks.blockPos
        val state = level.getBlockState(pos)
        val id = BuiltInRegistries.BLOCK.getKey(state.block).toString()
        val at = blocks.location
        return blockHit(id, state.block.name.string, at.x, at.y, at.z, pos.x, pos.y, pos.z, blocks.direction == Direction.UP)
    }

    private fun pingable(entity: Entity, camera: Entity): Boolean {
        val mc = Minecraft.getInstance()
        if (entity === camera || entity === mc.player || entity.isRemoved) return false
        if (entity.isSpectator || entity.isInvisible || entity is Projectile) return false
        return entity.isPickable || entity is ItemEntity
    }

    internal fun owner(entity: Entity): Entity = (entity as? EnderDragonPart)?.parentMob ?: entity

    private fun entityHit(entity: Entity, at: Vec3): PingHit {
        val uuid = entity.uuid.toString()
        val net = entity.id
        val x = entity.x
        val y = entity.y + entity.bbHeight + LABEL_LIFT
        val z = entity.z
        val typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type).toString()
        val name = entity.name.string
        return when (entity) {
            is ItemEntity -> {
                val stack = entity.item
                val id = BuiltInRegistries.ITEM.getKey(stack.item).toString()
                PingHit(PingKind.LOOT, x, y, z, PingTarget(PingTargetType.ITEM, id, uuid, net), stack.hoverName.string)
            }

            is Player -> PingHit(PingKind.LOOK, x, y, z, PingTarget(PingTargetType.PLAYER, null, uuid, net), name)

            is Enemy -> PingHit(PingKind.ENEMY, x, y, z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)

            is ContainerEntity -> PingHit(PingKind.LOOT, x, y, z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)

            is LivingEntity -> PingHit(PingKind.LOOK, x, y, z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)

            else -> PingHit(PingKind.LOOK, x, max(y, at.y), z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)
        }
    }
    //?} else {
    /*fun raycast(partialTicks: Float): PingHit? {
        val mc = Minecraft.getInstance()
        val world = mc.level ?: return null
        val camera = mc.cameraEntity ?: mc.player ?: return null
        val reach = reach()
        val view = PingProjection.detachedView(partialTicks)
        val eye = if (view != null) Vec3(view.x, view.y, view.z) else camera.getEyePosition(partialTicks)
        val look = if (view != null) Vec3(view.forwardX, view.forwardY, view.forwardZ) else camera.getViewVector(partialTicks)
        val end = eye.add(look.x * reach, look.y * reach, look.z * reach)

        if (view == null) mc.hitResult?.takeIf { it.type == VanillaHitResult.Type.ENTITY }?.let { vanilla ->
            val entity = vanilla.entity
            if (entity != null && pingable(entity, camera)) return entityHit(owner(entity), vanilla.facePos ?: eye)
        }

        val blocks = world.rayTrace(eye, end, true, false, false)
        val blockFound = blocks != null && blocks.type == VanillaHitResult.Type.BLOCK
        var nearest = if (blockFound) blocks.facePos.squaredDistanceTo(eye) else reach * reach
        var picked: Entity? = null
        var pickedAt = eye

        val area = (if (view != null) AABB(eye.x, eye.y, eye.z, end.x, end.y, end.z) else camera.boundingBox.expanded(look.x * reach, look.y * reach, look.z * reach)).grown(1.0, 1.0, 1.0)
        val sight = viewDistance() * viewDistance()
        for (entity in world.getEntities(camera, area)) {
            if (!pingable(entity, camera)) continue
            val margin = max(entity.pickRadius.toDouble(), ENTITY_MARGIN)
            val box = entity.boundingBox.grown(margin, margin, margin)
            val at = if (box.contains(eye)) eye else box.clip(eye, end)?.facePos ?: continue
            val distance = at.squaredDistanceTo(eye)
            if (distance < nearest && distance <= sight) {
                nearest = distance
                picked = entity
                pickedAt = at
            }
        }

        picked?.let { return entityHit(owner(it), pickedAt) }
        if (!blockFound) return null
        val pos = blocks.pos
        val block = world.getBlockState(pos).block
        val id = Block.REGISTRY.getKey(block)?.toString() ?: return null
        val at = blocks.facePos
        return blockHit(id, localLabel(block.name) ?: block.name, at.x, at.y, at.z, pos.x, pos.y, pos.z, blocks.face == Direction.UP)
    }

    private fun pingable(entity: Entity, camera: Entity): Boolean {
        val mc = Minecraft.getInstance()
        if (entity === camera || entity === mc.player || entity.removed) return false
        if (entity is Player && entity.isSpectator) return false
        if (entity.isInvisible) return false
        return entity.hasCollision() || entity is ItemEntity
    }

    internal fun owner(entity: Entity): Entity = ((entity as? EnderDragonPart)?.dragon as? Entity) ?: entity

    private fun entityHit(entity: Entity, at: Vec3): PingHit {
        val uuid = entity.uuid.toString()
        val net = entity.id
        val x = entity.x
        val y = entity.y + entity.height + LABEL_LIFT
        val z = entity.z
        val typeId = Entities.getKey(entity)
        val name = localLabel(entity.name)
        return when (entity) {
            is ItemEntity -> PingHit(PingKind.LOOT, x, y, z, PingTarget(PingTargetType.ITEM, null, uuid, net), localLabel(entity.item?.legacyHoverName))
            is Player -> PingHit(PingKind.LOOK, x, y, z, PingTarget(PingTargetType.PLAYER, null, uuid, net), name)
            is Enemy -> PingHit(PingKind.ENEMY, x, y, z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)
            is InventoryMinecartEntity -> PingHit(PingKind.LOOT, x, y, z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)
            is LivingEntity -> PingHit(PingKind.LOOK, x, y, z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)
            else -> PingHit(PingKind.LOOK, x, max(y, at.y), z, PingTarget(PingTargetType.ENTITY, typeId, uuid, net), name)
        }
    }
    *///?}
}
