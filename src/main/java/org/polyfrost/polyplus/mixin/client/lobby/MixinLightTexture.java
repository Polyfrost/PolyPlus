package org.polyfrost.polyplus.mixin.client.lobby;

//? if < 26.1 && > 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.util.Mth;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.lobby.LobbySky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
//? if < 1.21.11 {
/^import com.llamalad7.mixinextras.sugar.Local;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
^///?}

@Mixin(LightTexture.class)
public class MixinLightTexture {
    //? if < 1.21.11 {
    /^@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LightTexture;getBrightness(Lnet/minecraft/world/level/dimension/DimensionType;I)F"))
    private float polyplus$caveBrightness(float brightness) {
        return LobbyScene.terrainActive() ? LobbySky.caveBrightness(brightness) : brightness;
    }
    ^///?} else {
    /^@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/DimensionType;ambientLight()F"))
    private float polyplus$caveAmbient(float ambient) {
        return LobbyScene.terrainActive() ? LobbySky.caveAmbient(ambient) : ambient;
    }
    ^///?}

    //? if < 1.21.11 {
    /^@ModifyVariable(method = "updateLightTexture", at = @At("STORE"), ordinal = 2)
    private float polyplus$lobbySkyFactor(float factor) {
        return LobbyScene.terrainActive() ? LobbySky.skyLightFactor(factor) : factor;
    }

    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;lerp(Lorg/joml/Vector3fc;F)Lorg/joml/Vector3f;", ordinal = 0, remap = false))
    private Vector3f polyplus$lobbySkyLight(Vector3f color) {
        return LobbyScene.terrainActive() ? new Vector3f(LobbySky.skyLightColor(color)) : color;
    }

    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LightTexture;notGamma(F)F", ordinal = 0))
    private float polyplus$notGammaRed(float original, @Local(ordinal = 1) Vector3f color) {
        return LobbyScene.terrainActive() ? LobbySky.notGamma(color.x, color) : original;
    }

    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LightTexture;notGamma(F)F", ordinal = 1))
    private float polyplus$notGammaGreen(float original, @Local(ordinal = 1) Vector3f color) {
        return LobbyScene.terrainActive() ? LobbySky.notGamma(color.y, color) : original;
    }

    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LightTexture;notGamma(F)F", ordinal = 2))
    private float polyplus$notGammaBlue(float original, @Local(ordinal = 1) Vector3f color) {
        return LobbyScene.terrainActive() ? LobbySky.notGamma(color.z, color) : original;
    }

    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;lerp(Lorg/joml/Vector3fc;F)Lorg/joml/Vector3f;", remap = false), slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;")))
    ^///?} else {
    /^@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 6))
    ^///?}
    private float polyplus$lobbyBrightness(float brightness) {
        return LobbyScene.terrainActive() ? Mth.clamp(Minecraft.getInstance().options.gamma().get().floatValue(), 0f, 1f) : brightness;
    }

    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getNightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float polyplus$noLobbyNightVision(float scale) {
        return LobbyScene.terrainActive() ? 0f : scale;
    }
}
*///?}
