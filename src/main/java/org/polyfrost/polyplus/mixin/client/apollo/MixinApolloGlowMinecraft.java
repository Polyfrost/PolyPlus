package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Apollo glow module: outline the entities the server picked. */
@Mixin(Minecraft.class)
public class MixinApolloGlowMinecraft {
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean polyplus$apolloGlow(boolean original, Entity entity) {
        return original || ApolloEntityEffects.glowColor(entity.getUUID()) != null;
    }
}
//?}
