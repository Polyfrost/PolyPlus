package org.polyfrost.polyplus.client.render

//? if >= 26.4-alpha {
/*import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.pipeline.RenderPipelines
import java.util.Optional

// 26.4 builds vanilla's pipelines on demand and stopped exposing the snippets they were made of
internal object PipelineSnippets {
    val matricesFog: RenderPipeline.Snippet = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.FOG)
        .buildSnippet()

    val entity: RenderPipeline.Snippet = RenderPipeline.builder(matricesFog)
        .withVertexShader("core/entity")
        .withFragmentShader("core/entity")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withBindGroupLayout(BindGroupLayouts.LIGHTING)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
        .withVertexBinding(0, DefaultVertexFormat.ENTITY)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .buildSnippet()
}

/**
 * Starts a builder with everything this pipeline has, so a variant of one of vanilla's pipelines can be made from
 * whatever vanilla handed out.
 */
fun RenderPipeline.toBuilder(): RenderPipeline.Builder = RenderPipeline.builder(
    RenderPipeline.Snippet(
        shaders,
        Optional.of(shaderDefines),
        Optional.of(bindGroupLayouts),
        colorTargetStates.toTypedArray(),
        colorTargetStates.size,
        Optional.ofNullable(depthStencilState),
        Optional.of(polygonMode),
        Optional.of(isCull),
        vertexFormatBindings.toTypedArray(),
        Optional.of(primitiveTopology),
        pushConstantSize(),
    ),
)
*///?}
