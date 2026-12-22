package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.WornSkullLayer;
import net.minecraft.entity.living.LivingEntity;
*///?} elif >= 1.21.11 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.LivingEntity;
*///?}

/** Apollo limb module: a hidden helmet also hides skulls and blocks worn on the head, like Lunar Client. */
//? if = 1.8.9 {
/*@Mixin(WornSkullLayer.class)
*///?} else {
@Mixin(CustomHeadLayer.class)
//?}
public class MixinApolloCustomHead {
    //? if = 1.8.9 {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloHideHeadItem(LivingEntity entity, float limbSwing, float limbSwingAmount, float tickDelta, float age, float yaw, float pitch, float scale, CallbackInfo ci) {
        if (ApolloEntityEffects.isArmorHidden(entity.getUuid(), Limb.Armor.HELMET)) ci.cancel();
    }
    *///?} elif >= 1.21.11 {
    @Inject(
        method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void polyplus$apolloHideHeadItem(PoseStack poseStack, SubmitNodeCollector collector, int light, LivingEntityRenderState state, float yRot, float xRot, CallbackInfo ci) {
        if (ApolloEntityEffects.isArmorHidden(((ApolloRenderStateAccess) state).polyplus$apolloUuid(), Limb.Armor.HELMET)) ci.cancel();
    }
    //?} else {
    /*@Inject(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void polyplus$apolloHideHeadItem(PoseStack poseStack, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick, float age, float yRot, float xRot, CallbackInfo ci) {
        if (ApolloEntityEffects.isArmorHidden(entity.getUUID(), Limb.Armor.HELMET)) ci.cancel();
    }
    *///?}
}
