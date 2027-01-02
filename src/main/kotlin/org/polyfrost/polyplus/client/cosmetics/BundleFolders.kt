package org.polyfrost.polyplus.client.cosmetics

import org.polyfrost.polyplus.client.utils.HashManager
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.HexFormat
import java.util.concurrent.ConcurrentHashMap

/** The extracted bundles on disk, with a digest of the files each one was extracted to */
internal class BundleFolders(private val baseDir: File) {
    private val digests = HashManager(baseDir.resolve("files.json"))
    private val repaired: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Runs [extract] on a folder next to the bundle's own, which stays usable until [replace]. Returns the digest of the files */
    fun extract(key: String, extract: (Path) -> Unit): String {
        val partial = partial(key)
        if (!partial.deleteRecursively()) throw IOException("Could not clear $partial")
        try {
            extract(partial.toPath())
            return digest(partial)
        } catch (error: Exception) {
            partial.deleteRecursively()
            throw error
        }
    }

    fun replace(key: String, digest: String) {
        val dir = baseDir.resolve(key)
        val partial = partial(key)
        if (!dir.deleteRecursively()) throw IOException("Could not replace $dir")
        try {
            Files.move(partial.toPath(), dir.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: IOException) {
            // Windows can't move a folder while a virus scanner has one of its files open
            partial.copyRecursively(dir, overwrite = true)
            partial.deleteRecursively()
        }
        digests.updateHash(key, digest)
    }

    /** Whether the files are as they were extracted. Folders from before digests were kept never are */
    fun intact(key: String): Boolean = try {
        digests.isCurrent(key, digest(baseDir.resolve(key)))
    } catch (_: IOException) {
        false
    }

    /**
     * Whether the files are damaged and may be downloaded again. Allowed once per key and hash until [forgetRepairs],
     * so files something keeps damaging, such as a virus scanner, are not downloaded forever
     */
    fun claimRepair(key: String, hash: String): Boolean = !intact(key) && repaired.add("$key:$hash")

    fun forgetRepairs() = repaired.clear()

    fun forget(key: String) = digests.remove(key)

    fun save() = digests.save()

    private fun partial(key: String): File = baseDir.resolve("$key$PARTIAL_SUFFIX")

    private fun digest(dir: File): String {
        val sha = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        dir.walkTopDown().filter(File::isFile).sortedBy { it.invariantSeparatorsPath }.forEach { file ->
            sha.update("${file.relativeTo(dir).invariantSeparatorsPath}\n${file.length()}\n".toByteArray(Charsets.UTF_8))
            file.inputStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    sha.update(buffer, 0, read)
                }
            }
        }
        return HexFormat.of().formatHex(sha.digest())
    }

    companion object {
        const val PARTIAL_SUFFIX = ".part"
    }
}
