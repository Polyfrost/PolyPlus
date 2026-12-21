package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 26.2 {
import net.minecraft.client.gui.Gui;
//?} else {
/*import net.minecraft.client.Minecraft;
*///?}

/** Apollo `anti-portal-traps` server rule: standing in a nether portal no longer closes an open chat. */
@Mixin(LocalPlayer.class)
public class MixinApolloPortalTraps {
    //? if >= 26.2 {
    @WrapWithCondition(method = "handlePortalTransitionEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private boolean polyplus$apolloPortalTraps(Gui gui, Screen screen) {
    //?} elif >= 1.21.5 {
    /*@WrapWithCondition(method = "handlePortalTransitionEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private boolean polyplus$apolloPortalTraps(Minecraft minecraft, Screen screen) {
    *///?} else {
    /*@WrapWithCondition(method = "handleConfusionTransitionEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private boolean polyplus$apolloPortalTraps(Minecraft minecraft, Screen screen) {
    *///?}
        return !(ApolloServerRules.getAntiPortalTraps() && ClientPlatform.INSTANCE.currentScreen() instanceof ChatScreen);
    }
}
//?}
