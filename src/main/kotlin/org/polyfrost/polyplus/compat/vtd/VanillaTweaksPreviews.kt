package org.polyfrost.polyplus.compat.vtd

import androidx.compose.ui.graphics.ImageBitmap
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.util.Collections
import javax.imageio.ImageIO
import javax.imageio.metadata.IIOMetadataNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.gui.RemoteImageCache
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import org.polyfrost.polyplus.libs.ktor.client.call.body
import org.polyfrost.polyplus.libs.ktor.client.request.get

private const val MAX_PREVIEWS = 24
private const val MAX_FRAMES = 60
private const val MAX_WIDTH = 480
private const val MIN_FRAME_MILLIS = 50L

internal class PreviewFrame(val bitmap: ImageBitmap, val millis: Long)

internal object VanillaTweaksPreviews {
    private val cache = Collections.synchronizedMap(object : LinkedHashMap<String, List<PreviewFrame>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, List<PreviewFrame>>) = size > MAX_PREVIEWS
    })

    fun cached(base: String): List<PreviewFrame>? = cache[base]

    suspend fun load(base: String): List<PreviewFrame> {
        cache[base]?.let { return it }
        val frames = RemoteImageCache.get("$base.png")?.let { listOf(PreviewFrame(it, 0)) }
            ?: withContext(Dispatchers.IO) {
                runSuspendCatching { decode(PolyPlusClient.HTTP.get("$base.gif").body<ByteArray>()) }.getOrDefault(emptyList())
            }
        if (frames.isNotEmpty()) cache[base] = frames
        return frames
    }

    private fun decode(bytes: ByteArray): List<PreviewFrame> = ImageIO.createImageInputStream(bytes.inputStream()).use { input ->
        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        reader.input = input
        var canvas: BufferedImage? = null
        List(reader.getNumImages(true).coerceAtMost(MAX_FRAMES)) { index ->
            val image = reader.read(index)
            val metadata = reader.getImageMetadata(index)
            val tree = metadata.getAsTree(metadata.nativeMetadataFormatName) as IIOMetadataNode
            fun value(node: String, name: String) = (tree.getElementsByTagName(node).item(0) as? IIOMetadataNode)?.getAttribute(name)?.toIntOrNull() ?: 0
            val full = canvas ?: BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB).also { canvas = it }
            full.createGraphics().apply {
                drawImage(image, value("ImageDescriptor", "imageLeftPosition"), value("ImageDescriptor", "imageTopPosition"), null)
                dispose()
            }
            val width = full.width.coerceAtMost(MAX_WIDTH)
            val height = (full.height * width / full.width).coerceAtLeast(1)
            val frame = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
            frame.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                drawImage(full, 0, 0, width, height, null)
                dispose()
            }
            val millis = (value("GraphicControlExtension", "delayTime") * 10L).coerceAtLeast(MIN_FRAME_MILLIS)
            PreviewFrame(PolyBitmap.fromAwt(frame).asComposeImageBitmap(), millis)
        }
    }
}
