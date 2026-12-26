package org.polyfrost.polyplus.mixin.client;

import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseCursor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public class MixinPauseScreenCursor {
    @Inject(method = "init", at = @At("TAIL"))
    private void polyplus$cursorOnQuit(CallbackInfo ci) {
        PauseCursor.onVanillaInit((Screen) (Object) this);
    }
}
