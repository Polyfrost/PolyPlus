package org.polyfrost.polyplus.client.cosmetics.render

import net.minecraft.resources.Identifier
import org.polyfrost.polyplus.client.cosmetics.CachedCape
import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache

//? if >= 1.21.10 {
import net.minecraft.client.model.Model
import net.minecraft.client.renderer.SubmitNodeCollector
import org.polyfrost.polyplus.client.render.PoseStack
//?}
//? if >= 1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
//?} elif > 1.8.9 {
/*import net.minecraft.client.renderer.RenderType
*///?}
//? if = 1.8.9 {
/*import net.minecraft.client.entity.living.player.ClientPlayerEntity
import net.minecraft.client.render.entity.PlayerRenderer
import net.minecraft.client.render.platform.GLX
import com.mojang.blaze3d.platform.GlStateManager
import org.lwjgl.opengl.GL11
*///?}

/** Translucency and the full-bright glow overlay for PolyPlus capes drawn by the vanilla cape layer. */
object CapeLayers {
    private const val FULL_BRIGHT = 0xF000F0

    //? if > 1.8.9 {

    /** Vanilla draws capes solid, which shows the colour behind clear pixels, so PolyPlus capes always keep their alpha. */
    @JvmStatic
    fun capeType(texture: Identifier, cape: CachedCape): RenderType =
        //? if >= 1.21.11 {
        if (cape.isTranslucent) RenderTypes.entityTranslucent(texture) else RenderTypes.entityCutout(texture)
        //?} else {
        /*if (cape.isTranslucent) RenderType.entityTranslucent(texture) else RenderType.entityCutout(texture)
        *///?}

    @JvmStatic
    fun glowType(cape: CachedCape?): RenderType? = cape?.glowTexture()?.let(AdditiveEffectTypes::get)
    //?}

    //? if >= 1.21.10 {
    @JvmStatic
    fun submitGlow(collector: SubmitNodeCollector, model: Model<*>, state: Any, pose: PoseStack, glow: RenderType, overlay: Int) {
        // state is the render state this model was built for, its type is only erased here
        @Suppress("UNCHECKED_CAST")
        val target = model as Model<Any>
        //? if >= 26.3 {
        collector.order(1).submitModel(target, state, pose, glow, FULL_BRIGHT, overlay, 0)
        //?} else {
        /*collector.order(1).submitModel(target, state, pose, glow, FULL_BRIGHT, overlay, 0, null)
        *///?}
    }
    //?}

    //? if = 1.8.9 {
    /*private const val LIGHT_SPLIT = 65536

    @JvmStatic
    fun renderLegacy(texture: Identifier?, renderer: PlayerRenderer, player: ClientPlayerEntity, tickDelta: Float, draw: Runnable) {
        val cape = texture?.let(CosmeticAssetCache::capeForTexture)
        if (cape?.isTranslucent == true) {
            GlStateManager.enableBlend()
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            draw.run()
            GlStateManager.disableBlend()
        } else {
            draw.run()
        }
        val glow = cape?.glowTexture() ?: return
        renderer.bindTexture(glow)
        GlStateManager.enableBlend()
        GlStateManager.disableAlphaTest()
        // fixed-function fog tints clear pixels toward the fog colour, so source alpha must gate the add
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE)
        GlStateManager.depthMask(false)
        lightmap(FULL_BRIGHT)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        draw.run()
        lightmap(player.getLightLevel(tickDelta))
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.enableAlphaTest()
    }

    private fun lightmap(light: Int) = GLX.multiTexCoord2f(GLX.GL_TEXTURE1, (light % LIGHT_SPLIT).toFloat(), (light / LIGHT_SPLIT).toFloat())
    *///?}
}
