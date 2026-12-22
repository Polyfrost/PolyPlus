package org.polyfrost.polyplus.client.gui.screens.settings

//? if > 1.8.9 {
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?} else {
/*import net.minecraft.client.gui.GuiGraphics
*///?}
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.components.events.GuiEventListener
import net.minecraft.client.gui.layouts.LinearLayout
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.OptionsSubScreen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import org.polyfrost.polyplus.client.gui.screens.Routed
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.mixin.client.access.SettingsOptionsSubScreenAccessor
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen as VanillaKeyBindsScreen

//? if >= 26.1 {
private typealias BindGraphics = GuiGraphicsExtractor
//?} else {
/*private typealias BindGraphics = GuiGraphics
*///?}

private const val HEADER_HEIGHT = 56
private const val ROW_HEIGHT = 22
private const val BUTTON_HEIGHT = 18
private const val MAX_ROW_WIDTH = 420
private const val KEY_WIDTH = 104
private const val RESET_WIDTH = 44
private const val FILTER_WIDTH = 120
private const val GAP = 4
private const val WHITE = -1
private const val GRAY = 0xFFA0A0A0.toInt()
private const val RED = 0xFFFF6B6B.toInt()
private const val YELLOW = 0xFFFFE066.toInt()
private const val HEADER_FILL = 0x30FFFFFF
private const val HEADER_HOVER_FILL = 0x58FFFFFF
private const val ROW_HOVER_FILL = 0x18FFFFFF

internal class KeyBindsScreen(parent: Screen) :
    OptionsSubScreen(parent, Minecraft.getInstance().options, Component.translatable("controls.keybinds.title")) {
    private var rows: List<KeyBindRow> = KeyBindsPlatform.rows()
    private var revision = KeyBindCapture.revision
    private var filter = KeyBindFilter.All
    private var binds: BindList? = null
    private val search = EditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.translatable("gui.recipebook.search_hint"))
    private val filterButton = button(Component.empty(), FILTER_WIDTH, 20) {
        filter = KeyBindFilter.entries[(filter.ordinal + 1) % KeyBindFilter.entries.size]
        refreshButtons()
        binds?.rebuild(true)
    }
    private val resetAll = button(Component.translatable("controls.resetAll"), 150, 20) { confirmReset() }

    override fun addTitle() {
        layout.headerHeight = HEADER_HEIGHT
        val header = layout.addToHeader(LinearLayout.vertical().spacing(6))
        header.defaultCellSetting().alignHorizontallyCenter()
        header.addChild(StringWidget(title, font))
        val tools = header.addChild(LinearLayout.horizontal().spacing(GAP))
        search.setHint(Component.literal("Search by name, key or mod").withStyle(ChatFormatting.DARK_GRAY))
        search.setResponder { binds?.rebuild(true) }
        tools.addChild(search)
        tools.addChild(filterButton)
    }

    override fun addContents() {
        binds = layout.addToContents(BindList())
        refreshButtons()
    }

    override fun addOptions() = Unit

    override fun addFooter() {
        val footer = layout.addToFooter(LinearLayout.horizontal().spacing(8))
        footer.addChild(resetAll)
        footer.addChild(button(CommonComponents.GUI_DONE, 150, 20) { onClose() })
    }

    override fun repositionElements() {
        search.width = rowWidth() - FILTER_WIDTH - GAP
        layout.arrangeElements()
        binds?.updateSize(width, layout)
    }

    override fun tick() {
        super.tick()
        if (revision == KeyBindCapture.revision) return
        revision = KeyBindCapture.revision
        rows = KeyBindsPlatform.rows()
        refreshButtons()
        binds?.refresh()
    }

    override fun removed() {
        KeyBindsPlatform.stop()
        super.removed()
    }

    private fun rowWidth(): Int = min(MAX_ROW_WIDTH, width - 50)

    private fun refreshButtons() {
        filterButton.message = Component.literal("Show: " + filter.label(rows))
        resetAll.active = rows.any { !it.isDefault }
    }

    private fun confirmReset() {
        ClientPlatform.setScreen(
            ConfirmScreen(
                { confirmed ->
                    if (confirmed) KeyBindsPlatform.resetAll()
                    ClientPlatform.setScreen(this)
                },
                Component.literal("Reset all key binds?"),
                Component.literal("Every key bind goes back to its default key. This can't be undone."),
                Component.translatable("controls.resetAll"),
                CommonComponents.GUI_CANCEL,
            ),
        )
    }

    private inner class BindList :
        ContainerObjectSelectionList<ListEntry>(Minecraft.getInstance(), this@KeyBindsScreen.width, layout.contentHeight, layout.headerHeight, ROW_HEIGHT) {
        // Entries are kept so that keyboard focus survives a rebuild.
        private val entries = HashMap<String, ListEntry>()

        init {
            rebuild(false)
        }

        override fun getRowWidth(): Int = this@KeyBindsScreen.rowWidth()

        fun rebuild(toTop: Boolean) {
            val query = search.value
            val narrowed = query.isNotBlank() || filter != KeyBindFilter.All
            val groups = groupKeyBinds(rows.filter { filter.accepts(it) && it.matches(query) })
            val shown = mutableListOf<ListEntry>()
            var mods = false
            for (group in groups) {
                if (!group.vanilla && !mods) {
                    mods = true
                    shown += LabelEntry("Mods")
                }
                val open = narrowed || KeyBindFolds.isOpen(group.id)
                val header = entries.getOrPut("group:" + group.id) { GroupEntry(group.id) } as GroupEntry
                header.update(group, open, !narrowed)
                shown += header
                if (open) group.rows.mapTo(shown) { row -> bindEntry(row) }
            }
            if (shown.isEmpty()) shown += LabelEntry("No key binds match")
            replaceEntries(shown)
            if (toTop) setScrollAmount(0.0)
            //? if >= 1.21.4 {
            else refreshScrollAmount()
            //?} else {
            /*else clampScrollAmount()
            *///?}
        }

        /** Updates rows where they are, so a bind that stops matching the filter doesn't vanish under the mouse. */
        fun refresh() {
            val byId = rows.associateBy { it.id }
            entries.values.forEach { entry ->
                when (entry) {
                    is BindEntry -> byId[entry.row.id]?.let(entry::update)
                    is GroupEntry -> entry.updateClashes(byId)
                    is LabelEntry -> Unit
                }
            }
        }

        private fun bindEntry(row: KeyBindRow): ListEntry =
            (entries.getOrPut(row.id) { BindEntry(row) } as BindEntry).also { it.update(row) }
    }

    private sealed class ListEntry : ContainerObjectSelectionList.Entry<ListEntry>() {
        protected val font: Font get() = Minecraft.getInstance().font
        protected abstract val widgets: List<AbstractWidget>

        protected abstract fun draw(ctx: BindGraphics, x: Int, y: Int, width: Int, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float)

        override fun children(): List<GuiEventListener> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        //? if >= 26.4 {
        override fun extractContent(ctx: GuiGraphicsExtractor, hovered: Boolean) =
            draw(ctx, contentX, y, contentWidth, ctx.mouseX(), ctx.mouseY(), hovered, ctx.partialTicks())
        //?} elif >= 26.1 {
        /*override fun extractContent(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) =
            draw(ctx, contentX, y, contentWidth, mouseX, mouseY, hovered, delta)
        *///?} elif >= 1.21.10 {
        /*override fun renderContent(ctx: GuiGraphics, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) =
            draw(ctx, contentX, y, contentWidth, mouseX, mouseY, hovered, delta)
        *///?} else {
        /*override fun render(ctx: GuiGraphics, index: Int, top: Int, left: Int, width: Int, height: Int, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) =
            draw(ctx, left, top - 2, width - 4, mouseX, mouseY, hovered, delta)
        *///?}

        protected fun text(ctx: BindGraphics, text: String, x: Int, y: Int, color: Int) {
            //? if >= 26.1 {
            ctx.text(font, text, x, y, color)
            //?} else {
            /*ctx.drawString(font, text, x, y, color)
            *///?}
        }

        protected fun widget(ctx: BindGraphics, widget: AbstractWidget, x: Int, y: Int, mouseX: Int, mouseY: Int, delta: Float) {
            widget.setPosition(x, y)
            //? if >= 26.4 {
            widget.extractRenderState(ctx)
            //?} elif >= 26.1 {
            /*widget.extractRenderState(ctx, mouseX, mouseY, delta)
            *///?} else {
            /*widget.render(ctx, mouseX, mouseY, delta)
            *///?}
        }

        protected fun fit(text: String, width: Int): String =
            if (font.width(text) <= width) text else font.plainSubstrByWidth(text, max(0, width - font.width("..."))).trimEnd() + "..."
    }

    private class LabelEntry(private val label: String) : ListEntry() {
        override val widgets: List<AbstractWidget> = emptyList()

        override fun draw(ctx: BindGraphics, x: Int, y: Int, width: Int, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) =
            text(ctx, label, x + (width - font.width(label)) / 2, y + 9, GRAY)
    }

    private inner class GroupEntry(val id: String) : ListEntry() {
        private var title = ""
        private var count = ""
        private var clashes = 0
        private var groupRows = emptyList<KeyBindRow>()
        private var open = false

        // Takes clicks, focus and narration for the whole row. The row draws itself.
        private val toggle = button(Component.empty(), 0, ROW_HEIGHT - 2) {
            KeyBindFolds.toggle(id)
            binds?.rebuild(false)
        }
        override val widgets = listOf(toggle)

        fun update(group: KeyBindGroup, open: Boolean, foldable: Boolean) {
            title = group.title
            count = group.rows.size.toString()
            this.open = open
            toggle.active = foldable
            toggle.message = Component.literal("$title, $count, " + if (open) "open" else "closed")
            groupRows = group.rows
            clashes = groupRows.count { it.conflicts.isNotEmpty() }
        }

        /** Recounts the rows the last rebuild put in this group, matching the rows left on screen. */
        fun updateClashes(fresh: Map<String, KeyBindRow>) {
            groupRows = groupRows.map { fresh[it.id] ?: it }
            clashes = groupRows.count { it.conflicts.isNotEmpty() }
        }

        override fun draw(ctx: BindGraphics, x: Int, y: Int, width: Int, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            toggle.setPosition(x, y + 1)
            toggle.width = width
            val lit = toggle.active && (hovered || toggle.isFocused)
            ctx.fill(x, y + 1, x + width, y + ROW_HEIGHT - 1, if (lit) HEADER_HOVER_FILL else HEADER_FILL)
            val textY = y + 7
            text(ctx, if (open) "▼" else "▶", x + 6, textY, if (toggle.active) WHITE else GRAY)
            val countX = x + width - 6 - font.width(count)
            text(ctx, count, countX, textY, GRAY)
            val clashText = if (clashes > 0) "$clashes clashing" else ""
            val clashX = countX - 8 - font.width(clashText)
            text(ctx, clashText, clashX, textY, RED)
            text(ctx, fit(title, clashX - x - 26), x + 20, textY, WHITE)
        }
    }

    private inner class BindEntry(var row: KeyBindRow) : ListEntry() {
        private val key = Button.builder(Component.empty()) { if (capturing()) KeyBindsPlatform.stop() else KeyBindsPlatform.start(row.id) }
            .size(KEY_WIDTH, BUTTON_HEIGHT)
            .createNarration {
                if (row.unbound) Component.translatable("narrator.controls.unbound", row.name)
                else Component.translatable("narrator.controls.bound", row.name, it.get())
            }
            .build()
        private val reset = Button.builder(Component.translatable("controls.reset")) { KeyBindsPlatform.reset(row.id) }
            .size(RESET_WIDTH, BUTTON_HEIGHT)
            .createNarration { Component.translatable("narrator.controls.reset", row.name) }
            .build()
        override val widgets get() = if (row.isDefault) listOf(key) else listOf(key, reset)

        private fun capturing(): Boolean = KeyBindCapture.target == row.id

        fun update(row: KeyBindRow) {
            this.row = row
            key.setTooltip(row.conflictText?.let { Tooltip.create(Component.literal(it)) })
            key.message = when {
                row.unbound -> Component.literal("Not bound").withStyle(ChatFormatting.GRAY)
                row.conflicts.isNotEmpty() -> Component.literal(row.key).withStyle(ChatFormatting.RED)
                else -> Component.literal(row.key)
            }
        }

        override fun draw(ctx: BindGraphics, x: Int, y: Int, width: Int, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            if (hovered) ctx.fill(x, y, x + width, y + ROW_HEIGHT, ROW_HOVER_FILL)
            val resetX = x + width - RESET_WIDTH - 2
            val keyX = resetX - GAP - KEY_WIDTH
            val textX = x + 20
            val textY = y + 7
            val space = keyX - 8 - textX
            if (capturing()) {
                key.message = Component.literal("> " + (KeyBindCapture.preview ?: "...") + " <").withStyle(ChatFormatting.YELLOW)
                // Not isMouseOver: on 26.4 it is false after keyboard input, so a click to cancel would bind Left Click.
                KeyBindCapture.overChip = mouseX in keyX until keyX + KEY_WIDTH && mouseY in y + 2 until y + 2 + key.height
                text(ctx, fit("Press a key, or Esc to unbind", space), textX, textY, YELLOW)
            } else {
                val name = fit(row.name, space)
                text(ctx, name, textX, textY, WHITE)
                if (row.conflicts.isNotEmpty()) drawClash(ctx, keyX - 8, textY, space - font.width(name) - 12)
            }
            widget(ctx, key, keyX, y + 2, mouseX, mouseY, delta)
            if (!row.isDefault) widget(ctx, reset, resetX, y + 2, mouseX, mouseY, delta)
        }

        private fun drawClash(ctx: BindGraphics, right: Int, y: Int, space: Int) {
            if (space < 40) return
            val more = row.conflicts.size - 1
            val label = fit("Same key as " + row.conflicts.first() + if (more > 0) " +$more" else "", space)
            text(ctx, label, right - font.width(label), y, RED)
        }
    }

    companion object {
        // Controlling swaps in its screen from a setScreen mixin, which can run before ours.
        private const val CONTROLLING_SCREEN = "com.blamejared.controlling.client.NewKeyBindsScreen"

        fun replace(screen: Screen): Routed? {
            val type = screen.javaClass
            if (type != VanillaKeyBindsScreen::class.java && type.name != CONTROLLING_SCREEN) return null
            val parent = (screen as SettingsOptionsSubScreenAccessor).`polyplus$lastScreen`() ?: return null
            return Routed.show(KeyBindsScreen(parent))
        }

        private fun button(label: Component, width: Int, height: Int, press: () -> Unit): Button =
            Button.builder(label) { press() }.size(width, height).build()
    }
}
//?}
