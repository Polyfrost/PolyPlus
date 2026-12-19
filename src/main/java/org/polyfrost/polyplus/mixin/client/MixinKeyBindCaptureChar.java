package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 && < 26.1 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.KeyboardHandler;
import org.polyfrost.polyplus.client.gui.screens.settings.KeyBindsPlatform;
import org.spongepowered.asm.mixin.Mixin;
//? if >= 1.21.9
/^import net.minecraft.client.input.CharacterEvent;^/

@Mixin(KeyboardHandler.class)
public class MixinKeyBindCaptureChar {
    @WrapMethod(method = "charTyped")
    //? if >= 1.21.9 {
    /^private void polyplus$blockCaptureChar(long window, CharacterEvent event, Operation<Void> original) {
        if (KeyBindsPlatform.blockChar()) return;
        original.call(window, event);
    }
    ^///?} else {
    /^private void polyplus$blockCaptureChar(long window, int codepoint, int modifiers, Operation<Void> original) {
        if (KeyBindsPlatform.blockChar()) return;
        original.call(window, codepoint, modifiers);
    }
    ^///?}
}
*///?}
