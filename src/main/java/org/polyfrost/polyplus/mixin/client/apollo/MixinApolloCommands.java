package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.polyfrost.polyplus.client.apollo.ApolloCompetitiveCommands;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

/** Apollo `competitive-game` server rule: commands that leave the game wait until the player confirms them. */
@Mixin(ClientPacketListener.class)
public class MixinApolloCommands {
    @WrapMethod(method = "sendCommand")
    private void polyplus$apolloCompetitiveCommand(String command, Operation<Void> original) {
        if (!ApolloCompetitiveCommands.intercept(command)) original.call(command);
    }
}
//?}
