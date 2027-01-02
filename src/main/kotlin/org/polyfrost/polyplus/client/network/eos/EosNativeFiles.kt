package org.polyfrost.polyplus.client.network.eos

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

object EosNativeFiles {
    private const val SDK = "EOSSDK-Win64-Shipping.dll"

    private val isWindowsArm64 = EosNativeSupport.platform == "windows-aarch64"

    /**
     * The EOS binding only knows the x64 SDK. It opens the SDK by name before unpacking its own copy,
     * and Windows answers that with a library of the same name that is already loaded.
     */
    fun loadArm64Sdk() {
        if (!isWindowsArm64) return
        val sdk = checkNotNull(extract(SDK)) { "The arm64 $SDK isn't bundled" }
        System.load(sdk.toString())
    }

    fun extract(name: String): Path? {
        val resource = if (isWindowsArm64) "natives/arm64/$name" else "natives/$name"
        val stream = EosNativeFiles::class.java.classLoader.getResourceAsStream(resource) ?: return null
        val base = Path.of(System.getProperty("java.io.tmpdir"), "polyplus-eos")
        val folder = Files.createDirectories(if (isWindowsArm64) base.resolve("arm64") else base)
        val target = folder.resolve(name)
        stream.use { input ->
            runCatching { Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING) }
                .onFailure { if (!Files.exists(target)) throw it }
        }
        return target.toAbsolutePath()
    }
}
