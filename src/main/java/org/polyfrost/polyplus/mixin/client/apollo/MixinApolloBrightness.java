package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

//? if >= 26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
//?} else {
/*import net.minecraft.client.renderer.LightTexture;
*///?}

/** Apollo `override-brightness` server rule: the lightmap uses the server's brightness instead of the player's. */
//? if >= 26.1 {
@Mixin(LightmapRenderStateExtractor.class)
//?} else {
/*@Mixin(LightTexture.class)
*///?}
public class MixinApolloBrightness {
    // Hooks the conversion after the option is read, because BetterGamma changes the value that the read returns
    @ModifyExpressionValue(
            //? if >= 26.1 {
            method = "extract",
            //?} else {
            /*method = "updateLightTexture",
            *///?}
            at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 0),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;"))
    )
    private float polyplus$apolloBrightness(float original) {
        Double gamma = ApolloServerRules.gamma();
        return gamma != null ? gamma.floatValue() : original;
    }
}
//?}
