package org.polyfrost.polyplus.mixin.client.nameplate;

//? if >= 26.3 {
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
//? if < 26.4
//import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(PipelineCache.class)
public interface NameplatePipelineCacheMapAccessor {
    @Accessor("cache")
    //~ if >= 26.4 'RenderPipeline,' -> 'PipelineCache.Key,'
    Map<PipelineCache.Key, CompiledRenderPipeline> polyplus$cache();
}
//?}
