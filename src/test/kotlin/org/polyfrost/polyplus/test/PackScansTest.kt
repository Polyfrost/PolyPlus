package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.gui.screens.packs.PackScans

class PackScansTest {
    @Test
    fun `added, replaced and deleted packs change the stamps`(@TempDir root: Path) {
        val empty = PackScans.stamps(root)
        val zip = Files.writeString(root.resolve("a.zip"), "one")
        val added = PackScans.stamps(root)
        assertNotEquals(empty, added)

        Files.setLastModifiedTime(zip, FileTime.fromMillis(1_000))
        assertNotEquals(added, PackScans.stamps(root))

        Files.delete(zip)
        assertEquals(empty, PackScans.stamps(root))
    }

    @Test
    fun `a pack written during the scan counts as changed`(@TempDir root: Path) {
        val zip = Files.writeString(root.resolve("a.zip"), "one")
        Files.setLastModifiedTime(zip, FileTime.fromMillis(5_000))
        val stamps = PackScans.stamps(root)
        assertFalse(PackScans.changed(stamps, stamps, 6_000))
        assertTrue(PackScans.changed(stamps, stamps, 4_000))
        assertTrue(PackScans.changed(stamps, emptyMap(), 6_000))
    }

    @Test
    fun `packs in folders count and other files are ignored`(@TempDir root: Path) {
        val folder = Files.createDirectories(root.resolve("group/pack"))
        val before = PackScans.stamps(root)
        Files.writeString(root.resolve("a.zip.rpo"), "{}")
        assertEquals(before, PackScans.stamps(root))

        Files.writeString(folder.resolve("pack.mcmeta"), "{}")
        assertEquals(setOf(folder), PackScans.stamps(root).keys)
    }
}
//?}
