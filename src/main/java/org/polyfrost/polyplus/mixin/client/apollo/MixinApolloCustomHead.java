package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.WornSkullLayer;
import net.minecraft.world.entity.LivingEntity;
*///?} elif >= 1.21.11 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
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
    /*@WrapMethod(method = "render")
    private void polyplus$inline$apolloHideHeadItem(LivingEntity entity, float limbSwing, float limbSwingAmount, float tickDelta, float age, float yaw, float pitch, float scale, Operation<Void> original) {
        if (!ApolloEntityEffects.isArmorHidden(entity.getUuid(), Limb.Armor.HELMET)) original.call(entity, limbSwing, limbSwingAmount, tickDelta, age, yaw, pitch, scale);
    }
    *///?} elif >= 1.21.11 {
    @WrapMethod(
            method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V"
    )
    private void polyplus$inline$apolloHideHeadItem(PoseStack poseStack, SubmitNodeCollector collector, int light, LivingEntityRenderState state, float yRot, float xRot, Operation<Void> original) {
        if (!ApolloEntityEffects.isArmorHidden(state.polyplus$apolloUuid(), Limb.Armor.HELMET)) original.call(poseStack, collector, light, state, yRot, xRot);
    }
    //?} else {
    /*@WrapMethod(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V"
    )
    private void polyplus$inline$apolloHideHeadItem(PoseStack poseStack, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick, float age, float yRot, float xRot, Operation<Void> original) {
        if (!ApolloEntityEffects.isArmorHidden(entity.getUUID(), Limb.Armor.HELMET)) original.call(poseStack, buffers, light, entity, limbSwing, limbSwingAmount, partialTick, age, yRot, xRot);
    }
    *///?}
}
