package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.renderer.entity.EntityRenderer;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: the Apollo nametag render distance for labels drawn at a set range, and coloured fire.
@Mixin(EntityRenderer.class)
public class MixinApolloLegacyEntityRenderer {
    @Unique
    private static @Nullable Entity polyplus$burning;

    @ModifyVariable(method = "renderNameTag(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;DDDI)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int polyplus$apolloNametagDistance(int distance) {
        return (int) ApolloServerRules.nametagDistance(distance);
    }

    @Inject(method = "renderOnFire", at = @At("HEAD"))
    private void polyplus$beginFire(Entity entity, double x, double y, double z, float tickDelta, CallbackInfo ci) {
        polyplus$burning = entity;
    }

    @WrapOperation(method = "renderOnFire", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;color4f(FFFF)V"))
    private void polyplus$fireColor(float red, float green, float blue, float alpha, Operation<Void> original) {
        Integer apollo = polyplus$burning == null ? null : ApolloEntityEffects.fireColor(polyplus$burning.getUuid());
        if (apollo == null) {
            original.call(red, green, blue, alpha);
        } else {
            GlStateManager.color4f((apollo >> 16 & 0xFF) / 255.0F, (apollo >> 8 & 0xFF) / 255.0F, (apollo & 0xFF) / 255.0F, alpha);
        }
    }

    @Inject(method = "renderOnFire", at = @At("RETURN"))
    private void polyplus$endFire(Entity entity, double x, double y, double z, float tickDelta, CallbackInfo ci) {
        polyplus$burning = null;
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
*///?}
