package org.polyfrost.polyplus.client.lobby

//? if > 1.8.9 {
//? if >= 1.21.5 {
//? if >= 26.3 {
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
//? if >= 26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline
*///?} else
import com.mojang.renderpearl.api.pipeline.RenderPipeline
//?} elif >= 26.1 {
/*import com.mojang.blaze3d.pipeline.BlendFunction
import com.mojang.blaze3d.pipeline.ColorTargetState
import com.mojang.blaze3d.pipeline.RenderPipeline
*///?} else {
/*import com.mojang.blaze3d.pipeline.BlendFunction
import com.mojang.blaze3d.pipeline.RenderPipeline
*///?}
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.DefaultVertexFormat
//? if >= 26.2 {
import net.minecraft.client.renderer.BindGroupLayouts
//?} else {
/*import com.mojang.blaze3d.shaders.UniformType
*///?}
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.chunk.ChunkSectionLayer
import net.minecraft.resources.Identifier
//? if >= 26.4 {
/*import net.minecraft.client.renderer.RenderPassLayouts
import org.polyfrost.polyplus.client.render.PipelineSnippets
import org.polyfrost.polyplus.client.render.toBuilder
*///?} else
import org.polyfrost.polyplus.mixin.client.access.RenderPipelinesAccessor
import java.util.concurrent.ConcurrentHashMap

object LobbyPipelines {
    @Volatile
    var previewing = false

    private val failed = ConcurrentHashMap.newKeySet<RenderPipeline>()
    private val errors = ConcurrentHashMap<RenderPipeline, Throwable>()

    private fun shadersLoaded(): Boolean = Minecraft.getInstance().isGameLoadFinished

    private fun usable(pipeline: RenderPipeline): Boolean {
        if (pipeline in failed) return false
        if (!RenderSystem.isOnRenderThread()) return true
        if (!shadersLoaded()) return false
        val result = runCatching {
            //? if >= 26.4 {
            /*RenderSystem.getCompiledPipelineNullable(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)) != null
            *///?} elif >= 26.3 {
            RenderSystem.getCompiledPipelineNullable(pipeline) != null
            //?} else {
            /*RenderSystem.getDevice().precompilePipeline(pipeline).isValid
            *///?}
        }
        if (result.getOrDefault(false)) return true
        result.exceptionOrNull()?.let { errors[pipeline] = it }
        if (failed.add(pipeline)) LOBBY_LOGGER.warn("Lobby pipeline {} failed to compile, falling back to vanilla rendering for it", pipeline.location, result.exceptionOrNull())
        return false
    }

    private fun pick(lobby: RenderPipeline, original: RenderPipeline): RenderPipeline = if (usable(lobby)) lobby else original

    fun compiled(): Boolean = !shadersLoaded() || terrain.all(::usable)

    fun failure(): Pair<String, Throwable?> {
        val broken = terrain.filter { it in failed }
        return "lobby pipelines ${broken.joinToString { it.location.toString() }} did not compile" to broken.firstNotNullOfOrNull { errors[it] }
    }

    private val SHADER = Identifier.fromNamespaceAndPath("polyplus", "core/lobby_terrain")
    private val HOLOGRAM = Identifier.fromNamespaceAndPath("polyplus", "core/lobby_hologram")

    //? if >= 26.4 {
    /*private val derived = ConcurrentHashMap<RenderPipeline, RenderPipeline>()

    // vanilla builds a terrain pipeline per fog, cloud and water mask setting, so the lobby copies whichever one it picked
    private fun lobby(original: RenderPipeline): RenderPipeline = derived.computeIfAbsent(original) {
        it.toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath("polyplus", "pipeline/lobby_" + it.location.path.substringAfterLast('/')))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .build()
    }

    private val terrain by lazy { ChunkSectionLayer.entries.map { lobby(it.pipeline(false, false, false, false, null, false)) } }
    *///?} else {
    private fun pipeline(name: String, multiDraw: Boolean, cutout: Float?, translucent: Boolean): RenderPipeline {
        //? if >= 26.3 {
        val snippet = if (multiDraw) RenderPipelinesAccessor.`polyplus$multidrawTerrainSnippet`() else RenderPipelinesAccessor.`polyplus$terrainSnippet`()
        //?} else {
        /*val snippet = RenderPipelinesAccessor.`polyplus$terrainSnippet`()
        *///?}
        val builder = RenderPipeline.builder(snippet)
            .withLocation(Identifier.fromNamespaceAndPath("polyplus", "pipeline/lobby_$name"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
        //? if >= 26.1 {
        builder.withColorTargetState(if (translucent) ColorTargetState(BlendFunction.TRANSLUCENT) else ColorTargetState.DEFAULT)
        //?} else {
        /*if (translucent) builder.withBlend(BlendFunction.TRANSLUCENT)
        *///?}
        cutout?.let { builder.withShaderDefine("ALPHA_CUTOUT", it) }
        return builder.build()
    }

    private val solid by lazy { pipeline("solid", false, null, false) }
    private val solidMultiDraw by lazy { pipeline("solid_multidraw", true, null, false) }
    private val cutout by lazy { pipeline("cutout", false, 0.5f, false) }
    private val cutoutMultiDraw by lazy { pipeline("cutout_multidraw", true, 0.5f, false) }
    private val translucent by lazy { pipeline("translucent", false, 0.1f, true) }
    private val translucentMultiDraw by lazy { pipeline("translucent_multidraw", true, 0.1f, true) }
    //? if < 26.1
    /*private val tripwire by lazy { pipeline("tripwire", false, 0.1f, true) }*/

    private val terrain by lazy {
        listOf(
            solid,
            cutout,
            translucent,
            //? if < 26.1
            /*tripwire,*/
        )
    }
    //?}

    private val hologram by lazy {
        //~ if >= 26.4 'RenderPipelinesAccessor.`polyplus$entitySnippet`()' -> 'PipelineSnippets.entity'
        val builder = RenderPipeline.builder(RenderPipelinesAccessor.`polyplus$entitySnippet`())
            .withLocation(Identifier.fromNamespaceAndPath("polyplus", "pipeline/lobby_hologram"))
            .withVertexShader(HOLOGRAM)
            .withFragmentShader(HOLOGRAM)
            .withCull(false)
        //? if >= 26.2 {
        builder.withBindGroupLayout(BindGroupLayouts.SAMPLER1)
        //?} else {
        /*builder.withSampler("Sampler1")
        *///?}
        //? if >= 26.1 {
        builder.withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
        //?} else {
        /*builder.withBlend(BlendFunction.TRANSLUCENT)
        *///?}
        //? if >= 1.21.8 && < 26.2 {
        /*builder.withUniform("Globals", UniformType.UNIFORM_BUFFER)
        *///?}
        builder.build()
    }

    //? if >= 26.2 {
    private fun entityFormat(pipeline: RenderPipeline) = pipeline.getVertexFormatBinding(0) === DefaultVertexFormat.ENTITY
    //?} elif >= 26.1 {
    /*private fun entityFormat(pipeline: RenderPipeline) = pipeline.vertexFormat === DefaultVertexFormat.ENTITY
    *///?} else {
    /*private fun entityFormat(pipeline: RenderPipeline) = pipeline.vertexFormat === DefaultVertexFormat.NEW_ENTITY
    *///?}

    @JvmStatic
    fun hologram(original: RenderPipeline): RenderPipeline = if (LobbyHologram.drawing && entityFormat(original) && usable(hologram)) hologram else original

    fun hologramUsable(): Boolean = usable(hologram)

    @JvmStatic
    fun select(layer: ChunkSectionLayer, multiDraw: Boolean, original: RenderPipeline): RenderPipeline {
        if (!LobbyScene.terrainActive()) return original
        //? if >= 26.4 {
        /*// the lobby shader has no order-independent transparency path, which vanilla only uses for translucent terrain
        return if ("OIT" in original.shaderDefines.flags()) original else pick(lobby(original), original)
        *///?} else {
        val lobby = when (layer) {
            ChunkSectionLayer.SOLID -> if (multiDraw) solidMultiDraw else solid
            ChunkSectionLayer.CUTOUT -> if (multiDraw) cutoutMultiDraw else cutout
            ChunkSectionLayer.TRANSLUCENT -> if (multiDraw) translucentMultiDraw else translucent
            //? if < 26.1
            /*ChunkSectionLayer.TRIPWIRE -> tripwire*/
        }
        return pick(lobby, original)
        //?}
    }
}
//?} else {
/*import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.vertex.VertexFormat
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback
import net.minecraft.client.renderer.ShaderInstance
import net.minecraft.resources.Identifier
import org.lwjgl.opengl.GL20
import org.polyfrost.polyplus.compat.Mods

object LobbyPipelines {
    @Volatile
    var previewing = false

    private var solid: ShaderInstance? = null
    private var cutoutMipped: ShaderInstance? = null
    private var cutout: ShaderInstance? = null
    private var translucent: ShaderInstance? = null
    private var tripwire: ShaderInstance? = null
    private var entity: ShaderInstance? = null
    private var hologram: ShaderInstance? = null

    private val failed = mutableSetOf<String>()
    private val errors = mutableMapOf<String, Throwable>()

    fun compiled(): Boolean = solid != null && cutoutMipped != null && cutout != null && translucent != null && tripwire != null

    fun failure(): Pair<String, Throwable?> {
        if (Mods.vulkanMod) return "VulkanMod is installed and the lobby shaders need OpenGL" to null
        val missing = listOf("lobby_solid" to solid, "lobby_cutout_mipped" to cutoutMipped, "lobby_cutout" to cutout, "lobby_translucent" to translucent, "lobby_tripwire" to tripwire)
            .filter { it.second == null }.map { it.first }
        return "lobby shaders $missing did not load" to missing.firstNotNullOfOrNull { errors[it] }
    }

    fun hologramUsable(): Boolean = hologram != null

    fun register() {
        // VulkanMod can't compile these shaders, and the GL link check aborts the JVM without a GL context
        if (Mods.vulkanMod) return
        CoreShaderRegistrationCallback.EVENT.register { context ->
            solid = null
            cutoutMipped = null
            cutout = null
            translucent = null
            tripwire = null
            entity = null
            hologram = null
            val load = { name: String, format: VertexFormat, assign: (ShaderInstance) -> Unit ->
                if (name !in failed) {
                    runCatching {
                        context.register(Identifier.fromNamespaceAndPath("polyplus", name), format) { if (linked(name, it)) assign(it) }
                    }.onFailure { fail(name, it) }
                }
            }
            load("lobby_solid", DefaultVertexFormat.BLOCK) { solid = it }
            load("lobby_cutout_mipped", DefaultVertexFormat.BLOCK) { cutoutMipped = it }
            load("lobby_cutout", DefaultVertexFormat.BLOCK) { cutout = it }
            load("lobby_translucent", DefaultVertexFormat.BLOCK) { translucent = it }
            load("lobby_tripwire", DefaultVertexFormat.BLOCK) { tripwire = it }
            load("lobby_entity", DefaultVertexFormat.NEW_ENTITY) { entity = it }
            load("lobby_hologram", DefaultVertexFormat.NEW_ENTITY) { hologram = it }
        }
    }

    private fun linked(name: String, shader: ShaderInstance): Boolean {
        if (GlStateManager.glGetProgrami(shader.id, GL20.GL_LINK_STATUS) != 0) return true
        fail(name, null)
        return false
    }

    private fun fail(name: String, error: Throwable?) {
        if (error != null) errors[name] = error
        if (failed.add(name)) LOBBY_LOGGER.warn("Lobby shader {} failed to load, falling back to vanilla rendering for it", name, error)
    }

    private fun scene(shader: ShaderInstance?, original: ShaderInstance?) = if (LobbyScene.terrainActive()) shader ?: original else original

    @JvmStatic
    fun solid(original: ShaderInstance?) = scene(solid, original)

    @JvmStatic
    fun cutoutMipped(original: ShaderInstance?) = scene(cutoutMipped, original)

    @JvmStatic
    fun cutout(original: ShaderInstance?) = scene(cutout, original)

    @JvmStatic
    fun translucent(original: ShaderInstance?) = scene(translucent, original)

    @JvmStatic
    fun tripwire(original: ShaderInstance?) = scene(tripwire, original)

    @JvmStatic
    fun entity(original: ShaderInstance?) = when {
        LobbyHologram.drawing -> hologram ?: original
        previewing || LobbyScene.terrainActive() -> entity ?: original
        else -> original
    }

    @JvmStatic
    fun hologram(original: ShaderInstance?) = if (LobbyHologram.drawing) hologram ?: original else original

    @JvmStatic
    fun hologramState() {
        if (!LobbyHologram.drawing) return
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableCull()
        RenderSystem.depthMask(true)
    }
}
*///?}
//?}
