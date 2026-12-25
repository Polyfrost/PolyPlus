package org.polyfrost.polyplus.client.gui.onboarding.live

//? if >= 26.1 {
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.platform.Lighting
import com.mojang.blaze3d.systems.RenderSystem
//? if >= 26.4
import net.minecraft.client.renderer.RenderPassLayouts
//? if >= 26.3 {
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.textures.FilterMode
//?} elif >= 26.2 {
/*import com.mojang.blaze3d.GpuFormat
import com.mojang.blaze3d.textures.FilterMode
*///?} else {
/*import com.mojang.blaze3d.textures.FilterMode
*///?}
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.render.GuiRenderer
import net.minecraft.client.gui.render.pip.GuiBannerResultRenderer
import net.minecraft.client.gui.render.pip.GuiBookModelRenderer
import net.minecraft.client.gui.render.pip.GuiEntityRenderer
import net.minecraft.client.gui.render.pip.GuiProfilerChartRenderer
import net.minecraft.client.gui.render.pip.GuiSkinRenderer
//? if < 26.2 {
/*import net.minecraft.client.gui.render.pip.GuiSignRenderer
import net.minecraft.client.renderer.fog.FogRenderer
*///?}
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.client.renderer.Panorama
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.state.gui.GuiRenderState
import org.joml.Vector4f
import org.polyfrost.compose.minecraft.render.GuiTargetRedirect
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.gui.MainMenuReplacement
import java.lang.reflect.Field
import java.util.Optional
import java.util.OptionalDouble
//? if < 26.2
/*import java.util.OptionalInt*/

internal class RenderScreenCapture : RenderScreenTile() {
    private val panorama = Panorama()
    private var tile: TextureTarget? = null
    override val target: RenderTarget? get() = tile

    override fun release() {
        super.release()
        tile?.destroyBuffers()
        tile = null
    }

    override fun captureInto(main: RenderTarget, shared: RenderScreenShared) {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        val window = mc.gameRenderer.gameRenderState().windowRenderState
        //?} else
        /*val window = mc.gameRenderer.gameRenderState.windowRenderState*/
        if (main.width <= 0 || main.height <= 0 || window.width != main.width || window.height != main.height) return
        val shown = screenFor(mc, mc.window.guiScaledWidth, mc.window.guiScaledHeight) ?: return
        extract(mc, shown, shared.state)
        if (!drawGui(mc, main, shared)) return
        val width = tileWidthFor(main.width)
        val height = (width.toLong() * main.height / main.width).toInt().coerceAtLeast(1)
        val target = tile?.takeIf { it.width == width && it.height == height } ?: run {
            tile?.destroyBuffers()
            //? if >= 26.3 {
            TextureTarget(TILE_LABEL, width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT).also { tile = it }
            //?} elif >= 26.2 {
            /*TextureTarget(TILE_LABEL, width, height, true, GpuFormat.RGBA8_UNORM).also { tile = it }
            *///?} else {
            /*TextureTarget(TILE_LABEL, width, height, true).also { tile = it }
            *///?}
        }
        downsample(main, target)
        contentWidth = main.width
        contentHeight = main.height
        hasContent = true
    }

    private fun downsample(source: RenderTarget, target: TextureTarget) {
        val color = target.colorTexture ?: return
        val depth = target.depthTexture ?: return
        val colorView = target.colorTextureView ?: return
        val sourceView = source.colorTextureView ?: return
        val encoder = RenderSystem.getDevice().createCommandEncoder()
        //? if >= 26.2 {
        encoder.clearColorAndDepthTextures(color, Vector4f(0f, 0f, 0f, 0f), depth, 1.0)
        //~ if >= 26.4 '}, colorView' -> '}, RenderPassLayouts.COLOR_DEPTH, colorView'
        encoder.createRenderPass({ TILE_LABEL }, RenderPassLayouts.COLOR_DEPTH, colorView, Optional.empty(), target.depthTextureView, OptionalDouble.empty()).use { pass ->
        //?} else {
        /*encoder.clearColorAndDepthTextures(color, 0, depth, 1.0)
        encoder.createRenderPass({ TILE_LABEL }, colorView, OptionalInt.empty(), target.depthTextureView, OptionalDouble.empty()).use { pass ->
        *///?}
            //? if >= 26.3 {
            //~ if >= 26.4 'pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT))' -> 'pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT, RenderPassLayouts.COLOR_DEPTH.subpass(0)))'
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT, RenderPassLayouts.COLOR_DEPTH.subpass(0)))
            RenderSystem.bindDefaultUniforms(pass)
            pass.setUniform(SAMPLER, sourceView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
            //?} else {
            /*pass.setPipeline(RenderPipelines.TRACY_BLIT)
            RenderSystem.bindDefaultUniforms(pass)
            pass.bindTexture(SAMPLER, sourceView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
            *///?}
            //? if >= 26.2 {
            pass.draw(BLIT_VERTICES, 1, 0, 0)
            //?} else
            /*pass.draw(0, BLIT_VERTICES)*/
        }
    }

    private fun screenFor(mc: Minecraft, width: Int, height: Int): Screen? {
        val existing = screen
        if (existing != null && screenKind == kind) {
            if (existing.width != width || existing.height != height) existing.init(width, height)
            return existing
        }
        val created = when (kind) {
            RenderScreenKind.PAUSE -> RenderScreenPause(panorama)
            RenderScreenKind.OPTIONS -> RenderScreenOptions(mc.options, panorama)
            RenderScreenKind.INVENTORY -> RenderScreenInventory.create(panorama)
            RenderScreenKind.WORLDS -> RenderScreenVanilla.worlds(mc)
            RenderScreenKind.CONNECTING -> RenderScreenVanilla.connecting()
            RenderScreenKind.REALMS -> RenderScreenVanilla.realms()
            RenderScreenKind.LOADING -> RenderScreenLoading()
            RenderScreenKind.BACKDROP -> RenderScreenBackdrop(panorama)
            RenderScreenKind.TITLE -> RenderScreenTitle(panorama)
        } ?: return null
        created.init(width, height)
        screen = created
        screenKind = kind
        return created
    }

    private fun extract(mc: Minecraft, shown: Screen, state: GuiRenderState) {
        //? if >= 26.2 {
        val mainGui = mc.gameRenderer.gameRenderState().guiRenderState
        //?} else
        /*val mainGui = mc.gameRenderer.gameRenderState.guiRenderState*/
        val mainPanorama = mainGui.panoramaRenderState
        state.reset()
        val noBlur = blurField?.let { runCatching { it.getInt(state) }.getOrNull() }
        val graphics = GuiGraphicsExtractor(mc, state, OFF_SCREEN, OFF_SCREEN)
        val watermark = PolyPlusConfig.watermarkEnabled
        PolyPlusConfig.watermarkEnabled = false
        // Vanilla only draws its menu panorama with no world loaded, and the onboarding's live scene loads one
        val level = mc.level
        if (screenKind?.inWorld == false) mc.level = null
        val vanilla = screenKind in OWN_PANORAMA
        MainMenuReplacement.drawingVanillaPreview = vanilla
        try {
            // Vanilla draws its own panorama outside the GUI pass these pictures capture, so the menus built straight from vanilla get the preview's instead
            if (vanilla) panorama.extractInto(graphics, shown.width, shown.height)
            //~ if >= 26.4 'shown.extractRenderStateWithTooltipAndSubtitles(graphics, OFF_SCREEN, OFF_SCREEN, mc.deltaTracker.gameTimeDeltaTicks)' -> 'shown.extractRenderStateWithTooltipAndSubtitles(graphics)'
            shown.extractRenderStateWithTooltipAndSubtitles(graphics)
        } finally {
            MainMenuReplacement.drawingVanillaPreview = false
            mc.level = level
            PolyPlusConfig.watermarkEnabled = watermark
            if (noBlur != null) blurField?.let { val _ = runCatching { it.setInt(state, noBlur) } }
            val written = mainGui.panoramaRenderState
            if (written !== mainPanorama) state.panoramaRenderState = written
            mainGui.panoramaRenderState = mainPanorama
        }
    }

    private fun clearBehind(): Boolean = screenKind?.overWorld == true

    private fun drawGui(mc: Minecraft, main: RenderTarget, shared: RenderScreenShared): Boolean {
        val gui = shared.renderer(mc)
        val color = main.colorTexture ?: return false
        val depth = main.depthTexture ?: return false
        //? if >= 26.2 {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, Vector4f(0f, 0f, 0f, if (clearBehind()) 0f else 1f), depth, 0.0)
        //?} else
        /*RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, if (clearBehind()) 0 else OPAQUE_BLACK, depth, 1.0)*/
        val savedLights = RenderSystem.getShaderLights()
        val savedRedirect = GuiTargetRedirect.target
        val savedUiLightmap = uiLightmap(mc.gameRenderer)
        RenderSystem.backupProjectionMatrix()
        GuiTargetRedirect.target = main
        try {
            //? if >= 26.2 {
            mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D)
            setUiLightmap(mc.gameRenderer, true)
            gui.render()
            //?} else {
            /*mc.gameRenderer.lighting.setupFor(Lighting.Entry.ITEMS_3D)
            setUiLightmap(mc.gameRenderer, true)
            gui.render(shared.fog().getBuffer(FogRenderer.FogMode.NONE))
            *///?}
            gui.endFrame()
        } finally {
            setUiLightmap(mc.gameRenderer, savedUiLightmap)
            GuiTargetRedirect.target = savedRedirect
            RenderSystem.restoreProjectionMatrix()
            savedLights?.let { RenderSystem.setShaderLights(it) }
        }
        return true
    }

    private companion object {
        const val TILE_LABEL = "PolyPlus screen tile"
        const val SAMPLER = "InSampler"
        const val BLIT_VERTICES = 3
        const val OFF_SCREEN = -10_000
        val OWN_PANORAMA = setOf(RenderScreenKind.WORLDS, RenderScreenKind.CONNECTING, RenderScreenKind.REALMS)
        //? if < 26.2
        /*const val OPAQUE_BLACK = 0xFF000000.toInt()*/

        val blurField: Field? by lazy {
            runCatching { GuiRenderState::class.java.getDeclaredField("firstStratumAfterBlur").apply { isAccessible = true } }
                .onFailure { RENDER_SCREEN_LOG.warn("[render-screen] no blur switch on the GUI state, captures may run the menu blur", it) }
                .getOrNull()
        }

        val uiLightmapField: Field? by lazy {
            runCatching { GameRenderer::class.java.getDeclaredField("useUiLightmap").apply { isAccessible = true } }
                .onFailure { RENDER_SCREEN_LOG.warn("[render-screen] no UI lightmap switch, the inventory player may render dark", it) }
                .getOrNull()
        }

        fun uiLightmap(renderer: GameRenderer): Boolean =
            uiLightmapField?.let { runCatching { it.getBoolean(renderer) }.getOrNull() } ?: false

        fun setUiLightmap(renderer: GameRenderer, value: Boolean) {
            uiLightmapField?.let { val _ = runCatching { it.setBoolean(renderer, value) } }
        }
    }
}

internal class RenderScreenShared {
    val state = GuiRenderState()
    private var renderer: GuiRenderer? = null

    //? if >= 26.2 {
    fun renderer(mc: Minecraft): GuiRenderer = renderer ?: GuiRenderer(
        state,
        mc.gameRenderer.featureRenderDispatcher(),
        listOf(
            GuiEntityRenderer(mc.entityRenderDispatcher),
            GuiSkinRenderer(),
            GuiBookModelRenderer(),
            GuiBannerResultRenderer(mc.atlasManager),
            GuiProfilerChartRenderer(),
        ),
    ).also { renderer = it }
    //?} else {
    /*private var fogs: FogRenderer? = null

    fun fog(): FogRenderer = fogs ?: run {
        val saved = RenderSystem.getShaderFog()
        FogRenderer().also { created ->
            fogs = created
            saved?.let { RenderSystem.setShaderFog(it) }
        }
    }

    fun renderer(mc: Minecraft): GuiRenderer = renderer ?: run {
        val buffers = mc.renderBuffers().bufferSource()
        GuiRenderer(
            state,
            buffers,
            mc.gameRenderer.submitNodeStorage,
            mc.gameRenderer.featureRenderDispatcher,
            listOf(
                GuiEntityRenderer(buffers, mc.entityRenderDispatcher),
                GuiSkinRenderer(buffers),
                GuiBookModelRenderer(buffers),
                GuiBannerResultRenderer(buffers, mc.atlasManager),
                GuiSignRenderer(buffers, mc.atlasManager),
                GuiProfilerChartRenderer(buffers),
            ),
        )
    }.also { renderer = it }
    *///?}

    fun close() = resetRenderer()

    fun resetRenderer() {
        val _ = runCatching { renderer?.close() }
        renderer = null
        //? if < 26.2 {
        /*val _ = runCatching { fogs?.close() }
        fogs = null
        *///?}
    }
}
//?}
