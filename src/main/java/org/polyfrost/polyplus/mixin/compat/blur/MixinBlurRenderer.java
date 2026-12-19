package org.polyfrost.polyplus.mixin.compat.blur;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.compose.minecraft.screen.ComposeScreen;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "eu.midnightdust.blur.BlurRenderer", remap = false)
public class MixinBlurRenderer {
    @WrapMethod(method = "shouldBlur", remap = false, require = 0, expect = 0)
    private static boolean polyplus$keepOwnScreensSharp(Operation<Boolean> original) {
        if (LobbyScene.showing() || ClientPlatform.INSTANCE.currentScreen() instanceof ComposeScreen) return false;
        return original.call();
    }
}
*///?}
