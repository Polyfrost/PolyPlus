package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.ClientPlayerInteractionManager;
import net.minecraft.entity.EnderCrystalEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: Apollo crystal-optimizer server rule, an end crystal the player hits disappears at once on the client; the
// server still decides whether it exploded.
@Mixin(ClientPlayerInteractionManager.class)
public class MixinApolloLegacyCrystalOptimizer {
    @Inject(method = "attackEntity", at = @At("TAIL"))
    private void polyplus$apolloCrystalOptimizer(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (ApolloServerRules.getCrystalOptimizer() && target instanceof EnderCrystalEntity && !player.isSpectator()) target.discard();
    }
}
*///?}
