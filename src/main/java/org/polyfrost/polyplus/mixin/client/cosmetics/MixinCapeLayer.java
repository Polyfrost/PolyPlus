package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if >= 1.21.4 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.polyfrost.polyplus.compat.EntityModelFeaturesCompat;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

@Mixin(CapeLayer.class)
public abstract class MixinCapeLayer {
    @WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V")
    private void polyplus$followRoot(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot, Operation<Void> original) {
        poseStack.pushPose();
        try {
            if (!EntityModelFeaturesCompat.animatesRoot(((RenderLayer<?, ?>) (Object) this).getParentModel())) {
                ((RenderLayer<?, ?>) (Object) this).getParentModel().root().translateAndRotate(poseStack);
            }
            original.call(poseStack, collector, light, state, yRot, xRot);
        } finally {
            poseStack.popPose();
        }
    }
}
//?}
