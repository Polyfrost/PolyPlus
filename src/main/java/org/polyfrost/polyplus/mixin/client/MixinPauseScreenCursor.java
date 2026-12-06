package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.PauseScreen;
//?} else {
/*import net.minecraft.client.gui.screen.menu.GameMenuScreen;
*///?}
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseCursor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if > 1.8.9 {
@Mixin(PauseScreen.class)
//?} else {
/*@Mixin(GameMenuScreen.class)
*///?}
public class MixinPauseScreenCursor {
    @Inject(method = "init", at = @At("TAIL"))
    private void polyplus$cursorOnQuit(CallbackInfo ci) {
        PauseCursor.onVanillaInit((Screen) (Object) this);
    }
}
