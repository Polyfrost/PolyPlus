package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.lwjgl.input.Mouse;
import org.polyfrost.polyplus.client.gui.screens.settings.KeyBindsPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Mouse.class, remap = false)
public class MixinKeyBindCaptureMouse {
    @ModifyReturnValue(method = "next", at = @At("RETURN"))
    private static boolean polyplus$captureButton(boolean original) {
        if (original && KeyBindsPlatform.consumeMouse(Mouse.getEventButton(), Mouse.getEventButtonState())) return Mouse.next();
        return original;
    }
}
*///?}
