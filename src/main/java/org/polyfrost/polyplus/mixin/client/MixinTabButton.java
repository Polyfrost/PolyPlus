package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.TabButton;
import org.spongepowered.asm.mixin.Mixin;

//? if = 26.1 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}

//? if < 26.2 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.polyfrost.polyplus.client.gui.MenuPanorama;
*///?}

//? if < 26.1 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

@Mixin(TabButton.class)
public class MixinTabButton {
    //? if < 26.2 {
    /*@Inject(
        //? if >= 26.1 {
        method = "extractMenuBackground",
        //?} else {
        /^method = "renderMenuBackground",
        ^///?}
        at = @At("HEAD"),
        cancellable = true
    )
    private void polyplus$keepPanoramaTabBackground(
        //? if >= 26.1 {
        GuiGraphicsExtractor graphics,
        //?} else {
        /^GuiGraphics graphics,
        ^///?}
        int x, int y, int right, int bottom, CallbackInfo ci
    ) {
        if (MenuPanorama.backdropDrawn()) {
            graphics.fill(x, y, right, bottom, MenuPanorama.LIST_TINT);
            ci.cancel();
        }
    }
    *///?}
}
//?}
