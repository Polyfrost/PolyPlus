package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.screen.game.ChatScreen;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// 1.8.9: Apollo max-chat-length server rule. 1.8 servers read at most 100 characters a message, so the limit can only
// go down from there.
@Mixin(ChatScreen.class)
public class MixinApolloLegacyChatLength {
    @ModifyConstant(method = "init", constant = @Constant(intValue = 100))
    private int polyplus$apolloChatLength(int vanilla) {
        Integer rule = ApolloServerRules.getMaxChatLength();
        return rule == null ? vanilla : Math.max(1, Math.min(vanilla, rule));
    }
}
*///?}
