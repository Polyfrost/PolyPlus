package org.polyfrost.polyplus.client

import com.google.common.collect.MapMaker
import com.mojang.authlib.GameProfile
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import org.polyfrost.polyplus.client.apollo.ApolloNametags
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.nameplate.NameplateBadges
import java.util.Optional
import java.util.UUID

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?}

//? if >= 1.21.10 {
import net.minecraft.network.chat.FontDescription
//?}

//? if >= 26.4 {
import net.minecraft.client.gui.GuiPipeline
//?} elif >= 1.21.8 {
/*import net.minecraft.client.renderer.pipeline.RenderPipelines
*///?}

//? if < 26.1 && > 1.8.9 {
/*import net.minecraft.client.gui.GuiGraphics
*///?}

//? if < 1.21.8 && > 1.8.9 {
/*import com.mojang.blaze3d.systems.RenderSystem
*///?}

//? if > 1.8.9 {
import net.minecraft.ChatFormatting
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
//?} else {
/*import net.minecraft.client.gui.GuiElement
import net.minecraft.client.multiplayer.PlayerInfo
import com.mojang.blaze3d.platform.GlStateManager
import net.minecraft.ChatFormatting as VanillaChatFormatting
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import org.polyfrost.polyplus.client.emoji.EmojiFont
*///?}

object PolyPlusBadge {
    private val DEBUG_FORCE = java.lang.Boolean.getBoolean("polyplus.badge.debug")

    @JvmStatic
    fun shouldBadge(uuid: UUID): Boolean =
        PolyPlusConfig.showPolyPlusIndicator && (DEBUG_FORCE || CosmeticCatalog.isPolyPlusUser(uuid))

    //? if > 1.8.9 {
    private val FONT: Identifier = Identifier.fromNamespaceAndPath("polyplus", "badge")

    private const val GLYPH = "\uE000\uE001"

    private val BADGE_STYLE: Style =
        //? if >= 1.21.10 {
        Style.EMPTY.withFont(FontDescription.Resource(FONT))
        //?} else {
        /*Style.EMPTY.withFont(FONT)
        *///?}

    @JvmField
    val badgeGlyph: Component = Component.literal(GLYPH).setStyle(BADGE_STYLE.withColor(0xFFFFFF))

    @JvmField
    val badgeIcon: Component = Component.literal(GLYPH.substring(0, 1)).setStyle(BADGE_STYLE)

    private val GAP_FONT: Identifier = Identifier.fromNamespaceAndPath("polyplus", "badge_gap")

    private val GAP_STYLE: Style =
        //? if >= 1.21.10 {
        Style.EMPTY.withFont(FontDescription.Resource(GAP_FONT))
        //?} else {
        /*Style.EMPTY.withFont(GAP_FONT)
        *///?}

    @JvmField
    val badgeGap: Component = Component.literal(GLYPH).setStyle(GAP_STYLE)

    @JvmStatic
    fun decorateNameTag(name: Component, entity: Entity): Component {
        val owner = nameTagOwner(entity, name) ?: return name
        if (entity is ArmorStand) return standTag(entity, name) { Component.empty().append(badgeGlyph).append(it) }
        if (entity !is Player) return Component.empty().append(badgeGlyph).append(name)

        return when (NameplateBadges.placement(owner)) {
            NameplateBadges.NONE -> Component.empty().append(badgeGlyph).append(name)
            NameplateBadges.PLACED -> name
            else -> Component.empty().append(badgeGap).append(name)
        }
    }
    //?}

    //? if >= 1.21.1 || = 1.8.9 {
    // some servers (e.g. Hypixel SkyBlock) use placeholder profiles with fake
    // UUIDs in the visible part of the tab list, so we match against the name
    // as a fallback
    private val NAME_TOKEN = Regex("[A-Za-z0-9_]{3,16}")

    // lobby switches keep the connection, so this is capped rather than relying on the disconnect clear
    // entries still rendered are refreshed every frame, so only profiles that left the tab list are evicted
    private val proxiedTabUuids = object : LinkedHashMap<UUID, ProxiedTabEntry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<UUID, ProxiedTabEntry>) = size > MAX_PROXIED_TAB_ENTRIES
    }

    // comfortably above the 80 entries the tab list can show at once
    private const val MAX_PROXIED_TAB_ENTRIES = 256

    private class ProxiedTabEntry(val displayName: String, val resolved: UUID?)

    @JvmStatic
    fun shouldBadgeTab(info: PlayerInfo): Boolean {
        if (!PolyPlusConfig.showPolyPlusIndicator) return false
        if (DEBUG_FORCE) return true
        if (CosmeticCatalog.isPolyPlusUser(tabUuid(info.profile))) return true
        val proxied = resolveProxiedTabUuid(info) ?: return false
        return CosmeticCatalog.isPolyPlusUser(proxied)
    }

    fun clearTabCache() {
        proxiedTabUuids.clear()
    }

    @JvmField
    var tabLayoutDirty = true

    //? if > 1.8.9 {
    private val SERVER_GLYPHS = Optional.of(true)

    @JvmStatic
    fun usesServerGlyphs(text: FormattedText): Boolean =
        text.visit<Boolean>({ style, content ->
            if (!isDefaultFont(style) || content.any(::isPrivateUse)) SERVER_GLYPHS else Optional.empty()
        //~ if >= 26.4 '}, Style' -> '}, false, Style'
        }, false, Style.EMPTY).orElse(false)

    private fun isDefaultFont(style: Style): Boolean =
        //? if >= 1.21.10 {
        style.font == FontDescription.DEFAULT
        //?} else {
        /*style.font == Style.DEFAULT_FONT
        *///?}
    //?} else {
    /*@JvmStatic
    fun usesServerGlyphs(text: String): Boolean = text.any(::isPrivateUse)
    *///?}

    // the surrogate range covers the supplementary private use planes
    private fun isPrivateUse(c: Char): Boolean = c in '\uE000'..'\uF8FF' || c in '\uDB80'..'\uDBFF'

    private fun resolveProxiedTabUuid(info: PlayerInfo): UUID? {
        val displayName = info.tabListDisplayName?.string ?: return null
        val id = tabUuid(info.profile)
        val cached = proxiedTabUuids[id]
        if (cached != null && cached.displayName == displayName) return cached.resolved

        val resolved = lookUpPlayerListEntry(displayName)
        proxiedTabUuids[id] = ProxiedTabEntry(displayName, resolved)
        return resolved
    }

    private fun lookUpPlayerListEntry(displayName: String): UUID? {
        val connection = Minecraft.getInstance().connection ?: return null
        for (token in NAME_TOKEN.findAll(displayName)) {
            val entry = connection.getPlayerInfo(token.value) ?: continue
            val id = tabUuid(entry.profile)
            if (id.version() == 4) return id
        }
        return null
    }

    private const val CARRIER_REACH_SQ = 1.0
    private const val LABEL_LIFT = 0.5
    private val LABEL_ABOVE_HEAD = -0.5..2.5
    private val WHOLE_NAME = Regex("(?<![A-Za-z0-9_])[A-Za-z0-9_]{3,16}(?![A-Za-z0-9_])")
    private val BRACKETED = Regex("""\[[^\]]*]""")
    private val QUOTES = setOf('\'', '\u2018', '\u2019')
    private val POSSESSIVE = Regex("""^['\u2019](s\b|\s+\p{L})""", RegexOption.IGNORE_CASE)
    private val RANK_BEFORE = Regex("""^[^\w(]*(#\d+|\d+[.):])\s""")
    private val SCORE_AFTER = Regex("""^\s*[-\u2013\u2014:]\s*\d""")

    private class StandOwner(var tick: Int, var owner: UUID?, var tag: Any?)

    private val standOwners = MapMaker().weakKeys().makeMap<ArmorStand, StandOwner>()

    private fun nameTagOwner(entity: Entity, name: Any): UUID? {
        if (!PolyPlusConfig.showPolyPlusIndicator) return null
        if (entity is Player) return entity.uuid.takeIf(::badged)
        if (entity !is ArmorStand) return null
        val tick = clientTick()
        val cached = standOwners[entity]
        if (cached != null && cached.tick == tick) return cached.owner
        val owner = carrier(entity, name)?.uuid
        if (cached == null) {
            standOwners[entity] = StandOwner(tick, owner, null)
        } else {
            cached.tick = tick
            cached.owner = owner
            cached.tag = null
        }
        return owner
    }

    private inline fun <reified T : Any> standTag(stand: ArmorStand, name: T, decorate: (T) -> T): T {
        val cached = standOwners[stand] ?: return decorate(name)
        return (cached.tag as? T) ?: decorate(name).also { cached.tag = it }
    }

    private fun textOf(name: Any): String =
        //? if > 1.8.9 {
        if (name is Component) name.string else name as String
        //?} else {
        /*name as String
        *///?}

    private fun badged(id: UUID): Boolean = DEBUG_FORCE || CosmeticCatalog.isPolyPlusUser(id)

    private fun carrier(stand: ArmorStand, name: Any): Player? {
        var vehicle = stand.vehicle
        while (vehicle != null && vehicle !is Player) vehicle = vehicle.vehicle
        if (vehicle is Player) return vehicle.takeIf { actsAsNametag(it, textOf(name), riding = true) }
        val self = Minecraft.getInstance().player
        var text: String? = null
        val players = worldPlayers()
        for (i in players.indices) {
            val player = players[i]
            val dx = player.x - stand.x
            val dz = player.z - stand.z
            if (player === self || dx * dx + dz * dz > CARRIER_REACH_SQ) continue
            if (top(stand) + LABEL_LIFT - top(player) !in LABEL_ABOVE_HEAD || !badged(player.uuid)) continue
            val label = text ?: textOf(name)
            text = label
            if (namesPlayer(label, playerName(player)) && !showsOwnName(player)) return player
        }
        return null
    }

    private fun actsAsNametag(player: Player, text: String, riding: Boolean): Boolean =
        badged(player.uuid) && namesPlayer(text, playerName(player), riding) && !showsOwnName(player)

    private fun top(entity: Entity): Double =
        //? if > 1.8.9 {
        entity.y + entity.bbHeight
        //?} else {
        /*entity.y + entity.height
        *///?}

    @JvmStatic
    fun namesPlayer(text: String, name: String, riding: Boolean = false): Boolean {
        val plain = stripFormatting(text)
        if (!riding && RANK_BEFORE.containsMatchIn(plain)) return false
        val label = plain.replace(BRACKETED, " ")
            .takeIf { rest -> WHOLE_NAME.findAll(rest).any { it.value.any(Char::isLetter) } } ?: plain
        return WHOLE_NAME.findAll(label).any {
            val end = it.range.last + 1
            it.value.equals(name, ignoreCase = true) && !possessive(label, it.range.first, end) &&
                (riding || !SCORE_AFTER.containsMatchIn(label.substring(end)))
        }
    }

    fun possessive(text: CharSequence, nameStart: Int, nameEnd: Int): Boolean =
        text.getOrNull(nameStart - 1) !in QUOTES && POSSESSIVE.containsMatchIn(text.subSequence(nameEnd, text.length))

    private fun clientTick(): Int =
        //? if > 1.8.9 {
        Minecraft.getInstance().player?.tickCount ?: 0
        //?} else {
        /*Minecraft.getInstance().player?.tickCount ?: 0
        *///?}

    fun showsOwnName(player: Player): Boolean {
        val dispatcher = Minecraft.getInstance().entityRenderDispatcher
        val renderer = dispatcher.getRenderer<Player>(player)
        //? if >= 1.21.4 {
        val distanceSq = dispatcher.distanceToSqr(player)
        return ApolloNametags.showsName(player, renderer.shouldShowName(player, distanceSq), distanceSq)
        //?} elif > 1.8.9 {
        /*return renderer.shouldShowName(player)
        *///?} else {
        /*return renderer.shouldRenderNameTag(player)
        *///?}
    }

    private fun playerName(player: Player): String =
        //? if > 1.8.9 {
        player.name.string
        //?} else {
        /*player.gameProfile.name
        *///?}

    private fun stripFormatting(text: String): String =
        //? if > 1.8.9 {
        ChatFormatting.stripFormatting(text) ?: text
        //?} else {
        /*VanillaChatFormatting.stripFormatting(text) ?: text
        *///?}

    private fun worldPlayers(): List<Player> =
        //? if > 1.8.9 {
        Minecraft.getInstance().level?.players().orEmpty()
        //?} else {
        /*Minecraft.getInstance().level?.players.orEmpty()
        *///?}

    private val BADGE_TEXTURE: Identifier = Identifier.fromNamespaceAndPath("polyplus", "textures/badge.png")

    private const val TEX_W = 48
    private const val TEX_H = 45

    private const val TEXT_H = 8

    private const val BADGE_H = 8
    private const val BADGE_W = (BADGE_H * TEX_W + TEX_H / 2) / TEX_H

    private const val BADGE_Y_OFFSET = (TEXT_H - BADGE_H) / 2

    private const val PAD_LEFT = 1
    private const val PAD_RIGHT = PAD_LEFT + 1

    const val BADGE_ADVANCE = PAD_LEFT + BADGE_W + PAD_RIGHT

    @JvmStatic
    fun tabUuid(profile: GameProfile): UUID =
        //? if >= 1.21.10 {
        profile.id()
        //?} else {
        /*profile.getId()
        *///?}

    const val TAB_HEAD_ADVANCE = 9
    private const val TAB_HEAD_SIZE = 8
    private val HEAD_BADGE_TEXTURE: Identifier = Identifier.fromNamespaceAndPath("polyplus", "textures/badge_head.png")
    private const val HEAD_TEX_SIZE = 80
    private const val HEAD_BADGE_SIZE = 5

    @JvmStatic
    //? if >= 26.1 {
    fun blitTab(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
    //?} elif > 1.8.9 {
    /*fun blitTab(graphics: GuiGraphics, x: Int, y: Int) {
    *///?} else {
    /*fun blitTab(x: Int, y: Int) {
    *///?}
        //? if > 1.8.9 {
        blitBadge(graphics, BADGE_TEXTURE, x + PAD_LEFT, y + BADGE_Y_OFFSET, BADGE_W, BADGE_H, TEX_W, TEX_H)
        //?} else {
        /*blitBadge(BADGE_TEXTURE, x + PAD_LEFT, y + BADGE_Y_OFFSET, BADGE_W, BADGE_H, TEX_W, TEX_H)
        *///?}
    }

    @JvmStatic
    //? if >= 26.1 {
    fun blitTabHead(graphics: GuiGraphicsExtractor, headX: Int, headY: Int) {
    //?} elif > 1.8.9 {
    /*fun blitTabHead(graphics: GuiGraphics, headX: Int, headY: Int) {
    *///?} else {
    /*fun blitTabHead(headX: Int, headY: Int) {
    *///?}
        val bx = headX + TAB_HEAD_SIZE - HEAD_BADGE_SIZE + 1
        val by = headY + TAB_HEAD_SIZE - HEAD_BADGE_SIZE + 1
        //? if > 1.8.9 {
        blitBadge(graphics, HEAD_BADGE_TEXTURE, bx, by, HEAD_BADGE_SIZE, HEAD_BADGE_SIZE, HEAD_TEX_SIZE, HEAD_TEX_SIZE)
        //?} else {
        /*blitBadge(HEAD_BADGE_TEXTURE, bx, by, HEAD_BADGE_SIZE, HEAD_BADGE_SIZE, HEAD_TEX_SIZE, HEAD_TEX_SIZE)
        *///?}
    }

    //? if >= 26.1 {
    private fun blitBadge(graphics: GuiGraphicsExtractor, texture: Identifier, x: Int, y: Int, width: Int, height: Int, texW: Int, texH: Int) {
    //?} elif > 1.8.9 {
    /*private fun blitBadge(graphics: GuiGraphics, texture: Identifier, x: Int, y: Int, width: Int, height: Int, texW: Int, texH: Int) {
    *///?} else {
    /*private fun blitBadge(texture: Identifier, x: Int, y: Int, width: Int, height: Int, texW: Int, texH: Int) {
    *///?}
        //? if >= 1.21.8 {
        graphics.blit(
            //~ if >= 26.4 'RenderPipelines.GUI_TEXTURED' -> 'GuiPipeline.TEXTURED'
            GuiPipeline.TEXTURED,
            texture,
            x, y,
            0f, 0f,
            width, height,
            texW, texH,
            texW, texH,
        )
        //?} elif > 1.8.9 {
        /*RenderSystem.enableBlend()
        graphics.blit(
            texture,
            x, y,
            width, height,
            0f, 0f,
            texW, texH,
            texW, texH,
        )
        RenderSystem.disableBlend()
        *///?} else {
        /*drawBadge(texture, x, y, width, height, texW, texH)
        *///?}
    }

    //? if = 1.8.9 {
    /*@JvmStatic
    fun drawBadge(texture: Identifier, x: Int, y: Int, width: Int, height: Int, texW: Int, texH: Int) {
        Minecraft.getInstance().textureManager.bind(texture)
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        GuiElement.drawTexture(x, y, 0f, 0f, texW, texH, width, height, texW.toFloat(), texH.toFloat())
    }

    const val LEGACY_CHAR = '\uE000'
    const val LEGACY_GAP = '\uE001'
    const val LEGACY_CHAR_ADVANCE = PAD_LEFT + BADGE_W
    const val LEGACY_GAP_ADVANCE = PAD_RIGHT

    @JvmStatic
    var inlineHidden: Boolean = false

    @JvmStatic
    fun drawInline(x: Float, y: Float, alpha: Float) {
        if (inlineHidden) return
        val bx = x + PAD_LEFT
        val by = y + BADGE_Y_OFFSET
        EmojiFont.drawLegacyQuad(BADGE_TEXTURE, bx, by, bx + BADGE_W, by + BADGE_H, 0f, 0f, 1f, 1f, alpha)
    }

    @JvmStatic
    fun decorateNameTag(name: String, entity: Entity): String {
        val owner = nameTagOwner(entity, name) ?: return name
        if (entity is ArmorStand) return standTag(entity, name) { "$LEGACY_CHAR$LEGACY_GAP$it" }
        if (entity is Player && NameplateBadges.placement(owner) == NameplateBadges.PLACED) return name
        return "$LEGACY_CHAR$LEGACY_GAP$name"
    }
    *///?}
    //?}
}
