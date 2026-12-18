package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import net.minecraft.client.Options;
//?} else {
/*import net.minecraft.client.options.GameOptions;
*///?}
import org.polyfrost.polyplus.client.PolyPlusScreensConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if > 1.8.9 {
@Mixin(Options.class)
//?} else {
/*@Mixin(GameOptions.class)
*///?}
public abstract class MixinOptionsHideServerAddress {
    @Shadow
    public boolean hideServerAddress;

    @Inject(method = "load", at = @At("RETURN"))
    private void polyplus$mirrorHideServerAddress(CallbackInfo ci) {
        PolyPlusScreensConfig.setHideServerAddress(this.hideServerAddress);
    }
}
