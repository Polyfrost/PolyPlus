package org.polyfrost.polyplus.test

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.gui.replays.DeleteResult
import org.polyfrost.polyplus.client.gui.replays.deleteFile
import org.polyfrost.polyplus.compat.replay.FlashbackReplays
import org.polyfrost.polyplus.compat.replay.KeyframeReplays
import org.polyfrost.polyplus.compat.replay.ReplayEntry
import org.polyfrost.polyplus.compat.replay.ReplayModReplays
import org.polyfrost.polyplus.compat.replay.ReplayProvider

class ReplayDeleteTest {
    private fun fill(root: Path, vararg names: String) = names.forEach {
        val file = root.resolve(it)
        Files.createDirectories(file.parent)
        Files.write(file, byteArrayOf(1))
    }

    private fun files(root: Path): Set<String> = Files.walk(root).use { stream ->
        stream.filter { Files.isRegularFile(it) }.toArray().mapTo(HashSet()) { root.relativize(it as Path).toString().replace('\\', '/') }
    }

    private fun entry(provider: ReplayProvider, path: Path, playable: Boolean = true) =
        ReplayEntry(provider, path, "Replay", null, null, Files.getLastModifiedTime(path).toMillis(), Files.size(path), { null }, playable, null)

    @Test
    fun `deleting a Flashback replay leaves everything beside it`(@TempDir root: Path) {
        fill(root, "folder/a.zip", "folder/a.zip.thumbs", "folder/a (1).zip", "folder/a/b.zip", "a.zip")

        assertEquals(DeleteResult.DELETED, entry(FlashbackReplays, root.resolve("folder/a.zip"), playable = false).deleteFile(trash = false))

        assertEquals(setOf("folder/a.zip.thumbs", "folder/a (1).zip", "folder/a/b.zip", "a.zip"), files(root))
    }

    @Test
    fun `deleting a Replay Mod replay leaves everything beside it`(@TempDir root: Path) {
        fill(root, "a.mcpr", "a.mcpr.tmp/recording.tmcpr", "ab.mcpr")

        assertEquals(DeleteResult.DELETED, entry(ReplayModReplays, root.resolve("a.mcpr")).deleteFile(trash = false))

        assertEquals(setOf("a.mcpr.tmp/recording.tmcpr", "ab.mcpr"), files(root))
    }

    @Test
    fun `a replay with another size than the listed one is kept`(@TempDir root: Path) {
        fill(root, "a.zip")
        val path = root.resolve("a.zip")
        val listed = entry(FlashbackReplays, path)
        val modified = Files.getLastModifiedTime(path)
        Files.write(path, byteArrayOf(1, 2))
        Files.setLastModifiedTime(path, modified)

        assertEquals(DeleteResult.CHANGED, listed.deleteFile(trash = false))
        assertEquals(DeleteResult.CHANGED, listed.deleteFile(trash = true))

        assertEquals(setOf("a.zip"), files(root))
    }

    @Test
    fun `a replay with another date than the listed one is kept`(@TempDir root: Path) {
        fill(root, "a.mcpr")
        val path = root.resolve("a.mcpr")
        val listed = entry(ReplayModReplays, path)
        Files.setLastModifiedTime(path, FileTime.fromMillis(listed.modified + 5_000L))

        assertEquals(DeleteResult.CHANGED, listed.deleteFile(trash = false))

        assertEquals(setOf("a.mcpr"), files(root))
    }

    @Test
    fun `a folder in the replay's place is kept`(@TempDir root: Path) {
        fill(root, "a.zip/b.zip")

        assertEquals(DeleteResult.CHANGED, entry(FlashbackReplays, root.resolve("a.zip")).deleteFile(trash = false))

        assertEquals(setOf("a.zip/b.zip"), files(root))
    }

    @Test
    fun `a replay that is already gone counts as deleted`(@TempDir root: Path) {
        fill(root, "a.zip", "b.zip")
        val listed = entry(FlashbackReplays, root.resolve("a.zip"))
        Files.delete(listed.path)

        assertEquals(DeleteResult.DELETED, listed.deleteFile(trash = false))

        assertEquals(setOf("b.zip"), files(root))
    }

    @Test
    fun `a Keyframe recording is never deleted`(@TempDir root: Path) {
        fill(root, "a.pbrm", "a.pbrm.thumbs", "a.clip.pbrm")

        assertEquals(DeleteResult.FAILED, entry(KeyframeReplays, root.resolve("a.pbrm")).deleteFile(trash = false))

        assertEquals(setOf("a.pbrm", "a.pbrm.thumbs", "a.clip.pbrm"), files(root))
    }
}
