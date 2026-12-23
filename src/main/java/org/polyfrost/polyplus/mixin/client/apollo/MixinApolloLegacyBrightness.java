package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.GameRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;

// 1.8.9: Apollo override-brightness server rule, the lightmap uses the server's brightness instead of the player's.
@Mixin(GameRenderer.class)
public class MixinApolloLegacyBrightness {
    // Hooks the local the gamma is stored in, because BetterGamma changes the value that the field read returns
    @ModifyVariable(
        method = "updateLightMap", index = 17, at = @At(value = "STORE", ordinal = 0),
        slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/options/GameOptions;gamma:F"))
    )
    private float polyplus$apolloBrightness(float original) {
        Double gamma = ApolloServerRules.gamma();
        return gamma != null ? gamma.floatValue() : original;
    }
}
*///?}
