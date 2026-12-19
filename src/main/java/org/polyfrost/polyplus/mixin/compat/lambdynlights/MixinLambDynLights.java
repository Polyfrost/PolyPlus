package org.polyfrost.polyplus.mixin.compat.lambdynlights;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.LambDynLights", remap = false)
public class MixinLambDynLights {
    @WrapMethod(method = "onEndLevelTick", remap = false, require = 0, expect = 0)
    private void polyplus$skipLobbyTick(Operation<Void> original) {
        if (polyplus$outsideWorld()) return;
        original.call();
    }

    @WrapMethod(method = "addLightSource", remap = false, require = 0, expect = 0)
    private void polyplus$skipLobbySource(Operation<Void> original) {
        if (polyplus$outsideWorld()) return;
        original.call();
    }

    @WrapMethod(method = "getDynamicLightLevel", remap = false, require = 0, expect = 0)
    private double polyplus$noLobbyLight(Operation<Double> original) {
        if (polyplus$outsideWorld()) return 0.0;
        return original.call();
    }

    @Unique
    private static boolean polyplus$outsideWorld() {
        //? if > 1.8.9 {
        return LobbyApi.isRendering() || Minecraft.getInstance().level == null;
        //?} else {
        /*return LobbyApi.isRendering() || Minecraft.getInstance().level == null;
        *///?}
    }
}
