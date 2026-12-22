package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.compat.SoundTweaksCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundOptionsScreen.class)
public abstract class MixinSoundOptionsScreen extends OptionsSubScreen {
    @Unique
    private static final int polyplus$ROW_WIDTH = 310;

    protected MixinSoundOptionsScreen(Screen lastScreen, Options options, Component title) {
        super(lastScreen, options, title);
    }

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void polyplus$addSoundTweaksButton(CallbackInfo ci) {
        if (this.list == null || !SoundTweaksCompat.available()) return;
        Button button = Button.builder(Component.translatable(SoundTweaksCompat.BUTTON_KEY), pressed -> SoundTweaksCompat.openFrom(this))
                .tooltip(Tooltip.create(Component.translatable(SoundTweaksCompat.TOOLTIP_KEY)))
                .width(polyplus$ROW_WIDTH)
                .build();
        this.list.addSmall(button, null);
    }
}
//?}
