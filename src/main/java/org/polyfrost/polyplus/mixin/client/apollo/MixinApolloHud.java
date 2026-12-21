package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.DeltaTracker;
import org.polyfrost.polyplus.client.apollo.ApolloMarkerRenderer;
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

/** Draws the Apollo overlay (team markers, markers) just before chat, so chat, the tab list and titles stay on top of it. */
//? if >= 26.2 {
@Mixin(Hud.class)
//?} else {
/*@Mixin(Gui.class)
*///?}
public class MixinApolloHud {
    //? if >= 26.4 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Hud;extractChat(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void polyplus$apolloHud(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //?} elif >= 26.2 {
    /*@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Hud;extractChat(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
    private void polyplus$apolloHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    *///?} elif >= 26.1 {
    /*@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;extractChat(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
    private void polyplus$apolloHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    *///?} elif >= 1.21.8 {
    /*@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;renderChat(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private void polyplus$apolloHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "renderChat(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"))
    private void polyplus$apolloHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    *///?}
        ApolloOverlayRenderer.render(graphics);
        ApolloMarkerRenderer.render(graphics);
    }
}
//?} else {
/*import net.minecraft.client.gui.GameGui;
import org.polyfrost.polyplus.client.apollo.ApolloMarkerRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: draws the Apollo overlay after the scoreboard and before chat moves the matrix to the bottom of the screen.
@Mixin(GameGui.class)
public class MixinApolloHud {
    @Inject(
            method = "render(F)V",
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GameGui;renderScoreboardObjective(Lnet/minecraft/scoreboard/ScoreboardObjective;Lnet/minecraft/client/render/Window;)V"),
                    to = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/chat/ChatGui;render(I)V")
            ),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/GlStateManager;pushMatrix()V", ordinal = 0)
    )
    private void polyplus$apolloHud(float tickDelta, CallbackInfo ci) {
        ApolloOverlayRenderer.render(tickDelta);
        ApolloMarkerRenderer.render(tickDelta);
    }
}
*///?}
