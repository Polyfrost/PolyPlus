package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.ChatScreen;
import org.polyfrost.polyplus.client.apollo.ApolloCompetitiveCommands;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: the competitive-game rule (commands that leave the game ask first) and anti-portal-traps (standing in a nether
// portal no longer closes an open chat, so a player trapped in one can still chat).
@Mixin(LocalClientPlayerEntity.class)
public class MixinApolloLegacyPlayer {
    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloCompetitive(String message, CallbackInfo ci) {
        if (message.startsWith("/") && ApolloCompetitiveCommands.intercept(message.substring(1))) ci.cancel();
    }

    @WrapOperation(method = "mobTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;openScreen(Lnet/minecraft/client/gui/screen/Screen;)V"))
    private void polyplus$apolloPortalTraps(Minecraft minecraft, Screen screen, Operation<Void> original) {
        if (!(ApolloServerRules.getAntiPortalTraps() && minecraft.screen instanceof ChatScreen)) original.call(minecraft, screen);
    }
}
*///?}
