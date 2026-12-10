package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.mojang.authlib.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Base64;

//? if >= 26.3 {
import com.mojang.authlib.services.MinecraftServicesKeyInfo;
import com.mojang.authlib.services.ServicesKeyInfo;
//?} else {
/*import com.mojang.authlib.yggdrasil.ServicesKeyInfo;
import com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo;
*///?}

//? if >= 26.3 {
@Mixin(MinecraftServicesKeyInfo.class)
//?} else
//@Mixin(YggdrasilServicesKeyInfo.class)
public abstract class MixinServicesKeyInfo implements ServicesKeyInfo {
    @Inject(method = "validateProperty", at = @At("HEAD"), cancellable = true, remap = false)
    private void polyplus$rejectMalformedSignature(Property property, CallbackInfoReturnable<Boolean> cir) {
        if (property.signature() == null) return;
        byte[] signature;
        try {
            signature = Base64.getDecoder().decode(property.signature());
        } catch (IllegalArgumentException e) {
            cir.setReturnValue(false);
            return;
        }
        if (signature.length * 8 != signatureBitCount()) cir.setReturnValue(false);
    }
}
//?}
