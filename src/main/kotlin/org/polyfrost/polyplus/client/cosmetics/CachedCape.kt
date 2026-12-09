package org.polyfrost.polyplus.client.cosmetics

import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.CosmeticMotion
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import java.awt.image.BufferedImage

//? if > 1.8.9 {
import org.polyfrost.polyplus.client.utils.DynamicTexture; import org.polyfrost.polyplus.client.utils.register
import org.polyfrost.polyplus.client.render.NativeImage
import org.polyfrost.polyplus.client.utils.copyFrameInto
//?} else {
/*import org.polyfrost.polyplus.client.utils.DynamicTexture; import org.polyfrost.polyplus.client.utils.register
*///?}

internal const val DEFAULT_MILLIS_PER_FRAME = 100L

internal const val MIN_MILLIS_PER_FRAME = 50L
internal const val MAX_MILLIS_PER_FRAME = 5_000L

private val LOGGER = LogManager.getLogger()

class CachedCape(
    private val id: Int,
    sheet: BufferedImage,
    private val frames: Int,
    private val millisPerFrame: Long = DEFAULT_MILLIS_PER_FRAME,
    val isTranslucent: Boolean = false,
    glow: BufferedImage? = null,
    private val name: String = id.toString(),
) {
    private val glowLayer: CachedCape? = glow?.let { CachedCape(id, it, 1, name = "${id}_glow") }

    // a static cape is uploaded once, so its decoded copy is dropped after that
    private var sheet: BufferedImage? = sheet
    private val width = sheet.width
    private val frameHeight = sheet.height / frames
    //? if > 1.8.9 {
    private var pixels: NativeImage? = null
    private var frameBuffer: IntArray? = null
    //?}
    private var texture: DynamicTexture? = null
    @Volatile
    private var location: Identifier? = null
    private var shownFrame = -1
    private var registerFailed = false

    val isAnimated: Boolean get() = frames > 1

    private fun register() {
        if (registerFailed || sheet == null) return
        //? if > 1.8.9 {
        var image: NativeImage? = null
        //?}
        runCatching {
            //? if > 1.8.9 {
            val frame = NativeImage(width, frameHeight, true).also { image = it }
            val dynamic = DynamicTexture(
                //?if >= 1.21.5 {
                 { "polyplus:cape/$name" },
                //?}
                frame,
            )
            Minecraft.getInstance().textureManager.register(texturePath(), dynamic)
            pixels = frame
            if (frames > 1) frameBuffer = IntArray(width * frameHeight)
            //?} else {
            /*val dynamic = DynamicTexture(width, frameHeight)
            Minecraft.getInstance().textureManager.register(texturePath(), dynamic)
            *///?}
            texture = dynamic
            location = Identifier.fromNamespaceAndPath(
                PolyPlusConstants.ID,
                "cape/$name",
            )
        }.onFailure {
            registerFailed = true
            //? if > 1.8.9 {
            runCatching { image?.close() }
            //?}
            LOGGER.error("Failed to register cape texture for cosmetic {}", id, it)
            return
        }
        drawFrame(0)
    }

    fun release() {
        glowLayer?.release()
        if (texture == null) return
        //? if > 1.8.9 {
        Minecraft.getInstance().textureManager.release(texturePath())
        pixels = null
        frameBuffer = null
        //?} else {
        /*Minecraft.getInstance().textureManager.close(texturePath())
        *///?}
        texture = null
        location = null
        shownFrame = -1
    }

    fun asResource(): Identifier? {
        if (location == null) {
            //? if > 1.8.9 {
            if (!Minecraft.getInstance().isSameThread) return null
            //?} else {
            /*if (!Minecraft.getInstance().isOnSameThread) return null
            *///?}
            register()
        }
        if (frames > 1) {
            val frame = if (PolyPlusCosmeticsConfig.cosmeticMotion == CosmeticMotion.OFF) {
                0
            } else {
                capeFrameIndex(System.nanoTime() / 1_000_000L, frames, millisPerFrame)
            }
            drawFrame(frame)
        }
        return location
    }

    /** The registered texture of the full-bright overlay, or null when the cape has none. */
    fun glowTexture(): Identifier? {
        val glow = glowLayer ?: return null
        return if (glow.asResource() != null) glow.texturePath() else null
    }

    private fun drawFrame(frame: Int) {
        //? if > 1.8.9 {
        if (!Minecraft.getInstance().isSameThread) return
        if (frame == shownFrame) return
        val source = sheet ?: return
        val target = pixels ?: return
        val dynamic = texture ?: return
        source.copyFrameInto(target, capeFrameOffset(frameHeight, frame), frameBuffer)
        //?} else {
        /*if (!Minecraft.getInstance().isOnSameThread) return
        if (frame == shownFrame) return
        val source = sheet ?: return
        val dynamic = texture ?: return
        source.getRGB(0, capeFrameOffset(frameHeight, frame), width, frameHeight, dynamic.pixels, 0, width)
        *///?}
        dynamic.upload()
        shownFrame = frame
        if (frames == 1) sheet = null
    }

    private fun texturePath(): Identifier {
        //? if >= 1.21.10 {
        return Identifier.fromNamespaceAndPath(
            PolyPlusConstants.ID,
            "textures/cape/$name.png",
        )
        //?} else {
        /*return Identifier.fromNamespaceAndPath(
            PolyPlusConstants.ID,
            "cape/$name",
        )
        *///?}
    }
}

internal fun capeFrameIndex(millis: Long, frames: Int, millisPerFrame: Long = DEFAULT_MILLIS_PER_FRAME): Int =
    if (frames <= 1) {
        0
    } else {
        Math.floorMod(Math.floorDiv(millis, millisPerFrame.coerceAtLeast(1L)), frames.toLong()).toInt()
    }

internal fun capeMillisPerFrameFromName(fileName: String): Long {
    val asked = CAPE_PACE_IN_NAME.find(fileName)?.groupValues?.get(1)?.toLongOrNull()
        ?: return DEFAULT_MILLIS_PER_FRAME
    return if (asked in MIN_MILLIS_PER_FRAME..MAX_MILLIS_PER_FRAME) asked else DEFAULT_MILLIS_PER_FRAME
}

private val CAPE_PACE_IN_NAME = Regex("""\.(\d{1,6})ms\.sheet$""", RegexOption.IGNORE_CASE)

internal fun hasPartialAlpha(image: BufferedImage): Boolean {
    if (!image.colorModel.hasAlpha()) return false
    val row = IntArray(image.width)
    for (y in 0 until image.height) {
        image.getRGB(0, y, image.width, 1, row, 0, image.width)
        for (argb in row) if ((argb ushr 24) in 1..254) return true
    }
    return false
}

/**
 * Folds alpha into the colour and makes every pixel opaque, for additive blends that ignore source alpha.
 * Only safe where fog fades the glow to black: fog that mixes toward its colour would light up the clear pixels.
 */
internal fun premultipliedOpaque(image: BufferedImage): BufferedImage {
    val out = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB)
    val row = IntArray(image.width)
    for (y in 0 until image.height) {
        image.getRGB(0, y, image.width, 1, row, 0, image.width)
        for (x in row.indices) {
            val argb = row[x]
            val a = argb ushr 24
            val r = (argb shr 16 and 0xFF) * a / 255
            val g = (argb shr 8 and 0xFF) * a / 255
            val b = (argb and 0xFF) * a / 255
            row[x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        out.setRGB(0, y, image.width, 1, row, 0, image.width)
    }
    return out
}

internal fun capeFrameOffset(frameHeight: Int, frame: Int): Int = frameHeight * frame
