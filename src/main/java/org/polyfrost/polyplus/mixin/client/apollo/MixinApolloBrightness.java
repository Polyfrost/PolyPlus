package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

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
    //? if >= 26.1 {
    @WrapOperation(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    //?} else {
    /*@WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    *///?}
    private Object polyplus$apolloBrightness(OptionInstance<?> option, Operation<Object> original) {
        Double gamma = ApolloServerRules.gamma();
        if (gamma != null && option == Minecraft.getInstance().options.gamma()) return gamma;
        return original.call(option);
    }
}
//?}
