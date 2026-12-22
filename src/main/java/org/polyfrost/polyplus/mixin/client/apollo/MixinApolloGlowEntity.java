package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/** Apollo glow module: the outline takes the server's colour instead of the team colour. */
@Mixin(Entity.class)
public abstract class MixinApolloGlowEntity {
    @Shadow
    public abstract UUID getUUID();

    @Inject(method = "getTeamColor", at = @At("RETURN"), cancellable = true)
    private void polyplus$apolloGlowColor(CallbackInfoReturnable<Integer> cir) {
        Integer color = ApolloEntityEffects.glowColor(getUUID());
        if (color != null && color != ApolloEntityEffects.TEAM_COLOR) cir.setReturnValue(color & 0xFFFFFF);
    }
}
//?}
