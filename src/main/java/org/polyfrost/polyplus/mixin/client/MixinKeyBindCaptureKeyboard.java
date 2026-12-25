package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.lwjgl.input.Keyboard;
import org.polyfrost.polyplus.client.gui.screens.settings.KeyBindsPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Keyboard.class, remap = false)
public class MixinKeyBindCaptureKeyboard {
    @ModifyReturnValue(method = "next", at = @At("RETURN"))
    private static boolean polyplus$captureKey(boolean original) {
        if (original && KeyBindsPlatform.consumeKey(Keyboard.getEventKey(), Keyboard.getEventKeyState())) return Keyboard.next();
        return original;
    }
}
*///?}
