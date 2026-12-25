package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.21.1 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

// Apollo nametag override lines in place of the player's name, stacked upward through vanilla's nametag like on Lunar.
@Mixin(PlayerRenderer.class)
public class MixinApolloLegacyPlayerNametag {
    // around MixinNameTagPlayer, so every line gets the nameplate and not only the first
    @AllowInjector.OriginalCall(reason = "Each line of the override is drawn as its own nametag")
    @WrapOperation(
        order = 1001,
        method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;renderNameTag(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
            ordinal = 1
        )
    )
    private void polyplus$renderApolloLines(
        PlayerRenderer renderer,
        Entity entity,
        Component name,
        PoseStack poseStack,
        MultiBufferSource buffers,
        int lightCoords,
        float partialTick,
        Operation<Void> original
    ) {
        List<Component> lines = ApolloNametags.lines(entity.getUUID());
        if (lines.isEmpty()) {
            original.call(renderer, entity, name, poseStack, buffers, lightCoords, partialTick);
            return;
        }
        poseStack.pushPose();
        for (int i = lines.size() - 1; i >= 0; i--) {
            original.call(renderer, entity, lines.get(i), poseStack, buffers, lightCoords, partialTick);
            poseStack.translate(0.0F, 9.0F * 1.15F * 0.025F, 0.0F);
        }
        poseStack.popPose();
    }
}
*///?}
