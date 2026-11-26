package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.DeltaTracker;
import org.polyfrost.polyplus.client.apollo.ApolloHudRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 26.2 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
//?} elif >= 26.1 {
/*import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?} else {
/*import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
*///?}

/** Draws the Apollo HUD pieces (holograms, team markers, cooldowns, stopwatches, titles) after the vanilla HUD. */
//? if >= 26.2 {
@Mixin(Hud.class)
//?} else {
/*@Mixin(Gui.class)
*///?}
public class MixinApolloHud {
    //? if >= 26.1 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void polyplus$apolloHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    //?} else {
    /*@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void polyplus$apolloHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    *///?}
        ApolloOverlayRenderer.render(graphics);
        ApolloHudRenderer.render(graphics);
    }
}
//?}
