package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.polyfrost.polyplus.client.apollo.ApolloCompetitiveCommands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apollo `competitive-game` server rule: commands that leave the game wait until the player confirms them. */
@Mixin(ClientPacketListener.class)
public class MixinApolloCommands {
    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloCompetitiveCommand(String command, CallbackInfo ci) {
        if (ApolloCompetitiveCommands.intercept(command)) ci.cancel();
    }
}
//?}
