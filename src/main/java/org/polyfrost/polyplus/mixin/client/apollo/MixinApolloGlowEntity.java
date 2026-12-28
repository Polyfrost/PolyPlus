package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.UUID;

/** Apollo glow module: the outline takes the server's colour instead of the team colour. */
@Mixin(Entity.class)
public abstract class MixinApolloGlowEntity {
    @Shadow
    public abstract UUID getUUID();

    @ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
    private int polyplus$apolloGlowColor(int original) {
        Integer color = ApolloEntityEffects.glowColor(getUUID());
        return color != null && color != ApolloEntityEffects.TEAM_COLOR ? color & 0xFFFFFF : original;
    }
}
//?}
