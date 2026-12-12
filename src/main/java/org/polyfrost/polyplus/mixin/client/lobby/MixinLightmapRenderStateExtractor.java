package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LightmapRenderStateExtractor.class, priority = 2000)
public class MixinLightmapRenderStateExtractor {
    @Inject(method = "extract", at = @At("TAIL"))
    private void polyplus$lobbyBrightness(LightmapRenderState renderState, float partialTicks, CallbackInfo ci) {
        if (!LobbyScene.terrainActive()) return;
        renderState.brightness = Math.clamp(renderState.brightness, 0f, 1f);
        renderState.nightVisionEffectIntensity = 0f;
    }
}
//?}
