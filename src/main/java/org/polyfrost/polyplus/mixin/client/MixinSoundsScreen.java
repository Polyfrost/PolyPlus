package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screen.menu.options.SoundsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundSource;
import org.polyfrost.polyplus.compat.SoundTweaksCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundsScreen.class)
public abstract class MixinSoundsScreen extends Screen {
    @Unique
    private static final int polyplus$SOUNDTWEAKS_BUTTON = 0x504C5555;

    @Inject(method = "init", at = @At("TAIL"))
    private void polyplus$addSoundTweaksButton(CallbackInfo ci) {
        if (!SoundTweaksCompat.available()) return;
        int row = 1 + SoundSource.values().length / 2;
        this.buttons.add(new Button(polyplus$SOUNDTWEAKS_BUTTON, this.width / 2 - 155, this.height / 6 - 12 + 24 * row, 310, 20, I18n.get(SoundTweaksCompat.BUTTON_KEY)));
    }

    @Inject(method = "buttonClicked", at = @At("HEAD"))
    private void polyplus$openSoundTweaks(Button button, CallbackInfo ci) {
        if (button.active && button.id == polyplus$SOUNDTWEAKS_BUTTON) SoundTweaksCompat.openFrom(this);
    }
}
*///?}
