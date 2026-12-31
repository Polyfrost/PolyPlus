package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.render.Window;
import com.mojang.blaze3d.platform.GlStateManager;
import org.polyfrost.polyplus.client.apollo.ApolloChatButtons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9 draws the chat lower than newer versions, so it moves up (with its clicks) while the Apollo chat buttons show.
@Mixin(ChatComponent.class)
public class MixinApolloChatGui {
    @Inject(method = "render", at = @At("HEAD"))
    private void polyplus$raiseChat(int ticks, CallbackInfo ci) {
        GlStateManager.pushMatrix();
        GlStateManager.translatef(0f, -ApolloChatButtons.chatShift(), 0f);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void polyplus$endRaiseChat(int ticks, CallbackInfo ci) {
        GlStateManager.popMatrix();
    }

    // the mouse position is in window pixels from the bottom
    @ModifyVariable(method = "getMessageAt", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int polyplus$raiseChatClick(int mouseY) {
        return mouseY - ApolloChatButtons.chatShift() * new Window(Minecraft.getInstance()).getScale();
    }
}
*///?}
