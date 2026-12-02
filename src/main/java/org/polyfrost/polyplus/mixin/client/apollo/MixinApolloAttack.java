package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloPacketEnrichment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Tells Apollo's packet enrichment when the player attacks an entity (it reports attacks on other players). */
@Mixin(MultiPlayerGameMode.class)
public class MixinApolloAttack {
    @Inject(method = "attack", at = @At("HEAD"))
    private void polyplus$apolloAttack(Player player, Entity target, CallbackInfo ci) {
        ApolloPacketEnrichment.onAttack(player, target);
    }
}
//?} else {
/*import net.minecraft.client.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;

// 1.8.9: tells Apollo's packet enrichment when the player attacks an entity (it reports attacks on other players).
@Mixin(ClientPlayerInteractionManager.class)
public class MixinApolloAttack {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void polyplus$apolloAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        ApolloPacketEnrichment.onAttack(player, target);
    }
}
*///?}
