package org.polyfrost.polyplus.test

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.gui.replays.deleteFiles
import org.polyfrost.polyplus.compat.replay.FlashbackReplays
import org.polyfrost.polyplus.compat.replay.KeyframeReplays
import org.polyfrost.polyplus.compat.replay.ReplayEntry
import org.polyfrost.polyplus.compat.replay.ReplayModReplays
import org.polyfrost.polyplus.compat.replay.ReplayProvider

class ReplayDeleteTest {
    private val writing = KeyframeReplays.writing

    @BeforeEach
    fun keyframeIsIdle() {
        KeyframeReplays.writing = { false }
    }

    @AfterEach
    fun restoreKeyframe() {
        KeyframeReplays.writing = writing
    }

    private fun fill(root: Path, vararg names: String) = names.forEach {
        val file = root.resolve(it)
        Files.createDirectories(file.parent)
        Files.write(file, byteArrayOf(1))
    }

    private fun files(root: Path): Set<String> = Files.walk(root).use { stream ->
        stream.filter { Files.isRegularFile(it) }.toArray().mapTo(HashSet()) { root.relativize(it as Path).toString().replace('\\', '/') }
    }

    private fun entry(provider: ReplayProvider, path: Path, playable: Boolean = true) =
        ReplayEntry(provider, path, "Replay", null, null, 0L, 1L, { null }, playable, null)

    @Test
    fun `deleting a Flashback replay leaves everything beside it`(@TempDir root: Path) {
        fill(root, "folder/a.zip", "folder/a.zip.thumbs", "folder/a (1).zip", "folder/a/b.zip", "a.zip")

        assertTrue(entry(FlashbackReplays, root.resolve("folder/a.zip"), playable = false).deleteFiles(trash = false))

        assertEquals(setOf("folder/a.zip.thumbs", "folder/a (1).zip", "folder/a/b.zip", "a.zip"), files(root))
    }

    @Test
    fun `deleting a Replay Mod replay leaves everything beside it`(@TempDir root: Path) {
        fill(root, "a.mcpr", "a.mcpr.tmp/recording.tmcpr", "ab.mcpr")

        assertTrue(entry(ReplayModReplays, root.resolve("a.mcpr")).deleteFiles(trash = false))

        assertEquals(setOf("a.mcpr.tmp/recording.tmcpr", "ab.mcpr"), files(root))
    }

    @Test
    fun `deleting a Keyframe recording takes only its own thumbnails with it`(@TempDir root: Path) {
        fill(root, "a.pbrm", "a.pbrm.thumbs", "a.clip.pbrm", "a.clip.pbrm.thumbs", "b.pbrm", "b.pbrm.thumbs")

        assertTrue(entry(KeyframeReplays, root.resolve("a.pbrm")).deleteFiles(trash = false))

        assertEquals(setOf("a.clip.pbrm", "a.clip.pbrm.thumbs", "b.pbrm", "b.pbrm.thumbs"), files(root))
    }

    @Test
    fun `no Keyframe recording is deleted while Keyframe is writing one`(@TempDir root: Path) {
        fill(root, "a.pbrm", "a.pbrm.thumbs")
        val recording = entry(KeyframeReplays, root.resolve("a.pbrm"))

        KeyframeReplays.writing = { true }
        assertFalse(recording.deleteFiles(trash = false))
        KeyframeReplays.writing = writing
        assertFalse(recording.deleteFiles(trash = false), "an unreadable recorder counts as writing")

        assertEquals(setOf("a.pbrm", "a.pbrm.thumbs"), files(root))
    }

    @Test
    fun `a Keyframe clip file is never deleted`(@TempDir root: Path) {
        fill(root, "a.clip.pbrm", "a.clip.pbrm.thumbs")

        assertFalse(entry(KeyframeReplays, root.resolve("a.clip.pbrm")).deleteFiles(trash = false))

        assertEquals(setOf("a.clip.pbrm", "a.clip.pbrm.thumbs"), files(root))
    }

    @Test
    fun `a replay that can't be deleted keeps its thumbnails`(@TempDir root: Path) {
        fill(root, "a.pbrm/locked", "a.pbrm.thumbs")
        val folder = root.resolve("a.pbrm").toFile()
        folder.setWritable(false)
        try {
            assumeFalse(Files.isWritable(folder.toPath()))
            assertFalse(entry(KeyframeReplays, folder.toPath()).deleteFiles(trash = false))
        } finally {
            folder.setWritable(true)
        }

        assertEquals(setOf("a.pbrm/locked", "a.pbrm.thumbs"), files(root))
    }
}
