package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.mojang.authlib.properties.Property;
import org.apache.commons.codec.binary.Base64;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;

@Mixin(value = Property.class, remap = false)
public abstract class MixinLegacyProperty {
    @Shadow @Final private String signature;

    @Inject(method = "isSignatureValid", at = @At("HEAD"), cancellable = true)
    private void polyplus$rejectMalformedSignature(PublicKey publicKey, CallbackInfoReturnable<Boolean> cir) {
        if (signature == null || !(publicKey instanceof RSAPublicKey)) return;
        int expectedLength = (((RSAPublicKey) publicKey).getModulus().bitLength() + 7) / 8;
        if (Base64.decodeBase64(signature).length != expectedLength) cir.setReturnValue(false);
    }
}
*///?}
