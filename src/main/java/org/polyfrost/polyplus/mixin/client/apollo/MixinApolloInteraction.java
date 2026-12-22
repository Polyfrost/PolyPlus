package org.polyfrost.polyplus.mixin.client.apollo;

import org.polyfrost.polyplus.client.apollo.ApolloPacketEnrichment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Tells Apollo's packet enrichment when the player attacks an entity or uses the item in a hand. */
@Mixin(MultiPlayerGameMode.class)
public class MixinApolloInteraction {
    @Inject(method = "attack", at = @At("HEAD"))
    private void polyplus$apolloAttack(Player player, Entity target, CallbackInfo ci) {
        ApolloPacketEnrichment.onAttack(player, target);
    }

    @Inject(method = "useItem", at = @At("HEAD"))
    private void polyplus$apolloUseItem(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        ApolloPacketEnrichment.onItemUsed(player, hand);
    }

    @Inject(method = "useItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;ensureHasSentCarriedItem()V", shift = At.Shift.AFTER))
    private void polyplus$apolloUseItemPacket(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        ApolloPacketEnrichment.onUseItem(player, hand);
    }
}
//?} else {
/*import net.minecraft.client.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

// 1.8.9: tells Apollo's packet enrichment when the player attacks an entity or uses the held item.
@Mixin(ClientPlayerInteractionManager.class)
public class MixinApolloInteraction {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void polyplus$apolloAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        ApolloPacketEnrichment.onAttack(player, target);
    }

    @Inject(method = "useItem", at = @At("HEAD"))
    private void polyplus$apolloUseItem(PlayerEntity player, World world, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        ApolloPacketEnrichment.onItemUsed(player);
    }
}
*///?}
