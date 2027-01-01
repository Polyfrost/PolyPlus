package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Overlay;
import org.jspecify.annotations.Nullable;
import org.polyfrost.polyplus.client.lobby.StartupOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
public class MixinLobbyReloadKeyboard {
    //? if >= 26.3 {
    @ModifyExpressionValue(method = {"charTyped", "textEditing"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;"), require = 2)
    //?} elif >= 26.2 {
    /*@ModifyExpressionValue(method = {"charTyped", "preeditCallback"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;"), require = 2)
    *///?} elif >= 26.1 {
    /*@ModifyExpressionValue(method = {"charTyped", "preeditCallback"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;"), require = 2)
    *///?} else {
    /*@ModifyExpressionValue(method = "charTyped", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;"))
    *///?}
    @Unique
    private @Nullable Overlay polyplus$reachLobby(@Nullable Overlay overlay) {
        return StartupOverlay.inputOverlay(overlay);
    }
}
//?}
