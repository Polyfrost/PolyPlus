package org.polyfrost.polyplus.client.featured

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.network.chat.Component
//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?} else
//import net.minecraft.client.gui.GuiGraphics as GuiGraphicsExtractor

object FeaturedServerVanillaRenderer {
    private const val SEGMENTS_X = 12
    private const val SEGMENTS_Y = 3
    private const val VANILLA_STATUS_RIGHT_GAP = 20
    private const val BUTTON_GAP = 5

    //~ if < 1.21.10 'CONTENT_INSET = 2' -> 'CONTENT_INSET = 0'
    private const val CONTENT_INSET = 2
    private const val SECTION_INSET = 4
    private const val SECTION_LABEL_GAP = 5
    private const val CROSS_SIZE = 5
    private const val STATUS_ICON_WIDTH = 10
    private const val STATUS_ICON_HEIGHT = 8
    private const val STATUS_ICON_RIGHT_GAP = 15
    private const val STAR_SIZE = 7
    private const val STAR_COLOR = 0xFFFFD700.toInt()
    private val STAR_ROWS = byteArrayOf(
        0b0001000,
        0b0011100,
        0b1111111,
        0b0111110,
        0b0011100,
        0b0110110,
        0b1100011,
    )
    private const val GLYPH_CAP_HEIGHT = 7
    private const val FOLDER_ARROW_WIDTH = 12
    private const val LINE_COLOR = 0xFF666666.toInt()
    private const val LABEL_COLOR = 0xFFAAAAAA.toInt()
    private const val ARROW_HOVER_COLOR = 0xFFFFFFFF.toInt()
    private const val ARROW_DISABLED_COLOR = 0xFF555555.toInt()

    @JvmStatic
    fun before(
        graphics: GuiGraphicsExtractor,
        row: FeaturedServerRowRegistry.Row,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        mouseX: Int,
        mouseY: Int,
    ) {
        row.bounds(x, y, width)
        if (row.header) {
            header(graphics, row, x, y, width, height, mouseX, mouseY)
            return
        }
        val server = row.server ?: return
        drawOutline(graphics, server.outlineStyle, x, y, width, height)
    }

    private fun header(
        graphics: GuiGraphicsExtractor,
        row: FeaturedServerRowRegistry.Row,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        mouseX: Int,
        mouseY: Int,
    ) {
        val label = headerLabel(row)
        val font = Minecraft.getInstance().font
        val labelWidth = font.width(label)
        val labelX = x + (width - labelWidth) / 2
        val labelY = y + (height - font.lineHeight) / 2
        val lineY = labelY + (font.lineHeight - 1) / 2
        graphics.fill(x + SECTION_INSET, lineY, maxOf(x + SECTION_INSET, labelX - SECTION_LABEL_GAP), lineY + 1, LINE_COLOR)
        val arrows = folderArrows(row) && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
        val lineEnd = x + width - SECTION_INSET - (if (arrows) 2 * FOLDER_ARROW_WIDTH + SECTION_LABEL_GAP else 0)
        graphics.fill(minOf(lineEnd, labelX + labelWidth + SECTION_LABEL_GAP), lineY, lineEnd, lineY + 1, LINE_COLOR)
        val folder = row.folder
        if (arrows && folder != null) {
            val shown = FeaturedServerRowRegistry.folders(row.list)
            val index = shown.indexOf(folder)
            val arrowX = x + width - SECTION_INSET - 2 * FOLDER_ARROW_WIDTH
            val hit = folderArrowHit(row, mouseX.toDouble())
            symbol(graphics, "\u25B2", arrowX + 2, labelY, arrowColor(index <= 0, hit < 0))
            symbol(graphics, "\u25BC", arrowX + FOLDER_ARROW_WIDTH + 2, labelY, arrowColor(index < 0 || index >= shown.size - 1, hit > 0))
        }
        text(graphics, label, labelX, labelY, LABEL_COLOR)
    }

    private fun arrowColor(disabled: Boolean, hovered: Boolean): Int =
        if (disabled) ARROW_DISABLED_COLOR else if (hovered) ARROW_HOVER_COLOR else LABEL_COLOR

    private fun text(graphics: GuiGraphicsExtractor, text: Component, x: Int, y: Int, color: Int) {
        //~ if < 26.1 'graphics.text(' -> 'graphics.drawString('
        graphics.text(Minecraft.getInstance().font, text, x, y, color)
    }

    private fun symbol(graphics: GuiGraphicsExtractor, symbol: String, x: Int, y: Int, color: Int) {
        //~ if < 26.1 'graphics.text(' -> 'graphics.drawString('
        graphics.text(Minecraft.getInstance().font, symbol, x, y, color)
    }

    private fun headerLabel(row: FeaturedServerRowRegistry.Row): Component {
        val folder = row.folder
        if (folder == null) {
            return Component.literal(if (ServerFolders.isSponsoredCollapsed()) "\u25B6 " else "\u25BC ")
                .append(Component.translatable("polyplus.featured.sponsored"))
        }
        return Component.literal((if (ServerFolders.isCollapsed(folder)) "\u25B6 " else "\u25BC ") + folder)
    }

    private fun folderArrows(row: FeaturedServerRowRegistry.Row): Boolean =
        row.folder != null && ServerFolders.sort() == ServerFolders.Sort.CUSTOM

    @JvmStatic
    fun folderArrowHit(row: FeaturedServerRowRegistry.Row, mouseX: Double): Int {
        if (!folderArrows(row)) return 0
        val arrowX = row.x + row.width - SECTION_INSET - 2 * FOLDER_ARROW_WIDTH
        if (mouseX < arrowX || mouseX >= arrowX + 2 * FOLDER_ARROW_WIDTH) return 0
        return if (mouseX < arrowX + FOLDER_ARROW_WIDTH) -1 else 1
    }

    @JvmStatic
    fun after(graphics: GuiGraphicsExtractor, row: FeaturedServerRowRegistry.Row, mouseX: Int, mouseY: Int) {
        val server = row.server
        if (row.header || server == null) return
        if (row.promoted) {
            val iconX = row.x + row.width - CONTENT_INSET - STATUS_ICON_RIGHT_GAP
            drawStar(graphics, iconX + (STATUS_ICON_WIDTH - STAR_SIZE) / 2, row.y + CONTENT_INSET + STATUS_ICON_HEIGHT + 4)
        }
        val dismissible = FeaturedServers.isMultiplayerDismissible(server.dismissalKey)
        val restorable = !row.promoted && FeaturedServers.isMultiplayerRestorable(server)
        if (!(row.promoted && dismissible) && !restorable) {
            row.dismissBounds(0, 0, 0, 0)
            return
        }
        val font = Minecraft.getInstance().font
        val label = if (restorable) Component.translatable("polyplus.featured.restore") else null
        val contentWidth = if (label != null) font.width(label) else CROSS_SIZE
        // both texts are null until the first ping answers
        val status: Component? = if (row.data.state() == ServerData.State.INCOMPATIBLE) row.data.version else row.data.status
        val statusWidth = if (status == null) 0 else font.width(status)
        val statusX = row.x + row.width - CONTENT_INSET - VANILLA_STATUS_RIGHT_GAP - statusWidth
        val contentX = statusX - BUTTON_GAP - contentWidth
        val contentY = row.y + CONTENT_INSET + 1
        row.dismissBounds(contentX - 2, contentY - 2, contentWidth + 4, 11)
        val color = if (row.dismissHit(mouseX.toDouble(), mouseY.toDouble())) ARROW_HOVER_COLOR else LABEL_COLOR
        if (label == null) {
            drawCross(graphics, contentX, contentY + (GLYPH_CAP_HEIGHT - CROSS_SIZE) / 2, color)
            return
        }
        text(graphics, label, contentX, contentY, color)
    }

    private fun drawStar(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        for (row in STAR_ROWS.indices) {
            val bits = STAR_ROWS[row].toInt()
            for (col in 0 until STAR_SIZE) {
                if (bits and (1 shl (STAR_SIZE - 1 - col)) == 0) continue
                graphics.fill(x + col, y + row, x + col + 1, y + row + 1, STAR_COLOR)
            }
        }
    }

    private fun drawCross(graphics: GuiGraphicsExtractor, x: Int, y: Int, color: Int) {
        for (i in 0 until CROSS_SIZE) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color)
            graphics.fill(x + CROSS_SIZE - 1 - i, y + i, x + CROSS_SIZE - i, y + i + 1, color)
        }
    }

    private fun drawOutline(graphics: GuiGraphicsExtractor, style: OutlineStyle, x: Int, y: Int, width: Int, height: Int) {
        if (style is OutlineStyle.None) return
        if (style !is OutlineStyle.Rainbow) {
            val color = FeaturedServerColors.colorAt(style, 0f, 0L)
            graphics.fill(x, y, x + width, y + 1, color)
            graphics.fill(x, y + height - 1, x + width, y + height, color)
            graphics.fill(x, y, x + 1, y + height, color)
            graphics.fill(x + width - 1, y, x + width, y + height, color)
            return
        }
        val now = System.nanoTime() / 1_000_000L
        val perimeter = maxOf(1, 2 * (width + height))
        horizontal(graphics, x, y, width, SEGMENTS_X, 0, perimeter, now, false)
        vertical(graphics, x + width - 1, y, height, SEGMENTS_Y, width, perimeter, now, false)
        horizontal(graphics, x, y + height - 1, width, SEGMENTS_X, width + height, perimeter, now, true)
        vertical(graphics, x, y, height, SEGMENTS_Y, 2 * width + height, perimeter, now, true)
    }

    private fun horizontal(graphics: GuiGraphicsExtractor, x: Int, y: Int, length: Int, segments: Int, distance: Int, perimeter: Int, now: Long, reverse: Boolean) {
        for (i in 0 until segments) {
            val start = i * length / segments
            val end = (i + 1) * length / segments
            val along = if (reverse) length - start else start
            val color = FeaturedServerColors.rainbowAt((distance + along) / perimeter.toFloat(), now)
            graphics.fill(x + start, y, x + maxOf(start + 1, end), y + 1, color)
        }
    }

    private fun vertical(graphics: GuiGraphicsExtractor, x: Int, y: Int, length: Int, segments: Int, distance: Int, perimeter: Int, now: Long, reverse: Boolean) {
        for (i in 0 until segments) {
            val start = i * length / segments
            val end = (i + 1) * length / segments
            val along = if (reverse) length - start else start
            val color = FeaturedServerColors.rainbowAt((distance + along) / perimeter.toFloat(), now)
            graphics.fill(x, y + start, x + 1, y + maxOf(start + 1, end), color)
        }
    }
}
//?} else {
/*import net.minecraft.ChatFormatting as VanillaChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.resources.language.I18n

object FeaturedServerVanillaRenderer {
    private const val SEGMENTS_X = 12
    private const val SEGMENTS_Y = 3
    private const val VANILLA_STATUS_RIGHT_GAP = 17
    private const val BUTTON_GAP = 5
    private const val SECTION_INSET = 4
    private const val SECTION_LABEL_GAP = 5
    private const val CROSS_SIZE = 5
    private const val STATUS_ICON_WIDTH = 10
    private const val STATUS_ICON_HEIGHT = 8
    private const val STATUS_ICON_RIGHT_GAP = 15
    private const val STAR_SIZE = 7
    private const val STAR_COLOR = 0xFFFFD700.toInt()
    private val STAR_ROWS = byteArrayOf(
        0b0001000,
        0b0011100,
        0b1111111,
        0b0111110,
        0b0011100,
        0b0110110,
        0b1100011,
    )
    private const val GLYPH_CAP_HEIGHT = 7
    private const val FOLDER_ARROW_WIDTH = 12
    private const val TRIANGLE_SIZE = 7
    private const val TRIANGLE_GAP = 4
    private const val LABEL_COLOR = 0xFFAAAAAA.toInt()
    private const val LINE_COLOR = 0xFF666666.toInt()
    private const val ARROW_HOVER_COLOR = 0xFFFFFFFF.toInt()
    private const val ARROW_DISABLED_COLOR = 0xFF555555.toInt()
    private const val PROTOCOL = 47

    fun folderHeader(header: FeaturedServerRowRegistry.FolderHeader, x: Int, y: Int, width: Int, height: Int, mouseX: Int, hovered: Boolean) {
        val arrows = hovered && folderArrows()
        val labelY = sectionHeader(header.folder, ServerFolders.isCollapsed(header.folder), x, y, width, height, arrows)
        if (!arrows) return
        val shown = header.list.`polyplus$folders`()
        val index = shown.indexOf(header.folder)
        val arrowX = x + width - SECTION_INSET - 2 * FOLDER_ARROW_WIDTH
        val hit = folderArrowHit(header, mouseX)
        triangleUp(arrowX + 2, labelY + 2, arrowColor(index <= 0, hit < 0))
        triangleDown(arrowX + FOLDER_ARROW_WIDTH + 2, labelY + 2, arrowColor(index < 0 || index >= shown.size - 1, hit > 0))
    }

    fun header(x: Int, y: Int, width: Int, height: Int) {
        sectionHeader(I18n.get("polyplus.featured.sponsored"), ServerFolders.isSponsoredCollapsed(), x, y, width, height, false)
    }

    private fun sectionHeader(label: String, collapsed: Boolean, x: Int, y: Int, width: Int, height: Int, arrows: Boolean): Int {
        val font = Minecraft.getInstance().font
        val contentWidth = TRIANGLE_SIZE + TRIANGLE_GAP + font.width(label)
        val contentX = x + (width - contentWidth) / 2
        val labelY = y + (height - font.lineHeight) / 2
        val lineY = labelY + (font.lineHeight - 1) / 2
        GuiElement.fill(x + SECTION_INSET, lineY, maxOf(x + SECTION_INSET, contentX - SECTION_LABEL_GAP), lineY + 1, LINE_COLOR)
        val lineEnd = x + width - SECTION_INSET - (if (arrows) 2 * FOLDER_ARROW_WIDTH + SECTION_LABEL_GAP else 0)
        GuiElement.fill(minOf(lineEnd, contentX + contentWidth + SECTION_LABEL_GAP), lineY, lineEnd, lineY + 1, LINE_COLOR)
        if (collapsed) triangleRight(contentX + 2, labelY, LABEL_COLOR) else triangleDown(contentX, labelY + 2, LABEL_COLOR)
        val _ = font.draw(label, contentX + TRIANGLE_SIZE + TRIANGLE_GAP, labelY, LABEL_COLOR)
        return labelY
    }

    private fun arrowColor(disabled: Boolean, hovered: Boolean): Int =
        if (disabled) ARROW_DISABLED_COLOR else if (hovered) ARROW_HOVER_COLOR else LABEL_COLOR

    private fun folderArrows(): Boolean = ServerFolders.sort() == ServerFolders.Sort.CUSTOM

    fun folderArrowHit(header: FeaturedServerRowRegistry.FolderHeader, mouseX: Int): Int {
        if (!folderArrows()) return 0
        val arrowX = header.x + header.width - SECTION_INSET - 2 * FOLDER_ARROW_WIDTH
        if (mouseX < arrowX || mouseX >= arrowX + 2 * FOLDER_ARROW_WIDTH) return 0
        return if (mouseX < arrowX + FOLDER_ARROW_WIDTH) -1 else 1
    }

    @JvmStatic
    fun triangleDown(x: Int, y: Int, color: Int) {
        for (row in 0 until (TRIANGLE_SIZE + 1) / 2) {
            GuiElement.fill(x + row, y + row, x + TRIANGLE_SIZE - row, y + row + 1, color)
        }
    }

    private fun triangleUp(x: Int, y: Int, color: Int) {
        val rows = (TRIANGLE_SIZE + 1) / 2
        for (row in 0 until rows) {
            GuiElement.fill(x + row, y + rows - 1 - row, x + TRIANGLE_SIZE - row, y + rows - row, color)
        }
    }

    private fun triangleRight(x: Int, y: Int, color: Int) {
        for (col in 0 until (TRIANGLE_SIZE + 1) / 2) {
            GuiElement.fill(x + col, y + col, x + col + 1, y + TRIANGLE_SIZE - col, color)
        }
    }

    @JvmStatic
    fun before(row: FeaturedServerRowRegistry.Row, x: Int, y: Int, width: Int, height: Int) {
        row.bounds(x, y, width)
        drawOutline(row.server.outlineStyle, x - 2, y - 2, width + 4, height + 4)
    }

    @JvmStatic
    fun after(row: FeaturedServerRowRegistry.Row, mouseX: Int, mouseY: Int) {
        if (row.promoted) {
            val iconX = row.x + row.width - STATUS_ICON_RIGHT_GAP
            drawStar(iconX + (STATUS_ICON_WIDTH - STAR_SIZE) / 2, row.y + STATUS_ICON_HEIGHT + 4)
        }
        val dismissible = FeaturedServers.isMultiplayerDismissible(row.server.dismissalKey)
        val restorable = !row.promoted && FeaturedServers.isMultiplayerRestorable(row.server)
        if (!(row.promoted && dismissible) && !restorable) {
            row.dismissBounds(0, 0, 0, 0)
            return
        }
        val font = Minecraft.getInstance().font
        val label = if (restorable) I18n.get("polyplus.featured.restore") else null
        val contentWidth = if (label != null) font.width(label) else CROSS_SIZE
        val data = row.data
        // both texts are null until the first ping answers
        val status: String? = if (data.protocol != PROTOCOL) VanillaChatFormatting.DARK_RED.toString() + data.version else data.status
        val statusWidth = font.width(status ?: "")
        val statusX = row.x + row.width - VANILLA_STATUS_RIGHT_GAP - statusWidth
        val contentX = statusX - BUTTON_GAP - contentWidth
        val contentY = row.y + 1
        row.dismissBounds(contentX - 2, contentY - 2, contentWidth + 4, 11)
        val color = if (row.dismissHit(mouseX.toDouble(), mouseY.toDouble())) ARROW_HOVER_COLOR else LABEL_COLOR
        if (label == null) {
            drawCross(contentX, contentY + (GLYPH_CAP_HEIGHT - CROSS_SIZE) / 2, color)
            return
        }
        val _ = font.draw(label, contentX, contentY, color)
    }

    private fun drawStar(x: Int, y: Int) {
        for (row in STAR_ROWS.indices) {
            val bits = STAR_ROWS[row].toInt()
            for (col in 0 until STAR_SIZE) {
                if (bits and (1 shl (STAR_SIZE - 1 - col)) == 0) continue
                GuiElement.fill(x + col, y + row, x + col + 1, y + row + 1, STAR_COLOR)
            }
        }
    }

    private fun drawCross(x: Int, y: Int, color: Int) {
        for (i in 0 until CROSS_SIZE) {
            GuiElement.fill(x + i, y + i, x + i + 1, y + i + 1, color)
            GuiElement.fill(x + CROSS_SIZE - 1 - i, y + i, x + CROSS_SIZE - i, y + i + 1, color)
        }
    }

    private fun drawOutline(style: OutlineStyle, x: Int, y: Int, width: Int, height: Int) {
        if (style is OutlineStyle.None) return
        if (style !is OutlineStyle.Rainbow) {
            val color = FeaturedServerColors.colorAt(style, 0f, 0L)
            GuiElement.fill(x, y, x + width, y + 1, color)
            GuiElement.fill(x, y + height - 1, x + width, y + height, color)
            GuiElement.fill(x, y, x + 1, y + height, color)
            GuiElement.fill(x + width - 1, y, x + width, y + height, color)
            return
        }
        val now = System.nanoTime() / 1_000_000L
        val perimeter = maxOf(1, 2 * (width + height))
        horizontal(x, y, width, SEGMENTS_X, 0, perimeter, now, false)
        vertical(x + width - 1, y, height, SEGMENTS_Y, width, perimeter, now, false)
        horizontal(x, y + height - 1, width, SEGMENTS_X, width + height, perimeter, now, true)
        vertical(x, y, height, SEGMENTS_Y, 2 * width + height, perimeter, now, true)
    }

    private fun horizontal(x: Int, y: Int, length: Int, segments: Int, distance: Int, perimeter: Int, now: Long, reverse: Boolean) {
        for (i in 0 until segments) {
            val start = i * length / segments
            val end = (i + 1) * length / segments
            val along = if (reverse) length - start else start
            val color = FeaturedServerColors.rainbowAt((distance + along) / perimeter.toFloat(), now)
            GuiElement.fill(x + start, y, x + maxOf(start + 1, end), y + 1, color)
        }
    }

    private fun vertical(x: Int, y: Int, length: Int, segments: Int, distance: Int, perimeter: Int, now: Long, reverse: Boolean) {
        for (i in 0 until segments) {
            val start = i * length / segments
            val end = (i + 1) * length / segments
            val along = if (reverse) length - start else start
            val color = FeaturedServerColors.rainbowAt((distance + along) / perimeter.toFloat(), now)
            GuiElement.fill(x, y + start, x + 1, y + maxOf(start + 1, end), color)
        }
    }
}
*///?}
