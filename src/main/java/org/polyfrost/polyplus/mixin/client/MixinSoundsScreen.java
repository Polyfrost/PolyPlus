package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.menu.options.SoundsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.SoundCategory;
import org.polyfrost.polyplus.compat.SoundTweaksCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SoundsScreen.class, priority = 1100)
public abstract class MixinSoundsScreen extends Screen {
    @Unique
    private static final int polyplus$SOUNDTWEAKS_BUTTON = 0x504C5555;
    @Unique
    private static final int polyplus$DONE_BUTTON = 200;
    @Unique
    private static final int polyplus$ROW_HEIGHT = 24;

    @Unique
    private ButtonWidget polyplus$soundTweaksButton;

    @Inject(method = "init", at = @At("TAIL"))
    private void polyplus$addSoundTweaksButton(CallbackInfo ci) {
        polyplus$soundTweaksButton = null;
        if (!SoundTweaksCompat.available()) return;
        polyplus$soundTweaksButton = new ButtonWidget(polyplus$SOUNDTWEAKS_BUTTON, this.width / 2 - 155, 0, 310, 20, I18n.translate(SoundTweaksCompat.BUTTON_KEY));
        this.buttons.add(polyplus$soundTweaksButton);
        polyplus$placeSoundTweaksButton();
    }

    @Unique
    private void polyplus$placeSoundTweaksButton() {
        ButtonWidget own = polyplus$soundTweaksButton;
        if (own == null) return;
        int y = this.height / 6 - 12 + polyplus$ROW_HEIGHT * (1 + SoundCategory.values().length / 2);
        ButtonWidget done = null;
        for (ButtonWidget button : this.buttons) {
            if (button == own || !button.visible) continue;
            if (button.id == polyplus$DONE_BUTTON) {
                done = button;
            } else if (polyplus$sharesColumn(own, button)) {
                y = Math.max(y, button.y + polyplus$ROW_HEIGHT);
            }
        }
        if (done != null && done.y >= y + polyplus$ROW_HEIGHT) {
            own.y = y;
            return;
        }
        int bottom = this.height - polyplus$ROW_HEIGHT;
        if (y + polyplus$ROW_HEIGHT > bottom) y = Math.max(0, bottom - polyplus$ROW_HEIGHT);
        own.y = y;
        if (done != null) done.y = Math.max(done.y, y + polyplus$ROW_HEIGHT);
    }

    @Unique
    private static boolean polyplus$sharesColumn(ButtonWidget own, ButtonWidget other) {
        return other.x < own.x + own.getWidth() && other.x + other.getWidth() > own.x;
    }

    @Inject(method = "buttonClicked", at = @At("HEAD"))
    private void polyplus$openSoundTweaks(ButtonWidget button, CallbackInfo ci) {
        if (button.active && button.id == polyplus$SOUNDTWEAKS_BUTTON) SoundTweaksCompat.openFrom(this);
    }
}
*///?}
