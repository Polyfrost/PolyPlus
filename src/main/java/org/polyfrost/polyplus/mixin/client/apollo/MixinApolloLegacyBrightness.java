package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.options.GameOptions;
import net.minecraft.client.render.GameRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 1.8.9: Apollo override-brightness server rule, the lightmap uses the server's brightness instead of the player's.
@Mixin(GameRenderer.class)
public class MixinApolloLegacyBrightness {
    @Redirect(method = "updateLightMap", at = @At(value = "FIELD", target = "Lnet/minecraft/client/options/GameOptions;gamma:F"))
    private float polyplus$apolloBrightness(GameOptions options) {
        Double gamma = ApolloServerRules.gamma();
        return gamma != null ? gamma.floatValue() : options.gamma;
    }
}
*///?}
