package org.polyfrost.polyplus.mixin.compat.waveycapes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if >= 1.21.10 {
import org.polyfrost.polyplus.client.gui.preview.PlayerPreviewRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?}

@Pseudo
@Mixin(targets = "dev.tr7zw.waveycapes.renderlayers.CustomCapeRenderLayer", remap = false)
public class MixinCustomCapeRenderLayer {
    //? if >= 1.21.10 {
    @WrapMethod(method = "submit", remap = false, require = 0, expect = 0)
    private void polyplus$skipForDirectPreview(Operation<Void> original) {
        if (PlayerPreviewRenderer.isDirectPreview()) return;
        original.call();
    }
    //?}
}
