package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screen.menu.options.OptionsScreen;
import net.minecraft.client.gui.components.Button;
import org.polyfrost.polyplus.client.gui.VanillaMenuButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(OptionsScreen.class)
public abstract class MixinOptionsScreenButton extends Screen {
    @Inject(method = "init", at = @At("RETURN"))
    private void polyplus$addOneClientButton(CallbackInfo ci) {
        this.buttons.add(VanillaMenuButton.legacyOptionsButton(this.width));
    }

    @WrapMethod(method = "buttonClicked")
    private void polyplus$openOneClientSettings(Button button, Operation<Void> original) {
        if (VanillaMenuButton.onLegacyOptionsButton(button.id)) return;
        original.call(button);
    }
}
*///?}
