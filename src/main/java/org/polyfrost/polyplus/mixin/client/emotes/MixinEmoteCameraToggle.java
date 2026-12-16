package org.polyfrost.polyplus.mixin.client.emotes;

import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.client.emotes.EmoteCamera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.CameraType;
//?} else {
/*import net.minecraft.client.options.GameOptions;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

@Mixin(Minecraft.class)
public class MixinEmoteCameraToggle {
    //? if > 1.8.9 {
    @ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;cycle()Lnet/minecraft/client/CameraType;"))
    private CameraType polyplus$skipFirstPersonWhileEmoting(CameraType next) {
        return next.isFirstPerson() && EmoteCamera.skipsFirstPerson() ? next.cycle() : next;
    }
    //?} else {
    /*@Shadow public GameOptions options;

    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/client/options/GameOptions;perspective:I", opcode = Opcodes.PUTFIELD, ordinal = 0, shift = At.Shift.AFTER))
    private void polyplus$skipFirstPersonWhileEmoting(CallbackInfo ci) {
        if (options.perspective > 2 && EmoteCamera.skipsFirstPerson()) options.perspective = 1;
    }
    *///?}
}
