package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;

// 1.8.9 has no glowing effect, so the Apollo glow module uses the spectator outline pass: it runs while an entity the
// server made glow is around, draws only those entities (and, in spectator mode with the outline key held, the players
// vanilla outlines), each in its Apollo colour (see MixinApolloLegacyLivingRenderer).
@Mixin(LevelRenderer.class)
public abstract class MixinApolloLegacyGlow {
    @Shadow private RenderTarget entityOutlineRenderTarget;
    @Shadow private PostChain entityOutline;
    @Shadow @Final private Minecraft minecraft;
    @Shadow private ClientLevel world;
    @Shadow @Final private EntityRenderDispatcher entityRenderDispatcher;

    @ModifyReturnValue(method = "shouldRenderEntityOutlines", at = @At("RETURN"))
    private boolean polyplus$apolloGlowPass(boolean original) {
        return original || (entityOutlineRenderTarget != null && entityOutline != null && minecraft.player != null
            && polyplus$glowingEntityLoaded());
    }

    @Unique
    private boolean polyplus$glowingEntityLoaded() {
        if (!ApolloEntityEffects.hasGlow() || world == null) return false;
        for (Entity entity : world.getEntities()) {
            if (ApolloEntityEffects.glowColor(entity.getUuid()) != null) return true;
        }
        return false;
    }

    @WrapOperation(method = "renderEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;F)Z", ordinal = 1))
    private boolean polyplus$apolloGlowPlayers(EntityRenderDispatcher dispatcher, Entity entity, float tickDelta, Operation<Boolean> original) {
        if (polyplus$vanillaOutlines() || ApolloEntityEffects.glowColor(entity.getUuid()) != null) return original.call(dispatcher, entity, tickDelta);
        return false;
    }

    @Inject(method = "renderEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;setSolidRender(Z)V", ordinal = 1))
    private void polyplus$apolloGlowOthers(Entity camera, Frustum culler, float tickDelta, CallbackInfo ci) {
        if (!ApolloEntityEffects.hasGlow() || world == null) return;
        for (Entity entity : new ArrayList<>(world.getEntities())) {
            if (entity instanceof Player || ApolloEntityEffects.glowColor(entity.getUuid()) == null) continue;
            if (!entity.shouldRender(entityRenderDispatcher.cameraX, entityRenderDispatcher.cameraY, entityRenderDispatcher.cameraZ)) continue;
            if (!entity.ignoreCameraFrustum && !culler.isVisible(entity.getBoundingBox())) continue;
            entityRenderDispatcher.render(entity, tickDelta);
        }
    }

    @Unique
    private boolean polyplus$vanillaOutlines() {
        return minecraft.player != null && minecraft.player.isSpectator() && minecraft.options.spectatorOutlinesKey.isDown();
    }
}
*///?}
