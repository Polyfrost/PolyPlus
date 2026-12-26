package org.polyfrost.polyplus.mixin.compat.oneconfig;

import org.polyfrost.oneconfig.api.hud.v1.HudClickInput;
import org.polyfrost.polyplus.client.gui.MainMenuReplacement;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Click regions of HUDs hidden behind the main menu and lobby stay active, so they would take clicks from the menu. */
@Mixin(value = HudClickInput.class, remap = false)
public class MixinHudClickInput {
    @Inject(method = "consumeButton", at = @At("HEAD"), cancellable = true)
    private void polyplus$ignoreHudsBehindMenu(int button, boolean pressed, CallbackInfoReturnable<Boolean> cir) {
        if (pressed && (LobbyScene.showing() || MainMenuReplacement.isMenu(ClientPlatform.INSTANCE.currentScreen()))) cir.setReturnValue(false);
    }
}
