package org.polyfrost.polyplus.mixin.client;

//? if >= 26.3 {
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.client.PolyPlusPauseConfig;
import org.polyfrost.polyplus.client.social.SocialOverlay;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 moved the Open to LAN flow into World Options, so that screen's Multiplayer section is swapped for
 * the PolyPlus host flow.
 */
@Mixin(WorldOptionsScreen.class)
public class MixinWorldOptionsScreen {
    @Inject(method = "multiplayerOptions", at = @At("HEAD"), cancellable = true)
    private void polyplus$replaceMultiplayerOptions(LinearLayout content, IntegratedServer server, CallbackInfo ci) {
        // once published, vanilla's section is the only way to change the port, guest access, or stop hosting
        if (!PolyPlusPauseConfig.getReplacePauseLanButton() || server.isPublished()) return;
        ci.cancel();
        content.addChild(
                Button.builder(
                        Component.translatable("polyplus.hostWorld"),
                        button -> SocialOverlay.INSTANCE.openHostCurrentWorld(ClientPlatform.INSTANCE.currentScreen())
                )
                        .width(308)
                        .build()
        );
    }
}
//?}
