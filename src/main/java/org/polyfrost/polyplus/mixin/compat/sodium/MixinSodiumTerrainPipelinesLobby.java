package org.polyfrost.polyplus.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if >= 26.4 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.HashMap;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ShaderCompilationParameters;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.polyfrost.polyplus.client.lobby.LobbySodiumUniforms;
import org.polyfrost.polyplus.client.lobby.LobbySodiumWave;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}

// Sodium on 26.4 builds its terrain pipelines here instead of in ShaderChunkRenderer
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines", remap = false)
public abstract class MixinSodiumTerrainPipelinesLobby {
    //? if >= 26.4 {
    @Unique
    private static final String polyplus$BUILDER = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;";
    @Unique
    private static final String polyplus$IDENTIFIER = "Lnet/minecraft/resources/Identifier;";
    @Unique
    private static final String polyplus$CREATE = "createShader(Lnet/caffeinemc/mods/sodium/client/render/chunk/shader/ShaderCompilationParameters;)Lcom/mojang/blaze3d/pipeline/RenderPipeline;";

    @Unique
    private static final Map<ShaderCompilationParameters, RenderPipeline> polyplus$programs = new HashMap<>();
    @Unique
    private static boolean polyplus$building;

    @WrapMethod(method = "compileProgram", remap = false, require = 0)
    private static RenderPipeline polyplus$lobbyProgram(ShaderCompilationParameters parameters, Operation<RenderPipeline> original) {
        if (!LobbySodiumWave.active()) return original.call(parameters);
        RenderPipeline program = LobbySodiumUniforms.ready() ? polyplus$program(parameters) : null;
        LobbySodiumUniforms.bound = program != null;
        if (program != null) return program;
        return original.call(parameters);
    }

    @Unique
    private static @Nullable RenderPipeline polyplus$program(ShaderCompilationParameters parameters) {
        try {
            RenderPipeline program = polyplus$programs.get(parameters);
            if (program == null) {
                program = polyplus$build(parameters);
                polyplus$programs.put(parameters, program);
                LobbySodiumUniforms.built(program.getLocation());
            }
            // matches the subpass vanilla draws terrain in for each transparency stage
            RenderPassLayout.Subpass subpass = parameters.stage() == null ? RenderPassLayouts.COLOR_DEPTH.subpass(0) : parameters.stage().subpass();
            if (RenderSystem.getCompiledPipelineNullable(program, subpass) != null) return program;
            LobbySodiumWave.fail("Sodium lobby pipeline " + program.getLocation() + " did not compile", null);
        } catch (Throwable error) {
            LobbySodiumWave.fail("Sodium lobby pipeline", error);
        }
        return null;
    }

    @Unique
    private static RenderPipeline polyplus$build(ShaderCompilationParameters parameters) throws Throwable {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        MethodHandle handle = lookup.unreflect(lookup.lookupClass().getDeclaredMethod("createShader", ShaderCompilationParameters.class));
        polyplus$building = true;
        try {
            return (RenderPipeline) handle.invoke(parameters);
        } finally {
            polyplus$building = false;
        }
    }

    @ModifyExpressionValue(
            method = polyplus$CREATE,
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline;builder([Lcom/mojang/blaze3d/pipeline/RenderPipeline$Snippet;)" + polyplus$BUILDER),
            remap = false,
            require = 0
    )
    private static RenderPipeline.Builder polyplus$waveGroup(RenderPipeline.Builder builder) {
        return polyplus$building ? builder.withBindGroupLayout(LobbySodiumUniforms.LAYOUT) : builder;
    }

    @ModifyArg(
            method = polyplus$CREATE,
            at = @At(value = "INVOKE", target = polyplus$BUILDER + "withLocation(" + polyplus$IDENTIFIER + ")" + polyplus$BUILDER),
            remap = false,
            require = 0
    )
    private static Identifier polyplus$location(Identifier id) {
        return polyplus$building ? LobbySodiumUniforms.lobbyPipelineId(id) : id;
    }

    @ModifyArg(
            method = polyplus$CREATE,
            at = @At(value = "INVOKE", target = polyplus$BUILDER + "withVertexShader(" + polyplus$IDENTIFIER + ")" + polyplus$BUILDER),
            remap = false,
            require = 0
    )
    private static Identifier polyplus$vertex(Identifier id) {
        return polyplus$building ? LobbySodiumUniforms.lobbyId(id) : id;
    }

    @ModifyArg(
            method = polyplus$CREATE,
            at = @At(value = "INVOKE", target = polyplus$BUILDER + "withFragmentShader(" + polyplus$IDENTIFIER + ")" + polyplus$BUILDER),
            remap = false,
            require = 0
    )
    private static Identifier polyplus$fragment(Identifier id) {
        return polyplus$building ? LobbySodiumUniforms.lobbyId(id) : id;
    }
    //?}
}
