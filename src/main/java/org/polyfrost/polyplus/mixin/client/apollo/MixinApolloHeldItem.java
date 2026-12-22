package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.ItemInHandLayer;
import net.minecraft.entity.living.LivingEntity;
*///?} else {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
//?}
//? if >= 1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
//?} elif > 1.8.9 {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
*///?}

/** Apollo limb module: a hidden arm also hides the item held in that hand, like Lunar Client. */
@Mixin(ItemInHandLayer.class)
public class MixinApolloHeldItem {
    //? if = 1.8.9 {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloHideHeldItem(LivingEntity entity, float limbSwing, float limbSwingAmount, float tickDelta, float age, float yaw, float pitch, float scale, CallbackInfo ci) {
        if (ApolloEntityEffects.isBodyPartHidden(entity.getUuid(), Limb.Body.RIGHT_ARM)) ci.cancel();
    }
    *///?} elif >= 1.21.11 {
    @Inject(
        method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void polyplus$apolloHideHeldItem(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (ApolloEntityEffects.isBodyPartHidden(((ApolloRenderStateAccess) state).polyplus$apolloUuid(), polyplus$limb(arm))) ci.cancel();
    }
    //?} else {
    /*@Inject(
        method = "renderArmWithItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void polyplus$apolloHideHeldItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (ApolloEntityEffects.isBodyPartHidden(entity.getUUID(), polyplus$limb(arm))) ci.cancel();
    }
    *///?}
    //? if > 1.8.9 {

    private static Limb.Body polyplus$limb(HumanoidArm arm) {
        return arm == HumanoidArm.RIGHT ? Limb.Body.RIGHT_ARM : Limb.Body.LEFT_ARM;
    }
    //?}
}
