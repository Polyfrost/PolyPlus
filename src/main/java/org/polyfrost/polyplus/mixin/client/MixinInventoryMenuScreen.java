package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Options;
import org.polyfrost.polyplus.PolyPlusEntrypoint;
import org.polyfrost.polyplus.client.gui.ClientWatermark;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(AbstractContainerScreen.class)
public abstract class MixinInventoryMenuScreen {
    @ModifyExpressionValue(method = "keyPressed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;hasControlDown()Z"))
    private boolean polyplus$dropStackModifier(boolean controlDown) {
        return controlDown || Options.isPressed(PolyPlusEntrypoint.dropModifier);
    }

    @WrapMethod(method = "mouseClicked")
    private void polyplus$pressWatermark(int mouseX, int mouseY, int button, Operation<Void> original) {
        if (button == 0 && ClientWatermark.onPress()) return;
        original.call(mouseX, mouseY, button);
    }

    @WrapMethod(method = "mouseReleased")
    private void polyplus$releaseWatermark(int mouseX, int mouseY, int button, Operation<Void> original) {
        if (button == 0 && ClientWatermark.onRelease()) return;
        original.call(mouseX, mouseY, button);
    }
}
*///?}
