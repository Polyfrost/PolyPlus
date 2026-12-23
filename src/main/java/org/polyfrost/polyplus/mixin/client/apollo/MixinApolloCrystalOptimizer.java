package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import org.polyfrost.polyplus.client.apollo.ApolloCrystals;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apollo `crystal-optimizer` server rule, see {@link ApolloCrystals}. */
@Mixin(MultiPlayerGameMode.class)
public class MixinApolloCrystalOptimizer {
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloCrystalOptimizer(Player player, Entity target, CallbackInfo ci) {
        if (!ApolloServerRules.getCrystalOptimizer() || player.isSpectator() || !(target instanceof EndCrystal crystal)) return;
        if (ApolloCrystals.damages(player)) ApolloCrystals.hit(crystal);
        else ci.cancel();
    }
}
//?}
