package org.polyfrost.polyplus.mixin.client.cosmetics;

import org.polyfrost.polyplus.client.cosmetics.render.CosmeticEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >= 26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
//?} elif >= 1.21.10 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.LevelRenderState;
*///?} elif = 1.21.1 {
/*import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.objectweb.asm.Opcodes;
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticPrepass;
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticView;
*///?} else {
/*import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticPrepass;
import org.polyfrost.polyplus.client.render.LegacySeeThrough;
*///?}

@Mixin(LevelRenderer.class)
public class MixinCosmeticEffectsRender {
    //? if >= 1.21.10 {
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void polyplus$submitCosmeticEffects(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
        CosmeticEffects.submit(poseStack, collector);
    }
    //?} elif = 1.21.1 {
    /*@Inject(
        method = "renderLevel",
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;captureFrustum:Z", opcode = Opcodes.GETFIELD, ordinal = 0)
    )
    private void polyplus$collectCosmetics(
        DeltaTracker deltaTracker,
        boolean renderBlockOutline,
        Camera camera,
        GameRenderer gameRenderer,
        LightTexture lightTexture,
        Matrix4f frustumMatrix,
        Matrix4f projectionMatrix,
        CallbackInfo ci,
        @Local Frustum frustum
    ) {
        CosmeticPrepass.collect(camera, deltaTracker, frustum);
    }
    *///?} else {
    /*@Inject(
        method = "renderEntities",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;enableLightMap()V", ordinal = 0)
    )
    private void polyplus$collectCosmetics(Entity camera, Frustum culler, float tickDelta, CallbackInfo ci) {
        CosmeticPrepass.collect(camera, culler, tickDelta);
        LegacySeeThrough.beginEntities();
    }

    // before Cera switches the shader pack to its block entity program
    @Inject(method = "renderEntities", at = @At(value = "CONSTANT", args = "stringValue=blockentities"))
    private void polyplus$drawSeeThroughCosmetics(Entity camera, Frustum culler, float tickDelta, CallbackInfo ci) {
        LegacySeeThrough.endEntities(tickDelta);
    }
    *///?}

    //? if > 1.8.9 && < 1.21.10 {
    /*@Inject(method = "renderEntity", at = @At("HEAD"))
    private void polyplus$enterEntityView(Entity entity, double cameraX, double cameraY, double cameraZ, float partialTick, PoseStack poseStack, MultiBufferSource buffers, CallbackInfo ci) {
        CosmeticView.enterEntity(poseStack.last().pose());
    }

    @Inject(method = "renderEntity", at = @At("RETURN"))
    private void polyplus$exitEntityView(Entity entity, double cameraX, double cameraY, double cameraZ, float partialTick, PoseStack poseStack, MultiBufferSource buffers, CallbackInfo ci) {
        CosmeticView.exitEntity();
    }
    *///?}

    //? if = 1.21.1 {
    /*@Inject(
        method = "renderLevel",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V", ordinal = 0)
    )
    private void polyplus$renderCosmeticEffects(
        DeltaTracker deltaTracker,
        boolean renderBlockOutline,
        Camera camera,
        GameRenderer gameRenderer,
        LightTexture lightTexture,
        Matrix4f frustumMatrix,
        Matrix4f projectionMatrix,
        CallbackInfo ci
    ) {
        CosmeticEffects.render();
    }
    *///?} elif = 1.8.9 {
    /*@Inject(method = "renderEntities", at = @At("TAIL"))
    private void polyplus$renderCosmeticEffects(Entity camera, Frustum culler, float tickDelta, CallbackInfo ci) {
        CosmeticEffects.render();
    }
    *///?}
}
