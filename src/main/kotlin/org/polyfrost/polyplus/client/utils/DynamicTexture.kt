package org.polyfrost.polyplus.client.utils

//? if >= 26.4-alpha {
/*import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.renderpearl.api.textures.GpuSampler
import com.mojang.renderpearl.api.textures.GpuTexture
import com.mojang.renderpearl.api.textures.GpuTextureView
import net.minecraft.client.renderer.texture.ExternalTextureProvider
import net.minecraft.client.renderer.texture.TextureHandle
import net.minecraft.client.renderer.texture.TextureManager
import net.minecraft.client.renderer.texture.TextureResources
import net.minecraft.resources.Identifier
import java.util.function.Supplier

/**
 * Stands in for vanilla's `DynamicTexture`, which 26.4 removed: a GPU texture backed by a CPU-side image that
 * [upload] copies over. It owns [pixels] and closes them with itself.
 */
class DynamicTexture(label: Supplier<String>, val pixels: NativeImage) : TextureHandle, AutoCloseable {
    private val resources = TextureResources.from2dImage(label, pixels)

    val texture: GpuTexture get() = resources.texture

    override fun textureView(): GpuTextureView = resources.textureView

    override fun sampler(): GpuSampler = resources.sampler

    fun upload() {
        pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture)
    }

    override fun close() {
        pixels.close()
        resources.close()
    }

    companion object {
        // 26.4's TextureManager no longer closes what it was handed, so registered textures are tracked to close on release
        private val registered = HashMap<Identifier, DynamicTexture>()

        internal fun register(id: Identifier, texture: DynamicTexture) {
            registered.put(id, texture)?.takeIf { it !== texture }?.close()
        }

        @JvmStatic
        fun released(id: Identifier) {
            registered.remove(id)?.close()
        }
    }
}

fun TextureManager.register(id: Identifier, texture: DynamicTexture) {
    registerProvider(id, ExternalTextureProvider(texture) { selfId, dir -> texture.pixels.writeToFile(dir.resolve(selfId.toDebugFileName() + ".png")) })
    DynamicTexture.register(id, texture)
}
*///?}
