package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.screens.ChatScreen;
import org.polyfrost.polyplus.client.apollo.ApolloChatButtons;
import org.polyfrost.polyplus.client.featured.EmojiOverlayAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
//? if >= 1.21.10 {
import net.minecraft.client.input.MouseButtonEvent;
//?}

/**
 * Apollo chat buttons: drawn in the strip above the chat input while the chat is open, and clickable there. Command
 * suggestions, help and errors and the emoji overlays open over the same strip, so they take its place while they show.
 */
@Mixin(ChatScreen.class)
public class MixinApolloChatScreen {
    @Shadow
    CommandSuggestions commandSuggestions;

    @Unique
    private boolean polyplus$stripFree() {
        return !((EmojiOverlayAccess) this).polyplus$emojiOverlayOpen() && !commandSuggestions.isVisible()
            && ((ApolloCommandSuggestionsAccessor) commandSuggestions).polyplus$commandUsage().isEmpty();
    }

    //? if >= 26.4 {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void polyplus$apolloChatButtons(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (polyplus$stripFree()) ApolloChatButtons.render(graphics, graphics.mouseX(), graphics.mouseY());
    }
    //?} elif >= 26.1 {
    /*@Inject(method = "extractRenderState", at = @At("TAIL"))
    private void polyplus$apolloChatButtons(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (polyplus$stripFree()) ApolloChatButtons.render(graphics, mouseX, mouseY);
    }
    *///?} else {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void polyplus$apolloChatButtons(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (polyplus$stripFree()) ApolloChatButtons.render(graphics, mouseX, mouseY);
    }
    *///?}

    //? if >= 1.21.10 {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloChatButtonClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() == 0 && polyplus$stripFree() && ApolloChatButtons.click(event.x(), event.y())) cir.setReturnValue(true);
    }
    //?} else {
    /*@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloChatButtonClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button == 0 && polyplus$stripFree() && ApolloChatButtons.click(mouseX, mouseY)) cir.setReturnValue(true);
    }
    *///?}
}
//?} else {
/*import net.minecraft.client.gui.screen.game.ChatScreen;
import org.polyfrost.polyplus.client.apollo.ApolloChatButtons;
import org.polyfrost.polyplus.client.featured.EmojiOverlayAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: Apollo chat buttons, drawn in the strip above the chat input while the chat is open, and clickable there.
@Mixin(ChatScreen.class)
public class MixinApolloChatScreen {
    @Inject(method = "render", at = @At("TAIL"))
    private void polyplus$apolloChatButtons(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
        if (!((EmojiOverlayAccess) this).polyplus$emojiOverlayOpen()) ApolloChatButtons.render(mouseX, mouseY);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloChatButtonClick(int mouseX, int mouseY, int button, CallbackInfo ci) {
        if (button == 0 && !((EmojiOverlayAccess) this).polyplus$emojiOverlayOpen() && ApolloChatButtons.click(mouseX, mouseY)) ci.cancel();
    }
}
*///?}
