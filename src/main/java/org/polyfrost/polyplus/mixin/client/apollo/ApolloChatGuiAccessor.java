package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.ChatMessage;
import net.minecraft.client.gui.chat.ChatGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

// 1.8.9: the chat's full message list, so Apollo live messages can be found and taken back.
@Mixin(ChatGui.class)
public interface ApolloChatGuiAccessor {
    @Accessor("messages")
    List<ChatMessage> polyplus$messages();
}
*///?}
