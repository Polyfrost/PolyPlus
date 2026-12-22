package org.polyfrost.polyplus.mixin.client.apollo;

//? if >= 1.21.10 && < 26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

// Apollo nametag override lines above the bottom one, which already replaced the name in the render state.
@Mixin(AvatarRenderer.class)
public class MixinApolloAvatarNametag {
    @Inject(
        method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
        at = @At("TAIL")
    )
    private void polyplus$submitApolloLines(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state.nameTag == null || state.nameTagAttachment == null) return;
        List<Component> lines = ApolloNametags.lines(((ApolloRenderStateAccess) state).polyplus$apolloUuid());
        if (lines.size() < 2) return;
        // same spacing vanilla puts between the below-name score and the name
        float step = 9.0F * 1.15F * 0.025F;
        int offset = state.showExtraEars ? -10 : 0;
        poseStack.pushPose();
        poseStack.translate(0.0F, state.scoreText != null ? step * 2 : step, 0.0F);
        for (int i = lines.size() - 2; i >= 0; i--) {
            collector.submitNameTag(poseStack, state.nameTagAttachment, offset, lines.get(i), !state.isDiscrete, state.lightCoords, state.distanceToCameraSq, camera);
            poseStack.translate(0.0F, step, 0.0F);
        }
        poseStack.popPose();
    }
}
*///?}
