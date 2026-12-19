package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.polyplus.client.gui.MainMenuReplacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

@Mixin(GenericMessageScreen.class)
public class MixinGenericMessageScreen {
    @WrapMethod(
            //? if >= 26.1 {
            method = "extractBackground"
            //?} else {
            /*method = "renderBackground"
            *///?}
    )
    private void polyplus$inline$darkJoinLeaveBackground(
            //? if >= 26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphics graphics,
            *///?}
        //? if < 26.4
        //int mouseX, int mouseY, float tickDelta,
            Operation<Void> original
    ) {
        if (MainMenuReplacement.enabled() && Minecraft.getInstance().level == null) {
            Screen self = (Screen) (Object) this;
            graphics.fill(0, 0, self.width, self.height, 0xFF0B1013);
            return;
        }
        //? if >= 26.4 {
        original.call(graphics);
        //?} else
        /*original.call(graphics, mouseX, mouseY, tickDelta);*/
    }
}
//?}
