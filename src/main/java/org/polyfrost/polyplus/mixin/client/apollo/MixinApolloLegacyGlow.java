package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.render.Culler;
import net.minecraft.client.render.PostChain;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.pipeline.RenderTarget;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;

// 1.8.9 has no glowing effect, so the Apollo glow module uses the spectator outline pass: it runs while an entity the
// server made glow is around, draws only those entities (and, in spectator mode with the outline key held, the players
// vanilla outlines), each in its Apollo colour (see MixinApolloLegacyLivingRenderer).
@Mixin(WorldRenderer.class)
public abstract class MixinApolloLegacyGlow {
    @Shadow private RenderTarget entityOutlineRenderTarget;
    @Shadow private PostChain entityOutline;
    @Shadow @Final private Minecraft minecraft;
    @Shadow private ClientWorld world;
    @Shadow @Final private EntityRenderDispatcher entityRenderDispatcher;

    @Inject(method = "shouldRenderEntityOutlines", at = @At("RETURN"), cancellable = true)
    private void polyplus$apolloGlowPass(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && entityOutlineRenderTarget != null && entityOutline != null && minecraft.player != null
            && polyplus$glowingEntityLoaded()) {
            cir.setReturnValue(true);
        }
    }

    private boolean polyplus$glowingEntityLoaded() {
        if (!ApolloEntityEffects.hasGlow() || world == null) return false;
        for (Entity entity : world.getEntities()) {
            if (ApolloEntityEffects.glowColor(entity.getUuid()) != null) return true;
        }
        return false;
    }

    @WrapOperation(method = "renderEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;render(Lnet/minecraft/entity/Entity;F)Z", ordinal = 1))
    private boolean polyplus$apolloGlowPlayers(EntityRenderDispatcher dispatcher, Entity entity, float tickDelta, Operation<Boolean> original) {
        if (polyplus$vanillaOutlines() || ApolloEntityEffects.glowColor(entity.getUuid()) != null) return original.call(dispatcher, entity, tickDelta);
        return false;
    }

    @Inject(method = "renderEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;setSolidRender(Z)V", ordinal = 1))
    private void polyplus$apolloGlowOthers(Entity camera, Culler culler, float tickDelta, CallbackInfo ci) {
        if (!ApolloEntityEffects.hasGlow() || world == null) return;
        for (Entity entity : new ArrayList<>(world.getEntities())) {
            if (entity instanceof PlayerEntity || ApolloEntityEffects.glowColor(entity.getUuid()) == null) continue;
            if (!entity.shouldRender(entityRenderDispatcher.cameraX, entityRenderDispatcher.cameraY, entityRenderDispatcher.cameraZ)) continue;
            if (!entity.ignoreCameraFrustum && !culler.isVisible(entity.getShape())) continue;
            entityRenderDispatcher.render(entity, tickDelta);
        }
    }

    private boolean polyplus$vanillaOutlines() {
        return minecraft.player != null && minecraft.player.isSpectator() && minecraft.options.spectatorOutlinesKey.isPressed();
    }
}
*///?}
