package org.polyfrost.polyplus.client.gui.panorama

//? if >= 1.21.11 {
//? if >= 26.4 {
import net.minecraft.client.renderer.texture.CubemapTextureProvider
//?} else
//import net.minecraft.client.renderer.texture.CubeMapTexture
import net.minecraft.client.renderer.texture.MipmapStrategy
import net.minecraft.client.renderer.texture.TextureContents
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection
import net.minecraft.resources.Identifier
import net.minecraft.server.packs.resources.ResourceManager
import org.polyfrost.polyplus.client.render.NativeImage
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
//?}

//? if >= 26.4 {
internal class DiskCubeMapTexture(private val dir: Path) : CubemapTextureProvider() {
//?} elif >= 1.21.11 {
/*internal class DiskCubeMapTexture(id: Identifier, private val dir: Path) : CubeMapTexture(id) {
*///?} else
/*internal class DiskCubeMapTexture {*/
    //? if >= 1.21.11 {
    var failure: Throwable? = null
        private set

    //? if >= 26.4 {
    // TextureManager logs load failures and shows the missing texture instead, so they are kept to discard the pack
    override fun prepareState(resourceManager: ResourceManager, identifier: Identifier): TextureContents =
        runCatching { loadFaces(resourceManager) }.onFailure { failure = it }.getOrThrow()
    //?} else {
    /*override fun loadContents(resourceManager: ResourceManager): TextureContents =
        runCatching { loadFaces(resourceManager) }.getOrElse {
            failure = it
            CustomPanorama.discardAfterReload(dir, it)
            TextureContents(NativeImage(1, FACE_ORDER.size, false), METADATA)
        }
    *///?}

    private fun loadFaces(resourceManager: ResourceManager): TextureContents {
        CustomPanorama.refreshPackOverride(resourceManager)
        var stacked: NativeImage? = null
        var width = 0
        var height = 0

        try {
            FACE_ORDER.forEachIndexed { slot, face ->
                readFace(face).use { image ->
                    if (slot == 0) {
                        width = image.width
                        height = image.height
                        if (width != height) {
                            throw IOException("Panorama face $face is ${width}x$height, expected a square texture")
                        }
                        stacked = NativeImage(width, height * FACE_ORDER.size, false)
                    } else if (image.width != width || image.height != height) {
                        throw IOException(
                            "Panorama face $face is ${image.width}x${image.height}, expected ${width}x$height",
                        )
                    }
                    image.copyRect(stacked!!, 0, 0, 0, slot * height, width, height, false, true)
                }
            }
        } catch (t: Throwable) {
            stacked?.close()
            throw t
        }

        return TextureContents(stacked!!, METADATA)
    }

    private fun readFace(index: Int): NativeImage =
        Files.newInputStream(dir.resolve("panorama_$index.png")).use(NativeImage::read)

    private companion object {
        val FACE_ORDER = intArrayOf(1, 3, 5, 4, 0, 2)
        val METADATA = TextureMetadataSection(true, false, MipmapStrategy.MEAN, 0.0f)
    }
    //?}
}
