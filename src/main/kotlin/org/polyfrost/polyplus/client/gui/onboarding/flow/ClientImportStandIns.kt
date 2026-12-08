package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.gson.JsonObject
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRect
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.absoluteAt
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.PolyColor
//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.polyfrost.compose.minecraft.mc.McSpriteKind
import org.polyfrost.compose.minecraft.mc.McSpriteRegion
import org.polyfrost.compose.minecraft.mc.NodeMcItemIcon
import org.polyfrost.compose.minecraft.mc.NodeMcSprite
//?}

/**
 * VanillaHUD's elements replay what the game itself drew in its HUD pass, which a picture
 * outside the game doesn't have; these draw the same look with what a server would show
 */
internal val STAND_INS: Map<String, @Composable (JsonObject?) -> Unit> = mapOf(
    "org.polyfrost.vanillahud.hud.BossBarHud" to { _ -> BossBarStandIn() },
    "org.polyfrost.vanillahud.hud.ScoreboardHud" to { settings -> ScoreboardStandIn(settings) },
)

/** A boss partway through its health, as the game draws one */
@Composable
private fun BossBarStandIn() {
    NodeBox(PolyModifier.size(BAR_W, BAR_TOP + BAR_H)) {
        NodeMcText(BOSS_NAME, PolyColor.WHITE, true, 1f, PolyModifier.absoluteAt((BAR_W - textWidth(BOSS_NAME)) / 2f, 0f))
        //? if > 1.8.9 {
        NodeMcSprite("boss_bar/pink_background", BAR_W, BAR_H, PolyModifier.absoluteAt(0f, BAR_TOP), McSpriteKind.GuiSprite)
        val filled = BAR_W * BOSS_HEALTH
        NodeMcSprite(
            "boss_bar/pink_progress", filled, BAR_H, PolyModifier.absoluteAt(0f, BAR_TOP), McSpriteKind.GuiSprite,
            McSpriteRegion(0f, 0f, filled, BAR_H, BAR_W, BAR_H),
        )
        //?} else {
        /*NodeRect(PolyColor(BOSS_PINK), PolyModifier.absoluteAt(0f, BAR_TOP).size(BAR_W * BOSS_HEALTH, BAR_H))
        *///?}
    }
}

/**
 * A sidebar like a minigame server's: the game, its timer, the teams, the player's stats and the
 * server's address. The red numbers show only when the player kept them always on, as a server
 * that numbers its lines in order has them hidden otherwise
 */
@Composable
private fun ScoreboardStandIn(settings: JsonObject?) {
    // VanillaHUD's points: hidden, shown when they aren't just a count, or always
    val points = settings?.get("scoreboardPoints")?.takeIf { it.isJsonPrimitive }?.asInt ?: 1
    val showPoints = points == ALWAYS_POINTS
    val widths = remember { SCORE_LINES.map(::textWidth) }
    val pointWidth = if (showPoints) textWidth(" ") + textWidth(SCORE_LINES.size.toString()) else 0f
    val width = maxOf(widths.max() + pointWidth, textWidth(SCORE_TITLE)) + LINE_PAD * 2f
    val height = LINE_H * (SCORE_LINES.size + 1)
    NodeBox(PolyModifier.size(width, height)) {
        NodeRect(PolyColor(TITLE_BACK), PolyModifier.absoluteAt(0f, 0f).size(width, LINE_H))
        NodeRect(PolyColor(LINES_BACK), PolyModifier.absoluteAt(0f, LINE_H).size(width, height - LINE_H))
        NodeMcText(SCORE_TITLE, PolyColor.WHITE, false, 1f, PolyModifier.absoluteAt((width - textWidth(SCORE_TITLE)) / 2f, 1f))
        SCORE_LINES.forEachIndexed { i, line ->
            val y = LINE_H * (i + 1) + 1f
            if (line.isNotEmpty()) NodeMcText(line, PolyColor.WHITE, false, 1f, PolyModifier.absoluteAt(LINE_PAD, y))
            if (showPoints) {
                val value = (SCORE_LINES.size - i).toString()
                NodeMcText(value, PolyColor(SCORE_RED), false, 1f, PolyModifier.absoluteAt(width - LINE_PAD - textWidth(value), y))
            }
        }
    }
}

/**
 * The game's own HUD along the bottom: armor, health, hunger, experience and a hotbar with a
 * player's kit in it. [VANILLA_W] by [VANILLA_H] GUI pixels, centred on the screen's bottom edge
 */
@Composable
internal fun VanillaHudStandIn() {
    //? if > 1.8.9 {
    val kit = remember { hotbarKit() }
    NodeBox(PolyModifier.size(VANILLA_W, VANILLA_H)) {
        val left = 1f
        // Armor, then health on the left; hunger on the right, filling from the right
        icons(ARMOR_POINTS, left, 0f, "hud/armor_full", "hud/armor_half", "hud/armor_empty", fromRight = false)
        repeat(ICONS) { i -> sprite("hud/heart/container", left + i * ICON_STEP, HEARTS_Y, ICON, ICON) }
        icons(HEALTH_POINTS, left, HEARTS_Y, "hud/heart/full", "hud/heart/half", null, fromRight = false)
        // The game draws every shank's empty outline first, then the filled ones over it
        icons(0, left, HEARTS_Y, "hud/food_full", "hud/food_half", "hud/food_empty", fromRight = true)
        icons(FOOD_POINTS, left, HEARTS_Y, "hud/food_full", "hud/food_half", null, fromRight = true)
        // Experience, with the level over it in green outlined in black
        sprite("hud/experience_bar_background", left, XP_Y, HOTBAR_W, XP_H)
        val progress = HOTBAR_W * XP_PROGRESS
        NodeMcSprite(
            "hud/experience_bar_progress", progress, XP_H, PolyModifier.absoluteAt(left, XP_Y), McSpriteKind.GuiSprite,
            McSpriteRegion(0f, 0f, progress, XP_H, HOTBAR_W, XP_H),
        )
        val levelX = left + (HOTBAR_W - textWidth(XP_LEVEL)) / 2f
        for ((dx, dy) in OUTLINE) {
            NodeMcText(XP_LEVEL, PolyColor(BLACK), false, 1f, PolyModifier.absoluteAt(levelX + dx, LEVEL_Y + dy), literal = true)
        }
        NodeMcText(XP_LEVEL, PolyColor(XP_GREEN), false, 1f, PolyModifier.absoluteAt(levelX, LEVEL_Y), literal = true)
        // The hotbar, its first slot picked, and the kit in it
        sprite("hud/hotbar", left, HOTBAR_Y, HOTBAR_W, HOTBAR_H)
        sprite("hud/hotbar_selection", left - 1f, HOTBAR_Y - 1f, SELECTION_W, SELECTION_H)
        kit.forEachIndexed { i, stack ->
            if (!stack.isEmpty) {
                NodeMcItemIcon(stack, ITEM, PolyModifier.absoluteAt(left + SLOT_INSET + i * SLOT_STEP, HOTBAR_Y + SLOT_INSET))
            }
        }
    }
    //?}
}

//? if > 1.8.9 {
@Composable
private fun sprite(id: String, x: Float, y: Float, w: Float, h: Float) =
    NodeMcSprite(id, w, h, PolyModifier.absoluteAt(x, y), McSpriteKind.GuiSprite)

/** A row of ten icons showing [points] out of twenty, as the game halves them */
@Composable
private fun icons(points: Int, left: Float, y: Float, full: String, half: String, empty: String?, fromRight: Boolean) {
    repeat(ICONS) { i ->
        val id = when {
            points >= (i + 1) * 2 -> full
            points == i * 2 + 1 -> half
            else -> empty
        } ?: return@repeat
        val x = if (fromRight) left + HOTBAR_W - ICON - i * ICON_STEP else left + i * ICON_STEP
        sprite(id, x, y, ICON, ICON)
    }
}

private fun hotbarKit(): List<ItemStack> = runCatching {
    listOf(
        ItemStack(Items.DIAMOND_SWORD).also { wear(it, 0.3f) },
        ItemStack(Items.BOW).also { wear(it, 0.55f) },
        ItemStack(Items.IRON_PICKAXE).also { wear(it, 0.7f) },
        ItemStack(Items.END_STONE, 48),
        ItemStack(Items.ENDER_PEARL, 2),
        ItemStack(Items.GOLDEN_APPLE, 3),
        ItemStack(Items.ARROW, 24),
        ItemStack.EMPTY,
        ItemStack(Items.COOKED_BEEF, 12),
    )
}.getOrDefault(emptyList())
//?}

/** Wears [stack] down to [worn] of its durability gone, when it has durability */
internal fun wear(stack: Any?, worn: Float) {
    //? if > 1.8.9 {
    val item = stack as? ItemStack ?: return
    if (item.isDamageableItem) item.damageValue = (item.maxDamage * worn).toInt()
    //?}
}

/** [text]'s width in the game's font, colour codes and all */
private fun textWidth(text: String): Float =
    //? if > 1.8.9 {
    runCatching { Minecraft.getInstance().font.width(text).toFloat() }.getOrElse { roughWidth(text) }
    //?} else
    //roughWidth(text)

/** Near enough when the font isn't there: 6 pixels a character, colour codes left out */
private fun roughWidth(text: String): Float = text.replace(CODES, "").length * 6f - 1f

private val CODES = Regex("§.")

private const val BOSS_NAME = "Ender Dragon"
private const val BOSS_HEALTH = 0.62f
private const val SCORE_TITLE = "§e§lBED WARS"
private val SCORE_LINES = listOf(
    "§712/03/26 §8m42B",
    "",
    "§fDiamond II in §a4:32",
    "",
    "§cR §fRed: §a✔",
    "§9B §fBlue: §a✔ §7YOU",
    "§aG §fGreen: §a3",
    "§eY §fYellow: §c✘",
    "",
    "§fKills: §a7",
    "§fFinal Kills: §a2",
    "§fBeds Broken: §a1",
    "",
    "§ewww.hypixel.net",
)
private const val ALWAYS_POINTS = 2
private const val SCORE_RED = 0xFFFF5555.toInt()
private const val TITLE_BACK = 0x66000000
private const val LINES_BACK = 0x4C000000
private const val BOSS_PINK = 0xFFEC00B8.toInt()
private const val LINE_H = 9f
private const val LINE_PAD = 2f
private const val BAR_W = 182f
private const val BAR_H = 5f
private const val BAR_TOP = 10f

internal const val VANILLA_W = 184f
internal const val VANILLA_H = 49f
private const val HOTBAR_W = 182f
private const val HOTBAR_H = 22f
private const val HOTBAR_Y = VANILLA_H - HOTBAR_H
private const val SELECTION_W = 24f
private const val SELECTION_H = 23f
private const val SLOT_STEP = 20f
private const val SLOT_INSET = 3f
private const val ITEM = 16f
private const val ICONS = 10
private const val ICON = 9f
private const val ICON_STEP = 8f
private const val HEARTS_Y = 10f
private const val XP_Y = 20f
private const val XP_H = 5f
private const val LEVEL_Y = 14f
private const val XP_PROGRESS = 0.45f
private const val XP_LEVEL = "27"
private const val XP_GREEN = 0xFF80FF20.toInt()
private const val BLACK = 0xFF000000.toInt()
private val OUTLINE = listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)
private const val ARMOR_POINTS = 15
private const val HEALTH_POINTS = 17
private const val FOOD_POINTS = 17
