package org.polyfrost.polyplus.client.lobby

//? if > 1.8.9 {
import net.minecraft.resources.Identifier
//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor as Graphics
//?} else {
/*import net.minecraft.client.gui.GuiGraphics as Graphics
*///?}
//? if >= 1.21.8 {
import net.minecraft.client.renderer.RenderPipelines
//?} elif >= 1.21.4 {
/*import net.minecraft.client.renderer.RenderType
*///?}
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Vanilla hearts and hunger with an AppleSkin style saturation outline, shown while health is changing */
object LobbyHud {
    private const val HOLD = 60
    private const val FADE = 15
    private const val SLIDE = 5
    private const val LINGER = HOLD + FADE + SLIDE
    private const val OPAQUE = 255
    private const val MIN_ALPHA = 4
    private const val WHITE = 0xFFFFFF
    private const val ICON = 9
    private const val ICONS = 10
    private const val SPACING = 8
    private const val ROW = ICON + 1
    private const val ROW_WIDTH = (ICONS - 1) * SPACING + ICON
    private const val GAP = 2
    private const val SATURATION = 0xFFD83D
    private const val QUARTERS = 4

    private val OUTLINE = listOf(
        2 to 0, 3 to 0, 1 to 1, 4 to 1, 0 to 2, 5 to 2, 0 to 3, 6 to 3, 1 to 4, 6 to 4, 2 to 5, 6 to 5,
        3 to 6, 4 to 6, 5 to 6, 7 to 6, 6 to 7, 8 to 7, 6 to 8, 7 to 8,
    )

    private var seen: List<Float>? = null
    private var linger = 0
    private var tint = -1

    fun reset() {
        seen = null
        linger = 0
    }

    fun observe() {
        val now = listOf(LobbyHealth.health, LobbyHealth.food.toFloat(), LobbyHealth.saturation)
        linger = if (seen != null && now != seen) LINGER else (linger - 1).coerceAtLeast(0)
        seen = now
    }

    private val left: Float get() = linger - LobbyScene.partial()

    private val alpha: Float get() = ((left - SLIDE) / FADE).coerceIn(0f, 1f)

    /** How much room under the name tag the bars take, in GUI pixels */
    val lift: Float get() = if (linger <= 0) 0f else (ROWS * ROW + GAP) * (left / SLIDE).coerceIn(0f, 1f)

    private const val ROWS = 2

    fun render(graphics: Graphics, width: Int, height: Int) {
        val shown = (alpha * OPAQUE).toInt()
        if (linger <= 0 || shown <= MIN_ALPHA) return
        tint = shown shl 24 or WHITE
        val tag = LobbyScene.labels.firstOrNull { it.isLocal } ?: return
        val left = ((tag.x + 1f) * 0.5f * width).roundToInt() - ROW_WIDTH / 2
        val top = ((1f - tag.y) * 0.5f * height).roundToInt() - ROWS * ROW
        hearts(graphics, left, top)
        hunger(graphics, left + ROW_WIDTH - ICON, top + ROW)
    }

    private fun hearts(graphics: Graphics, left: Int, y: Int) {
        val health = ceil(LobbyHealth.health).toInt()
        for (i in 0 until ICONS) {
            val x = left + i * SPACING
            sprite(graphics, "heart/container", x, y)
            if (health > i * 2 + 1) sprite(graphics, "heart/full", x, y)
            if (health == i * 2 + 1) sprite(graphics, "heart/half", x, y)
        }
    }

    private fun hunger(graphics: Graphics, right: Int, y: Int) {
        val food = LobbyHealth.food
        for (i in 0 until ICONS) {
            val x = right - i * SPACING
            sprite(graphics, "food_empty", x, y)
            if (food > i * 2 + 1) sprite(graphics, "food_full", x, y)
            if (food == i * 2 + 1) sprite(graphics, "food_half", x, y)
            val share = ceil((LobbyHealth.saturation / 2f - i).coerceIn(0f, 1f) * QUARTERS) / QUARTERS
            val from = ICON - ceil(ICON * share).toInt()
            if (share <= 0f) continue
            for ((dx, dy) in OUTLINE) {
                if (dx >= from) graphics.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, (tint and WHITE.inv()) or SATURATION)
            }
        }
    }

    private fun sprite(graphics: Graphics, name: String, x: Int, y: Int) {
        val id = Identifier.withDefaultNamespace("hud/$name")
        //? if >= 1.21.8 {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, id, x, y, ICON, ICON, tint)
        //?} elif >= 1.21.4 {
        /*graphics.blitSprite(RenderType::guiTextured, id, x, y, ICON, ICON, tint)
        *///?} else {
        /*graphics.setColor(1f, 1f, 1f, (tint ushr 24) / OPAQUE.toFloat())
        graphics.blitSprite(id, x, y, ICON, ICON)
        graphics.setColor(1f, 1f, 1f, 1f)
        *///?}
    }
}
//?}
