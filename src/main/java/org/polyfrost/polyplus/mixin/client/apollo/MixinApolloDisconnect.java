package org.polyfrost.polyplus.mixin.client.apollo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.polyfrost.polyplus.client.apollo.ApolloCompetitiveCommands;
import org.spongepowered.asm.mixin.Mixin;
//? if > 1.8.9 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
//?} else {
/*import net.minecraft.client.gui.screen.menu.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
*///?}
//? if >= 26.4 {
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.chat.report.Report;
//?}

/**
 * Apollo `competitive-game` server rule: the disconnect button asks first. On modern versions every way to quit to the
 * title from a world (pause menu, death screen) goes through the unsent chat report check.
 */
//? if > 1.8.9 {
@Mixin(ReportingContext.class)
//?} else {
/*@Mixin(GameMenuScreen.class)
*///?}
public class MixinApolloDisconnect {
    //? if >= 26.4 {
    @WrapMethod(method = "draftReportHandled(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/Screen;Ljava/lang/Runnable;ZLjava/util/function/Predicate;)V")
    private void polyplus$apolloDisconnect(Minecraft minecraft, Screen lastScreen, Runnable onDiscard, boolean quitToTitle, Predicate<Report> canHandle, Operation<Void> original) {
        Runnable disconnect = () -> original.call(minecraft, lastScreen, onDiscard, quitToTitle, canHandle);
        if (!quitToTitle || !ApolloCompetitiveCommands.interceptDisconnect(disconnect)) disconnect.run();
    }
    //?} elif > 1.8.9 {
    /*@WrapMethod(method = "draftReportHandled")
    private void polyplus$apolloDisconnect(Minecraft minecraft, Screen lastScreen, Runnable onDiscard, boolean quitToTitle, Operation<Void> original) {
        Runnable disconnect = () -> original.call(minecraft, lastScreen, onDiscard, quitToTitle);
        if (!quitToTitle || !ApolloCompetitiveCommands.interceptDisconnect(disconnect)) disconnect.run();
    }
    *///?} else {
    /*@WrapMethod(method = "buttonClicked")
    private void polyplus$apolloDisconnect(ButtonWidget button, Operation<Void> original) {
        Runnable click = () -> original.call(button);
        if (button.id != 1 || !ApolloCompetitiveCommands.interceptDisconnect(click)) click.run();
    }
    *///?}
}
