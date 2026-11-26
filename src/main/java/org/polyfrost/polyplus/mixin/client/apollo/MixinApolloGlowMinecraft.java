package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Apollo glow module: outline the entities the server picked. */
@Mixin(Minecraft.class)
public class MixinApolloGlowMinecraft {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void polyplus$apolloGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && ApolloEntityEffects.glowColor(entity.getUUID()) != null) cir.setReturnValue(true);
    }
}
//?}
