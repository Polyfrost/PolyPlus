package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.ChatScreen;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Apollo `max-chat-length` server rule: the chat box takes no more characters than the server allows. */
@Mixin(ChatScreen.class)
public class MixinApolloChatLength {
    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/EditBox;setMaxLength(I)V"))
    private int polyplus$apolloChatLength(int length) {
        return Math.min(length, ApolloServerRules.chatLength());
    }
}
//?}
