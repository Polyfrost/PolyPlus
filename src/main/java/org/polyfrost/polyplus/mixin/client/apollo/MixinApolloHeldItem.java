package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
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
//?} elif > 1.8.9 {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
*///?}

/** Apollo limb module: a hidden arm also hides the item held in that hand, like Lunar Client. */
@Mixin(ItemInHandLayer.class)
public class MixinApolloHeldItem {
    //? if = 1.8.9 {
    /*@WrapMethod(method = "render")
    private void polyplus$inline$apolloHideHeldItem(LivingEntity entity, float limbSwing, float limbSwingAmount, float tickDelta, float age, float yaw, float pitch, float scale, Operation<Void> original) {
        if (!ApolloEntityEffects.isBodyPartHidden(entity.getUuid(), Limb.Body.RIGHT_ARM)) original.call(entity, limbSwing, limbSwingAmount, tickDelta, age, yaw, pitch, scale);
    }
    *///?} elif >= 1.21.11 {
    @WrapMethod(
            method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
    )
    private void polyplus$inline$apolloHideHeldItem(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack poseStack, SubmitNodeCollector collector, int light, Operation<Void> original) {
        if (!ApolloEntityEffects.isBodyPartHidden(state.polyplus$apolloUuid(), polyplus$limb(arm))) original.call(state, item, stack, arm, poseStack, collector, light);
    }
    //?} else {
    /*@WrapMethod(
        method = "renderArmWithItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
    )
    private void polyplus$inline$apolloHideHeldItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffers, int light, Operation<Void> original) {
        if (!ApolloEntityEffects.isBodyPartHidden(entity.getUUID(), polyplus$limb(arm))) original.call(entity, stack, context, arm, poseStack, buffers, light);
    }
    *///?}
    //? if > 1.8.9 {

    @Unique
    private static Limb.Body polyplus$limb(HumanoidArm arm) {
        return arm == HumanoidArm.RIGHT ? Limb.Body.RIGHT_ARM : Limb.Body.LEFT_ARM;
    }
    //?}
}
