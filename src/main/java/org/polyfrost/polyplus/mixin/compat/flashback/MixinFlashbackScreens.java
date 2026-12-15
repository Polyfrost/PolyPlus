package org.polyfrost.polyplus.mixin.compat.flashback;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.polyplus.client.gui.MainMenuReplacement;
import org.polyfrost.polyplus.client.gui.pausescreen.OneClientPauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.Flashback", remap = false)
public class MixinFlashbackScreens {
    @ModifyReturnValue(method = "canReplaceScreen", at = @At("RETURN"), remap = false, require = 0, expect = 0)
    private static boolean polyplus$openOverMainMenu(boolean original, @Local(argsOnly = true) Screen screen) {
        return original || MainMenuReplacement.isMenu(screen) || screen instanceof OneClientPauseScreen;
    }
}
//?}
