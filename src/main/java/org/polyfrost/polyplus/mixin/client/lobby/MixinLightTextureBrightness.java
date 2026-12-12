package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 && < 26.1 {
/*//? if >= 1.21.11 {
/^import org.spongepowered.asm.mixin.injection.ModifyArg;
^///?} else {
/^import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
^///?}
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LightTexture.class, priority = 2000)
public class MixinLightTextureBrightness {
    //? if >= 1.21.11 {
    /^@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3))
    private float polyplus$lobbyNightVision(float intensity) {
        return LobbyScene.terrainActive() ? 0f : intensity;
    }

    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 6))
    private float polyplus$lobbyBrightness(float brightness) {
        return LobbyScene.terrainActive() ? Mth.clamp(brightness, 0f, 1f) : brightness;
    }
    ^///?} else {
    /^@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getNightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float polyplus$lobbyNightVision(float intensity) {
        return LobbyScene.terrainActive() ? 0f : intensity;
    }

    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 2, remap = false))
    private float polyplus$lobbyBrightness(float brightness) {
        return LobbyScene.terrainActive() ? Mth.clamp(brightness, 0f, 1f) : brightness;
    }
    ^///?}
}
*///?}
