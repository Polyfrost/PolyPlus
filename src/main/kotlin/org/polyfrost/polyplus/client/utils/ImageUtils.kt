package org.polyfrost.polyplus.client.utils

import org.polyfrost.polyplus.client.render.NativeImage
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import java.awt.image.SinglePixelPackedSampleModel

fun BufferedImage.copyFrameInto(target: NativeImage, srcY: Int, buffer: IntArray? = null) {
    require(srcY >= 0 && target.width == width && srcY + target.height <= height) {
        "a ${target.width}x${target.height} frame at row $srcY does not fit this ${width}x$height image"
    }
    require(buffer == null || buffer.size >= target.width * target.height) {
        "the reused buffer cannot hold a ${target.width}x${target.height} frame"
    }
    val packed = packedArgb()
    val block = packed ?: getRGB(0, srcY, target.width, target.height, buffer, 0, target.width)
    val start = if (packed != null) srcY * width else 0
    for (y in 0 until target.height) {
        for (x in 0 until target.width) {
            val argb = block[start + y * target.width + x]

            //? if >= 1.21.4
            target.setPixel(x, y, argb)
            //? if < 1.21.4
            //target.setPixelRGBA(x, y, argb.toAbgr())
        }
    }
}

fun BufferedImage.toPackedArgb(): BufferedImage {
    if (packedArgb() != null || colorModel.pixelSize < Int.SIZE_BITS) return this
    val out = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    getRGB(0, 0, width, height, (out.raster.dataBuffer as DataBufferInt).data, 0, width)
    return out
}

private fun BufferedImage.packedArgb(): IntArray? {
    if (type != BufferedImage.TYPE_INT_ARGB || !colorModel.colorSpace.isCS_sRGB) return null
    val raster = raster
    if (raster.parent != null || raster.sampleModelTranslateX != 0 || raster.sampleModelTranslateY != 0) return null
    val model = raster.sampleModel as? SinglePixelPackedSampleModel ?: return null
    if (model.scanlineStride != width) return null
    val data = raster.dataBuffer as? DataBufferInt ?: return null
    if (data.numBanks != 1 || data.offset != 0) return null
    return data.data
}

private fun Int.toAbgr(): Int =
    (this and 0xFF00FF00.toInt()) or
        ((this and 0x00FF0000) ushr 16) or
        ((this and 0x000000FF) shl 16)
