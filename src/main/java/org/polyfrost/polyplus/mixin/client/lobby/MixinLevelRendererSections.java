package org.polyfrost.polyplus.mixin.client.lobby;

//? if < 1.21.8 && > 1.8.9 {
/*import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.ShaderInstance;
import com.moulberry.mixinconstraints.annotations.IfModAbsent;
import net.minecraft.client.renderer.LevelRenderer;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModAbsent("sodium")
@IfModAbsent("vulkanmod")
@Mixin(LevelRenderer.class)
public class MixinLevelRendererSections {
    @Inject(method = "renderSectionLayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderInstance;apply()V"))
    private void polyplus$lobbyAim(CallbackInfo ci, @Local ShaderInstance shader) {
        if (LobbyScene.terrainActive()) shader.safeGetUniform("LobbyAim").set(LobbyScene.aimDistance());
    }
}
*///?}
