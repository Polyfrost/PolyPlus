package org.polyfrost.polyplus.client.gui.screens.packs

//? if > 1.8.9 {
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.CompletableFuture
import net.minecraft.server.packs.repository.PackRepository
import net.minecraft.server.packs.repository.RepositorySource

internal data class PackStamp(val size: Long, val modified: Long)

/**
 * Remembers which pack files each folder source saw on its last scan. Scanning opens every pack and runs other mods'
 * hooks, which are not thread safe, so it has to stay on the render thread and is only worth repeating after a change.
 */
object PackScans {
    private class Scan(val folder: Path, val started: Long, val stamps: CompletableFuture<Map<Path, PackStamp>>)

    private val FIXED_SOURCES = listOf("net.minecraft.", "net.fabricmc.")

    private val scans = Collections.synchronizedMap(WeakHashMap<RepositorySource, Scan>())

    private val modPacks = WeakHashMap<RepositorySource, Set<String>>()

    @JvmStatic
    fun record(source: RepositorySource, folder: Path) {
        scans[source] = Scan(folder, System.currentTimeMillis(), CompletableFuture.supplyAsync { stamps(folder) })
    }

    internal fun outdated(repository: PackRepository): CompletableFuture<Boolean> {
        val known = repository.sources.mapNotNull { scans[it] }
        if (known.isEmpty() || changedByMods(repository)) return CompletableFuture.completedFuture(true)
        return CompletableFuture.supplyAsync { known.any { changed(it.stamps.join(), stamps(it.folder), it.started) } }.exceptionally { true }
    }

    // the first walk runs next to the scan, so a file as new as the scan may have been read before it changed
    internal fun changed(before: Map<Path, PackStamp>, now: Map<Path, PackStamp>, started: Long): Boolean =
        now != before || before.values.any { it.modified >= started }

    private fun changedByMods(repository: PackRepository): Boolean {
        val others = repository.sources.filter { source -> source !in scans && FIXED_SOURCES.none { source.javaClass.name.startsWith(it) } }
        var changed = false
        for (source in others) {
            val ids = HashSet<String>()
            source.loadPacks { ids += it.id }
            val before = modPacks.put(source, ids) ?: ids
            if (ids != before || ids.any { !repository.isAvailable(it) }) changed = true
        }
        return changed
    }

    internal fun stamps(folder: Path): Map<Path, PackStamp> = HashMap<Path, PackStamp>().also { walk(folder, 0, it, HashSet()) }

    private fun walk(dir: Path, depth: Int, out: MutableMap<Path, PackStamp>, ancestors: MutableSet<Path>) {
        if (depth > PackFolders.MAX_DEPTH) return
        val real = runCatching { dir.toRealPath() }.getOrNull() ?: return
        if (!ancestors.add(real)) return
        val children = runCatching { Files.newDirectoryStream(dir).use { it.toList() } }.getOrDefault(emptyList())
        for (child in children) {
            if (Files.isSymbolicLink(child) && PackFolders.forbidden(child)) continue
            val attributes = attributesOf(child) ?: continue
            val name = child.fileName.toString()
            if (attributes.isDirectory) {
                val meta = attributesOf(child.resolve("pack.mcmeta"))?.takeIf { it.isRegularFile }
                if (meta != null) out[child] = stamp(meta) else if (!name.startsWith(".")) walk(child, depth + 1, out, ancestors)
            } else if (name.endsWith(".zip")) {
                out[child] = stamp(attributes)
            }
        }
        ancestors.remove(real)
    }

    private fun stamp(attributes: BasicFileAttributes) = PackStamp(attributes.size(), attributes.lastModifiedTime().toMillis())

    private fun attributesOf(path: Path): BasicFileAttributes? =
        runCatching { Files.readAttributes(path, BasicFileAttributes::class.java) }.getOrNull()
}
//?}
