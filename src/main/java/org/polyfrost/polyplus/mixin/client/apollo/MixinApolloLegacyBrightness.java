package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.GameRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

// 1.8.9: Apollo override-brightness server rule, the lightmap uses the server's brightness instead of the player's.
@Mixin(GameRenderer.class)
public class MixinApolloLegacyBrightness {
    @ModifyExpressionValue(method = "updateLightMap", at = @At(value = "FIELD", target = "Lnet/minecraft/client/options/GameOptions;gamma:F"))
    private float polyplus$apolloBrightness(float original) {
        Double gamma = ApolloServerRules.gamma();
        return gamma != null ? gamma.floatValue() : original;
    }
}
*///?}
