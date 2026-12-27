package org.polyfrost.polyplus.client.gui.screens.packs

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
//? if > 1.8.9 {
import net.minecraft.client.Minecraft
//?}

internal class PackFolderMeta(val description: String, val hidden: Boolean, val icon: String?)

internal class PackFolder(val path: String, val name: String, val description: String, val packs: List<PackItem>, val linked: Int = 0) {
    val enabled: Int get() = packs.count { it.selected }
}

internal class PackFolders(private val session: PackSession) {
    private val metas = ConcurrentHashMap<String, PackFolderMeta>()
    private val listings = ConcurrentHashMap<String, List<String>>()

    private var links: Map<String, String> = emptyMap()
    private var reading: CompletableFuture<Map<String, String>>? = null

    fun clear() {
        metas.clear()
        listings.clear()
        reading = null
    }

    /** Answers from the last finished read, so a page that shows this must refresh when [linksChanged]. */
    fun linkedFolderOf(id: String): String? {
        val _ = readLinks()
        return links[id]
    }

    fun linksChanged(): Boolean = reading?.isDone == true && finishLinks()

    fun finishLinks(): Boolean {
        val read = readLinks().join()
        if (read == links) return false
        links = read
        return true
    }

    fun remapLinks(renames: Map<String, String>): Boolean {
        if (renames.isEmpty()) return true
        val _ = finishLinks()
        links = links.mapKeys { renames[it.key] ?: it.key }
        return PackLinks.remap(session.packDir, MAX_DEPTH, renames)
    }

    fun unlink(ids: Collection<String>): Boolean {
        val _ = finishLinks()
        val targets = links.filterKeys { it in ids }
        if (targets.isEmpty()) return true
        links = links - targets.keys
        reading = null
        return PackLinks.unlink(session.packDir, MAX_DEPTH, targets)
    }

    private fun readLinks(): CompletableFuture<Map<String, String>> = reading ?: run {
        val dir = session.packDir
        if (PackBridges.packedPacksLinks) CompletableFuture.supplyAsync { PackLinks.read(dir, MAX_DEPTH) }
        else CompletableFuture.completedFuture(emptyMap())
    }.also { reading = it }

    fun children(all: List<PackItem>, parent: String): List<PackFolder> {
        val prefix = if (parent.isEmpty()) "" else "$parent/"
        val packIds = all.mapTo(HashSet()) { it.id }
        val names = LinkedHashSet<String>()
        for (item in all) {
            if (!item.folder.startsWith(prefix) || item.folder.length <= prefix.length) continue
            names.add(item.folder.substring(prefix.length).substringBefore('/'))
        }
        names.addAll(listing(parent).filter { "file/$prefix$it" !in packIds })
        return names
            .map { name ->
                val path = prefix + name
                val meta = meta(path)
                val packs = all.filter { it.folder == path || it.folder.startsWith("$path/") }
                PackFolder(path, name, meta.description, packs, packs.count { linkedFolderOf(it.id) == it.folder }) to meta.hidden
            }
            .filter { !it.second }
            .map { it.first }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun allPaths(all: List<PackItem>): List<String> {
        val out = ArrayList<String>()
        val ancestors = HashSet<Path>()
        fun walk(parent: String) {
            if (depthOf(parent) >= MAX_DEPTH) return
            for (child in children(all, parent)) {
                val real = runCatching { dir(child.path)?.toRealPath() }.getOrNull() ?: continue
                if (!ancestors.add(real)) continue
                out.add(child.path)
                walk(child.path)
                ancestors.remove(real)
            }
        }
        runCatching { session.packDir.toRealPath() }.getOrNull()?.let(ancestors::add)
        walk("")
        return out
    }

    fun directPacks(items: List<PackItem>, parent: String): List<PackItem> = items.filter { it.folder == parent }

    fun exists(path: String): Boolean = path.isEmpty() || dir(path) != null

    fun dir(path: String): Path? = runCatching { session.packDir.resolve(path) }.getOrNull()?.takeIf { Files.isDirectory(it) }

    fun iconFile(path: String): Path? {
        val dir = dir(path) ?: return null
        val names = listOfNotNull(meta(path).icon, "icon.png", "pack.png")
        return names.asSequence()
            .mapNotNull { runCatching { dir.resolve(it) }.getOrNull() }
            .firstOrNull { Files.isRegularFile(it) }
    }

    private fun listing(parent: String): List<String> = listings.computeIfAbsent(parent) {
        val dir = if (parent.isEmpty()) session.packDir else dir(parent) ?: return@computeIfAbsent emptyList()
        val ancestors = generateSequence(parent) { if (it.isEmpty()) null else it.substringBeforeLast('/', "") }
            .mapNotNull { runCatching { (if (it.isEmpty()) session.packDir else session.packDir.resolve(it)).toRealPath() }.getOrNull() }
            .toHashSet()
        runCatching {
            Files.list(dir).use { stream ->
                stream
                    .filter { Files.isDirectory(it) && !it.fileName.toString().startsWith(".") }
                    .filter { !Files.isRegularFile(it.resolve("pack.mcmeta")) }
                    .filter { !forbidden(it) }
                    .filter { runCatching { it.toRealPath() !in ancestors }.getOrDefault(false) }
                    .map { it.fileName.toString() }
                    .toList()
            }
        }.getOrDefault(emptyList())
    }

    private fun meta(path: String): PackFolderMeta = metas.computeIfAbsent(path) { read(it) }

    private fun read(path: String): PackFolderMeta {
        val file = dir(path)?.resolve(PACK_MANAGER_META)?.takeIf { Files.isRegularFile(it) } ?: return EMPTY
        val json = runCatching { Files.newBufferedReader(file).use { JsonParser.parseReader(it) } }.getOrNull() as? JsonObject ?: return EMPTY
        return PackFolderMeta(
            description = json.string("description") ?: "",
            hidden = json.get("hidden")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
            icon = json.string("icon"),
        )
    }

    private fun JsonObject.string(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString

    companion object {
        private const val PACK_MANAGER_META = "folder.json"
        private val EMPTY = PackFolderMeta("", false, null)

        const val MAX_DEPTH = 6

        const val TOO_DEEP = "Folders can only go 6 levels deep."

        fun depthOf(path: String): Int = if (path.isEmpty()) 0 else path.count { it == '/' } + 1

        fun canHoldPacks(path: String): Boolean = depthOf(path) <= MAX_DEPTH

        fun canAddFolder(parent: String): Boolean = depthOf(parent) < MAX_DEPTH

        fun relative(id: String): String? = id.takeIf { it.startsWith("file/") }?.removePrefix("file/")

        fun folderOf(id: String): String = relative(id)?.substringBeforeLast('/', "") ?: ""

        fun parentOf(path: String): String = path.substringBeforeLast('/', "")

        fun nameOf(path: String): String = path.substringAfterLast('/')

        const val MAX_LINK_HOPS = 40

        fun forbidden(dir: Path): Boolean {
            //? if > 1.8.9 {
            return runCatching {
                val validator = Minecraft.getInstance().directoryValidator()
                var link = dir
                var hops = 0
                while (Files.isSymbolicLink(link)) {
                    //~ if >= 26.4 'validator.validateSymlink(link).isNotEmpty()' -> 'runCatching { validator.validateAndResolveLink(link) }.isFailure'
                    if (hops++ >= MAX_LINK_HOPS || runCatching { validator.validateAndResolveLink(link) }.isFailure) return true
                    link = link.resolveSibling(Files.readSymbolicLink(link))
                }
                false
            }.getOrDefault(true)
            //?} else {
            /*return false
            *///?}
        }

        fun join(parent: String, name: String): String = if (parent.isEmpty()) name else "$parent/$name"
    }
}
