package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else {
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.item.ItemStack;
//?}
//? if >= 1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
//?} elif > 1.8.9 {
/*import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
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
    // only the draw is skipped: Entity Model Features sets its "in hand" flag at HEAD and clears it at TAIL
    @WrapWithCondition(
            method = "submitArmWithItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V")
    )
    private boolean polyplus$apolloHideHeldItem(ItemStackRenderState item, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, int outlineColor, ArmedEntityRenderState state, ItemStackRenderState itemArg, ItemStack stack, HumanoidArm arm) {
        return !ApolloEntityEffects.isBodyPartHidden(state.polyplus$apolloUuid(), arm == HumanoidArm.RIGHT ? Limb.Body.RIGHT_ARM : Limb.Body.LEFT_ARM);
    }
    //?} else {
    /*// only the draw is skipped: Entity Model Features sets its "in hand" flag at HEAD and clears it at TAIL
    @WrapWithCondition(
        method = "renderArmWithItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
    )
    private boolean polyplus$apolloHideHeldItem(ItemInHandRenderer renderer, LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack poseStack, MultiBufferSource buffers, int light) {
        return !ApolloEntityEffects.isBodyPartHidden(entity.getUUID(), leftHand ? Limb.Body.LEFT_ARM : Limb.Body.RIGHT_ARM);
    }
    *///?}
}
