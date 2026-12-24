package org.polyfrost.polyplus.mixin.compat.steamify;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsMemory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// Steamify treats vanilla Controls as a configuration screen: it keeps the profile and pauses action sets there
@Pseudo
@Mixin(targets = {"com.rousev.steamify.Steamify", "com.rousev.steamify.Bindings"}, remap = false)
public class MixinSteamifyControlsScreen {
    @ModifyExpressionValue(
        method = {"followInput", "configuring", "prompt"},
        at = @At(value = "CONSTANT", args = "classValue=net/minecraft/client/gui/screens/options/controls/KeyBindsScreen"),
        require = 0,
        expect = 1,
        remap = false
    )
    private boolean polyplus$controlsPage(boolean isKeyBinds) {
        return isKeyBinds || SettingsMemory.showingControls();
    }
}
