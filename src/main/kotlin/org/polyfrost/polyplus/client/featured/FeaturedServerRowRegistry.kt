package org.polyfrost.polyplus.client.featured

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList
import net.minecraft.client.multiplayer.ServerData

object FeaturedServerRowRegistry {
    @JvmStatic
    fun register(
        entry: ServerSelectionList.OnlineServerEntry,
        list: ServerSelectionList,
        screen: JoinMultiplayerScreen,
        data: ServerData,
        server: FeaturedServer?,
        promoted: Boolean,
        header: Boolean,
    ): Row = Row(list, entry, screen, data, server, promoted, header, null).also { entry.`polyplus$setFeaturedRow`(it) }

    @JvmStatic
    fun registerFolder(
        entry: ServerSelectionList.OnlineServerEntry,
        list: ServerSelectionList,
        screen: JoinMultiplayerScreen,
        data: ServerData,
        folder: String,
    ): Row = Row(list, entry, screen, data, null, promoted = false, header = true, folder = folder).also { entry.`polyplus$setFeaturedRow`(it) }

    @JvmStatic
    fun get(entry: Any?): Row? = (entry as? FeaturedServerEntryAccess)?.`polyplus$featuredRow`()

    @JvmStatic
    fun promotedCount(list: ServerSelectionList): Int {
        var count = 0
        for (entry in list.children()) {
            val row = get(entry)
            if (row != null && row.promoted && !row.header) count++
        }
        return count
    }

    @JvmStatic
    fun folders(list: ServerSelectionList): List<String> {
        val folders = ArrayList<String>()
        for (entry in list.children()) {
            val folder = get(entry)?.folder
            if (folder != null) folders.add(folder)
        }
        return folders
    }

    @JvmStatic
    fun release(list: ServerSelectionList) {
        for (entry in list.children()) {
            if (get(entry) != null) entry.close()
        }
    }

    class Row internal constructor(
        @get:JvmName("list") val list: ServerSelectionList,
        @get:JvmName("entry") val entry: ServerSelectionList.OnlineServerEntry,
        @get:JvmName("screen") val screen: JoinMultiplayerScreen,
        @get:JvmName("data") val data: ServerData,
        // null on header rows
        @get:JvmName("server") val server: FeaturedServer?,
        @get:JvmName("promoted") val promoted: Boolean,
        @get:JvmName("header") val header: Boolean,
        // null unless this is a folder's header row
        @get:JvmName("folder") val folder: String?,
    ) {
        @get:JvmName("x")
        var x = 0
            private set

        @get:JvmName("y")
        var y = 0
            private set

        @get:JvmName("width")
        var width = 0
            private set
        private var dismissX = 0
        private var dismissY = 0
        private var dismissWidth = 0
        private var dismissHeight = 0
        private var lastClickMillis = 0L

        fun bounds(x: Int, y: Int, width: Int) {
            this.x = x
            this.y = y
            this.width = width
        }

        fun dismissBounds(x: Int, y: Int, width: Int, height: Int) {
            dismissX = x
            dismissY = y
            dismissWidth = width
            dismissHeight = height
        }

        fun dismissHit(mouseX: Double, mouseY: Double): Boolean =
            !header && dismissWidth > 0 &&
                mouseX >= dismissX && mouseX < dismissX + dismissWidth &&
                mouseY >= dismissY && mouseY < dismissY + dismissHeight

        fun registerClick(nowMillis: Long): Boolean {
            val doubleClick = nowMillis - lastClickMillis < DOUBLE_CLICK_MILLIS
            lastClickMillis = nowMillis
            return doubleClick
        }
    }

    private const val DOUBLE_CLICK_MILLIS = 250L
}
//?} else {
/*import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList
import net.minecraft.client.gui.widget.EntryListWidget
import net.minecraft.client.gui.widget.ServerListEntryWidget
import net.minecraft.client.multiplayer.ServerData as VanillaServerData
import java.lang.ref.WeakReference
import java.util.WeakHashMap

object FeaturedServerRowRegistry {
    private val ROWS = WeakHashMap<ServerListEntryWidget, Row>()

    @JvmStatic
    @Synchronized
    fun register(
        entry: ServerListEntryWidget,
        list: ServerSelectionList,
        screen: JoinMultiplayerScreen,
        data: VanillaServerData,
        server: FeaturedServer,
        promoted: Boolean,
    ): Row = Row(list, screen, data, server, promoted).also { ROWS[entry] = it }

    @JvmStatic
    @Synchronized
    fun get(entry: Any?): Row? = ROWS[entry as? ServerListEntryWidget ?: return null]

    @JvmStatic
    @Synchronized
    fun release(list: ServerSelectionList) {
        ROWS.values.removeIf { it.list === list }
    }

    class Header(private val list: ServerSelectionList) : EntryListWidget.Entry {
        override fun renderOutOfBounds(index: Int, x: Int, y: Int) {}

        override fun render(index: Int, x: Int, y: Int, width: Int, height: Int, mouseX: Int, mouseY: Int, hovered: Boolean) {
            FeaturedServerVanillaRenderer.header(x, y, width, height)
        }

        override fun mouseClicked(index: Int, mouseX: Int, mouseY: Int, button: Int, entryMouseX: Int, entryMouseY: Int): Boolean {
            if (button != 0) return false
            ServerFolders.toggleSponsored()
            list.`polyplus$rebuildFeaturedServers`()
            return true
        }

        override fun mouseReleased(index: Int, mouseX: Int, mouseY: Int, button: Int, entryMouseX: Int, entryMouseY: Int) {}
    }

    class FolderHeader(
        val list: ServerSelectionList,
        private val screen: JoinMultiplayerScreen,
        @get:JvmName("folder") val folder: String,
    ) : EntryListWidget.Entry {
        var x = 0
            private set
        var width = 0
            private set

        override fun renderOutOfBounds(index: Int, x: Int, y: Int) {}

        override fun render(index: Int, x: Int, y: Int, width: Int, height: Int, mouseX: Int, mouseY: Int, hovered: Boolean) {
            this.x = x
            this.width = width
            FeaturedServerVanillaRenderer.folderHeader(this, x, y, width, height, mouseX, hovered)
        }

        override fun mouseClicked(index: Int, mouseX: Int, mouseY: Int, button: Int, entryMouseX: Int, entryMouseY: Int): Boolean {
            if (button != 0) return false
            val move = FeaturedServerVanillaRenderer.folderArrowHit(this, mouseX)
            if (move != 0) ServerFolders.moveFolder(folder, move, list.`polyplus$folders`()) else ServerFolders.toggle(folder)
            list.`polyplus$rebuildFeaturedServers`()
            screen.moveToServer(list.currentServerIndex)
            return true
        }

        override fun mouseReleased(index: Int, mouseX: Int, mouseY: Int, button: Int, entryMouseX: Int, entryMouseY: Int) {}
    }

    // rows are values of a map weakly keyed by the entry, so they must not hold the list or screen strongly
    class Row internal constructor(
        list: ServerSelectionList,
        screen: JoinMultiplayerScreen,
        @get:JvmName("data") val data: VanillaServerData,
        @get:JvmName("server") val server: FeaturedServer,
        @get:JvmName("promoted") val promoted: Boolean,
    ) {
        private val listRef = WeakReference(list)
        private val screenRef = WeakReference(screen)

        @get:JvmName("list")
        val list: ServerSelectionList? get() = listRef.get()

        @get:JvmName("screen")
        val screen: JoinMultiplayerScreen? get() = screenRef.get()

        var x = 0
            private set
        var y = 0
            private set
        var width = 0
            private set
        private var dismissX = 0
        private var dismissY = 0
        private var dismissWidth = 0
        private var dismissHeight = 0

        fun bounds(x: Int, y: Int, width: Int) {
            this.x = x
            this.y = y
            this.width = width
        }

        fun dismissBounds(x: Int, y: Int, width: Int, height: Int) {
            dismissX = x
            dismissY = y
            dismissWidth = width
            dismissHeight = height
        }

        fun dismissHit(mouseX: Double, mouseY: Double): Boolean =
            dismissWidth > 0 &&
                mouseX >= dismissX && mouseX < dismissX + dismissWidth &&
                mouseY >= dismissY && mouseY < dismissY + dismissHeight
    }
}
*///?}
