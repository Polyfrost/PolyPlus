package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.cosmetics.BundleFolders
import java.io.File
import java.io.IOException

class BundleFoldersTest {
    @TempDir
    lateinit var baseDir: File

    private val cape get() = baseDir.resolve("$KEY/textures/cape.png")

    private fun BundleFolders.store(content: String) {
        val digest = extract(KEY) { dir ->
            val file = dir.resolve("textures/cape.png").toFile()
            file.parentFile.mkdirs()
            file.writeText(content)
        }
        replace(KEY, digest)
    }

    @Test
    fun `extracted files are intact after a restart`() {
        BundleFolders(baseDir).run {
            store("cape")
            save()
        }
        assertTrue(BundleFolders(baseDir).intact(KEY))
    }

    @Test
    fun `truncated or missing files are not intact until replaced`() {
        val folders = BundleFolders(baseDir)
        folders.store("cape")
        cape.writeText("ca")
        assertFalse(folders.intact(KEY))
        cape.delete()
        assertFalse(folders.intact(KEY))
        folders.store("cape")
        assertTrue(folders.intact(KEY))
    }

    @Test
    fun `a folder from before digests were kept is not intact until replaced`() {
        cape.parentFile.mkdirs()
        cape.writeText("cape")
        val folders = BundleFolders(baseDir)
        assertFalse(folders.intact(KEY))
        folders.store("cape")
        folders.save()
        assertTrue(BundleFolders(baseDir).intact(KEY))
    }

    @Test
    fun `a failed extraction keeps the old files and leaves nothing behind`() {
        val folders = BundleFolders(baseDir)
        folders.store("cape")
        assertThrows(IOException::class.java) {
            folders.extract(KEY) { dir ->
                dir.toFile().mkdirs()
                dir.resolve("cape.png").toFile().writeText("ne")
                throw IOException("connection lost")
            }
        }
        assertEquals("cape", cape.readText())
        assertTrue(folders.intact(KEY))
        assertEquals(listOf(KEY), baseDir.list()?.toList())
    }

    private companion object {
        const val KEY = "bundle-0011223344556677"
    }
}
