package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 && < 26.1 {
/*import net.minecraft.client.KeyboardHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.gui.screens.settings.KeyBindsPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class MixinKeyBindCaptureChar {
    @WrapMethod(method = "charTyped")
    private void polyplus$blockCaptureChar(Operation<Void> original) {
        if (KeyBindsPlatform.blockChar()) return;
        original.call();
    }
}
*///?}
