package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.Options;
import org.polyfrost.polyplus.client.features.PylonRawInput;
import org.polyfrost.polyplus.client.features.SensitivityConverter;
import org.polyfrost.polyplus.client.gui.SensitivityConverterScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(KeyBindsScreen.class)
public abstract class MixinControlsOptionsScreen extends Screen {
    @Unique
    private static final int polyplus$CONVERT_BUTTON = 8675310;

    @Shadow
    private Options options;

    @Inject(method = "init", at = @At("RETURN"))
    private void polyplus$addConvertButton(CallbackInfo ci) {
        if (PylonRawInput.isAvailable()) {
            this.buttons.add(new Button(polyplus$CONVERT_BUTTON, this.width / 2 + 5, 18 + 24, 150, 20, polyplus$rawInputLabel()));
            return;
        }
        if (!SensitivityConverter.INSTANCE.isWindows()) return;
        this.buttons.add(new Button(polyplus$CONVERT_BUTTON, this.width / 2 + 5, 18 + 24, 150, 20, "Convert Sensitivity..."));
    }

    @WrapMethod(method = "buttonClicked")
    private void polyplus$openConverter(Button button, Operation<Void> original) {
        if (button.id != polyplus$CONVERT_BUTTON) {
            original.call(button);
            return;
        }

        if (PylonRawInput.isAvailable()) {
            PylonRawInput.setEnabled(!PylonRawInput.getEnabled());
            button.message = polyplus$rawInputLabel();
            return;
        }
        this.minecraft.setScreen(new SensitivityConverterScreen(this, this.options));
    }

    @Unique
    private static String polyplus$rawInputLabel() {
        return "Raw Input: " + (PylonRawInput.getEnabled() ? "ON" : "OFF");
    }
}
*///?}
