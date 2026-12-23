package org.polyfrost.polyplus.mixin.client.access;

// 26.4 builds its pipelines on demand, so these snippets no longer exist there
//? if >= 1.21.5 && < 26.4 {
/*//? if >= 26.3 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
/^import com.mojang.blaze3d.pipeline.RenderPipeline;
^///?}
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
    @Accessor("ENTITY_SNIPPET")
    static RenderPipeline.Snippet polyplus$entitySnippet() {
        throw new AssertionError();
    }

    @Accessor("TERRAIN_SNIPPET")
    static RenderPipeline.Snippet polyplus$terrainSnippet() {
        throw new AssertionError();
    }

    //? if >= 26.3 {
    @Accessor("MULTIDRAW_TERRAIN_SNIPPET")
    static RenderPipeline.Snippet polyplus$multidrawTerrainSnippet() {
        throw new AssertionError();
    }
    //?}
}
*///?}
