package org.polyfrost.polyplus.client.cosmetics

import org.polyfrost.polyplus.client.utils.HashManager
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.HexFormat

/** The extracted bundles on disk, with a digest of the files each one was extracted to */
internal class BundleFolders(private val baseDir: File) {
    private val digests = HashManager(baseDir.resolve("files.json"))

    /** Runs [extract] on a folder next to the bundle's own, which stays usable until [replace] */
    fun extract(key: String, extract: (Path) -> Unit) {
        val partial = partial(key)
        partial.deleteRecursively()
        try {
            extract(partial.toPath())
        } catch (error: Exception) {
            partial.deleteRecursively()
            throw error
        }
    }

    fun replace(key: String) {
        val dir = baseDir.resolve(key)
        val partial = partial(key)
        val digest = digest(partial)
        if (!dir.deleteRecursively()) throw IOException("Could not replace $dir")
        Files.move(partial.toPath(), dir.toPath(), StandardCopyOption.ATOMIC_MOVE)
        digests.updateHash(key, digest)
    }

    /** Whether the files are as they were extracted. Folders from before digests were kept never are */
    fun intact(key: String): Boolean = try {
        digests.isCurrent(key, digest(baseDir.resolve(key)))
    } catch (_: IOException) {
        false
    }

    fun forget(key: String) = digests.remove(key)

    fun save() = digests.save()

    private fun partial(key: String): File = baseDir.resolve("$key.part")

    private fun digest(dir: File): String {
        val sha = MessageDigest.getInstance("SHA-256")
        dir.walkTopDown().filter(File::isFile).sortedBy { it.invariantSeparatorsPath }.forEach { file ->
            val bytes = file.readBytes()
            sha.update("${file.relativeTo(dir).invariantSeparatorsPath}\n${bytes.size}\n".toByteArray(Charsets.UTF_8))
            sha.update(bytes)
        }
        return HexFormat.of().formatHex(sha.digest())
    }
}
