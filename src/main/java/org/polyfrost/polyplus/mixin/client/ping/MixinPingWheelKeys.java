package org.polyfrost.polyplus.mixin.client.ping;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.gui.WheelOverlay;
import org.spongepowered.asm.mixin.Mixin;

//? if > 1.8.9 {
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import org.polyfrost.oneconfig.internal.legacy.KeyCodes;
import org.spongepowered.asm.mixin.Unique;
*///?}

//? if >= 1.21.9 {
import net.minecraft.client.input.KeyEvent;
//?}

//? if > 1.8.9 {
@Mixin(KeyboardHandler.class)
//?} else {
/*@Mixin(Minecraft.class)
*///?}
public class MixinPingWheelKeys {
    //? if >= 1.21.9 {
    @WrapMethod(method = "keyPress")
    private void polyplus$escapeWheel(long window, int action, KeyEvent event, Operation<Void> original) {
        if (action == 1 && event.key() == InputConstants.KEY_ESCAPE && WheelOverlay.consumeEscape()) return;
        original.call(window, action, event);
    }
    //?} elif > 1.8.9 {
    /*@WrapMethod(method = "keyPress")
    private void polyplus$escapeWheel(long window, int key, int scancode, int action, int modifiers, Operation<Void> original) {
        if (action == 1 && key == InputConstants.KEY_ESCAPE && WheelOverlay.consumeEscape()) return;
        original.call(window, key, scancode, action, modifiers);
    }
    *///?} else {
    /*@Unique
    private boolean polyplus$swallowClick;

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pauseGame()V"))
    private boolean polyplus$escapeWheel(Minecraft minecraft) {
        return !WheelOverlay.consumeEscape();
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;set(IZ)V", ordinal = 0))
    private boolean polyplus$clickWheel(int keyCode, boolean pressed) {
        if (!WheelOverlay.consumeButton(KeyCodes.mouseFromLegacy(keyCode + 100), pressed)) return true;
        polyplus$swallowClick = true;
        return false;
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;click(I)V", ordinal = 0))
    private boolean polyplus$swallowWheelClick(int keyCode) {
        if (!polyplus$swallowClick) return true;
        polyplus$swallowClick = false;
        return false;
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
    private int polyplus$scrollWheel(int amount) {
        if (amount != 0 && WheelOverlay.consumeScroll(Math.signum(amount))) return 0;
        return amount;
    }
    *///?}
}
