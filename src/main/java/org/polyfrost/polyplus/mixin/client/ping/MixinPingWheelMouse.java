package org.polyfrost.polyplus.mixin.client.ping;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.gui.WheelOverlay;
import org.spongepowered.asm.mixin.Mixin;

//? if > 1.8.9 {
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Shadow;
//?} else {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
*///?}

//? if >= 1.21.9 {
import net.minecraft.client.input.MouseButtonInfo;
//?}

//? if > 1.8.9 {
@Mixin(MouseHandler.class)
//?} else {
/*@Mixin(GameRenderer.class)
*///?}
public class MixinPingWheelMouse {
    //? if > 1.8.9 {
    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @WrapMethod(method = "turnPlayer")
    private void polyplus$steerWheel(double movementTime, Operation<Void> original) {
        if (!WheelOverlay.consumeLook(accumulatedDX, accumulatedDY)) { original.call(movementTime); return; }
        accumulatedDX = 0.0;
        accumulatedDY = 0.0;
    }

    @WrapMethod(method = "onScroll")
    private void polyplus$scrollWheel(long window, double xOffset, double yOffset, Operation<Void> original) {
        if (WheelOverlay.consumeScroll(yOffset)) return;
        original.call(window, xOffset, yOffset);
    }
    //?}

    //? if >= 1.21.9 {
    @WrapMethod(method = "onButton")
    private void polyplus$clickWheel(long window, MouseButtonInfo button, int action, Operation<Void> original) {
        if (WheelOverlay.consumeButton(button.button(), action == 1)) return;
        original.call(window, button, action);
    }
    //?} elif > 1.8.9 {
    /*@WrapMethod(method = "onPress")
    private void polyplus$clickWheel(long window, int button, int action, int mods, Operation<Void> original) {
        if (WheelOverlay.consumeButton(button, action == 1)) return;
        original.call(window, button, action, mods);
    }
    *///?} else {
    /*@WrapWithCondition(method = "render(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;updateLocalPlayerCamera(FF)V"))
    private boolean polyplus$steerWheel(LocalPlayer player, float yaw, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        return !WheelOverlay.consumeLook(mc.mouse.x, -mc.mouse.y);
    }
    *///?}
}
