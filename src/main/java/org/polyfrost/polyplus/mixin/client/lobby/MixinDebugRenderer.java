package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//? if >= 1.21.11 {
import net.minecraft.client.renderer.culling.Frustum;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(DebugRenderer.class)
public class MixinDebugRenderer {
    //? if >= 1.21.11 {
    @WrapMethod(method = "emitGizmos")
    private void polyplus$hideInLobby(Frustum frustum, double x, double y, double z, float partialTicks, Operation<Void> original) {
        if (LobbyScene.terrainActive()) return;
        original.call(frustum, x, y, z, partialTicks);
    }
    //?} else {
    /*@WrapMethod(method = "render")
    private void polyplus$hideInLobby(PoseStack poseStack, MultiBufferSource.BufferSource buffers, double x, double y, double z, Operation<Void> original) {
        if (!LobbyScene.terrainActive()) original.call(poseStack, buffers, x, y, z);
    }
    *///?}
}
//?}
