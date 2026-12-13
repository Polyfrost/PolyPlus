package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >= 1.21.11 {
import net.minecraft.client.renderer.fog.FogRenderer;
//?} else {
/*import net.minecraft.client.renderer.FogRenderer;
*///?}

@Mixin(value = FogRenderer.class, priority = 2000)
public class MixinFogNightVision {
    //? if >= 26.2 {
    @ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;nightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float polyplus$lobbyNightVision(float scale) {
        return LobbyScene.terrainActive() ? 0f : scale;
    }
    //?} elif >= 1.21.11 {
    /*@ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getNightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float polyplus$lobbyNightVision(float scale) {
        return LobbyScene.terrainActive() ? 0f : scale;
    }
    *///?} else {
    /*@ModifyExpressionValue(method = "setupColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getNightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private static float polyplus$lobbyNightVision(float scale) {
        return LobbyScene.terrainActive() ? 0f : scale;
    }
    *///?}
}
//?}
