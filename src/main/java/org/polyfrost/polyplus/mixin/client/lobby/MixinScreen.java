package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Screen.class)
public class MixinScreen {
    //? if >= 26.4 {
    @WrapMethod(method = "extractPanorama")
    private void polyplus$inline$keepLobbyBackdrop(GuiGraphicsExtractor graphics, Operation<Void> original) {
        if (!LobbyScene.showing()) original.call(graphics);
    }
    //?} elif >= 26.1 {
    /*@WrapMethod(method = "extractPanorama")
    private void polyplus$inline$keepLobbyBackdrop(GuiGraphicsExtractor graphics, float partialTick, Operation<Void> original) {
        if (!LobbyScene.showing()) original.call(graphics, partialTick);
    }
    *///?} else {
    /*@WrapMethod(method = "renderPanorama")
    private void polyplus$inline$keepLobbyBackdrop(GuiGraphics graphics, float partialTick, Operation<Void> original) {
        if (!LobbyScene.showing()) original.call(graphics, partialTick);
    }
    *///?}
}
//?}
