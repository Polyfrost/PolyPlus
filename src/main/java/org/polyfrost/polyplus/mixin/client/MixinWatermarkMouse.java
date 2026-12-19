package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.MouseHandler;
import org.polyfrost.polyplus.client.gui.ClientWatermark;
import org.spongepowered.asm.mixin.Mixin;

//? if >= 1.21.9 {
import net.minecraft.client.input.MouseButtonInfo;
//?}

@Mixin(MouseHandler.class)
public class MixinWatermarkMouse {
    //? if >= 1.21.9 {
    @WrapMethod(method = "onButton")
    private void polyplus$dragWatermark(long window, MouseButtonInfo button, int action, Operation<Void> original) {
        if (button.button() != InputConstants.MOUSE_BUTTON_LEFT) { original.call(window, button, action); return; }
        if (action == 1 ? ClientWatermark.onPress() : action == 0 && ClientWatermark.onRelease()) return;
        original.call(window, button, action);
    }
    //?} else {
    /*@WrapMethod(method = "onPress")
    private void polyplus$dragWatermark(long window, int button, int action, int mods, Operation<Void> original) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT) { original.call(window, button, action, mods); return; }
        if (action == 1 ? ClientWatermark.onPress() : action == 0 && ClientWatermark.onRelease()) return;
        original.call(window, button, action, mods);
    }
    *///?}
}
//?}
