package org.polyfrost.polyplus.mixin.client.apollo;

// Apollo `anti-portal-traps` server rule: a nether portal no longer closes an open chat. Newer versions keep chat open themselves.
//? if > 1.8.9 && < 1.21.2 {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public class MixinApolloPortalTraps {
    @WrapWithCondition(method = "handleConfusionTransitionEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private boolean polyplus$apolloPortalTraps(Minecraft minecraft, Screen screen) {
        return !(ApolloServerRules.getAntiPortalTraps() && ClientPlatform.INSTANCE.currentScreen() instanceof ChatScreen);
    }
}
*///?}
