package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 26.3 {
import com.mojang.authlib.services.MinecraftServicesSessionService;
//?} else
//import com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService;

//? if >= 26.3 {
@Mixin(MinecraftServicesSessionService.class)
//?} else
//@Mixin(YggdrasilMinecraftSessionService.class)
public class MixinServicesSessionService {
    @ModifyExpressionValue(
        method = "getPropertySignatureState",
        at = @At(value = "INVOKE", target = "Lcom/mojang/authlib/properties/Property;hasSignature()Z"),
        remap = false
    )
    private boolean polyplus$emptySignatureIsUnsigned(boolean hasSignature, @Local(argsOnly = true) Property property) {
        return hasSignature && !property.signature().isEmpty();
    }
}
//?}
