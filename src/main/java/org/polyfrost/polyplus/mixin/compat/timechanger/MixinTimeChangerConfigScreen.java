package org.polyfrost.polyplus.mixin.compat.timechanger;

//? if >= 1.21.8 {
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@IfModLoaded("timechanger")
@Pseudo
@Mixin(targets = "at.alex.timechanger.config.gui.ConfigScreen", remap = false)
public class MixinTimeChangerConfigScreen {
    @ModifyArg(
            method = {"init", "method_25426"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/OptionInstance;createButton(Lnet/minecraft/client/Options;III)Lnet/minecraft/client/gui/components/AbstractWidget;",
                    remap = true
            ),
            index = 0,
            remap = false,
            require = 0,
            expect = 0
    )
    private Options polyplus$nonNullOptions(Options options) {
        return options != null ? options : Minecraft.getInstance().options;
    }
}
//?}
