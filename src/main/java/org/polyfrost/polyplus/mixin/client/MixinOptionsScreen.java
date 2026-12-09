package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screen.menu.options.OptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.resource.language.I18n;
import org.polyfrost.polyplus.client.PolyPlusScreensConfig;
import org.polyfrost.polyplus.compat.CeraCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsScreen.class)
public abstract class MixinOptionsScreen extends Screen {
    @Unique
    private static final int[] polyplus$REMOVED_BUTTONS = {107, 104};

    @Unique
    private static final int[] polyplus$GRID_BUTTONS = {110, 106, 101, 100, 102, 103, 105, CeraCompat.SHADER_PACKS_BUTTON_ID, 8675309};

    @Unique
    private static final int polyplus$BROADCAST_BUTTON = 107;

    @Unique
    private static final int polyplus$DONE_BUTTON = 200;

    @Unique
    private static final int polyplus$HEADER = 61;

    @Unique
    private static final int polyplus$FOOTER = 33;

    @Unique
    private static final int polyplus$TITLE_Y = (polyplus$HEADER - (9 + 8 + 20)) / 2;

    @Unique
    private static final int polyplus$TOP_ROW_Y = polyplus$TITLE_Y + 9 + 8;

    @ModifyExpressionValue(method = "render", at = @At(value = "CONSTANT", args = "intValue=15"))
    private int polyplus$modernTitleY(int y) {
        return PolyPlusScreensConfig.getModernOptionsLayout() ? polyplus$TITLE_Y : y;
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void polyplus$removeDeadSettings(CallbackInfo ci) {
        polyplus$addShaderPacksButton();
        if (!PolyPlusScreensConfig.getModernOptionsLayout()) return;
        for (int id : polyplus$REMOVED_BUTTONS) {
            for (int i = 0; i < this.buttons.size(); i++) {
                if (this.buttons.get(i).id == id) {
                    this.buttons.remove(i);
                    break;
                }
            }
        }

        for (ButtonWidget button : this.buttons) {
            if (button.y == this.height / 6 - 12) {
                button.x += button.x < this.width / 2 ? 1 : -1;
                button.y = polyplus$TOP_ROW_Y;
            }
        }

        int count = 0;
        for (ButtonWidget button : this.buttons) {
            for (int id : polyplus$GRID_BUTTONS) {
                if (button.id == id) count++;
            }
        }
        int gridTop = Math.min(polyplus$HEADER + 30, this.height - polyplus$FOOTER - 24 * ((count + 1) / 2));

        int slot = 0;
        for (int id : polyplus$GRID_BUTTONS) {
            for (ButtonWidget button : this.buttons) {
                if (button.id != id) continue;
                button.x = this.width / 2 - 154 + slot % 2 * 158;
                button.y = gridTop + 24 * (slot / 2);
                slot++;
                break;
            }
        }

        for (ButtonWidget button : this.buttons) {
            if (button.id == polyplus$DONE_BUTTON) {
                button.y = this.height - polyplus$FOOTER + (polyplus$FOOTER - 20) / 2;
                break;
            }
        }
    }

    @Inject(method = "buttonClicked", at = @At("HEAD"))
    private void polyplus$openShaderPacks(ButtonWidget button, CallbackInfo ci) {
        if (button.id != CeraCompat.SHADER_PACKS_BUTTON_ID || !button.active) return;
        Screen screen = CeraCompat.shaderPacksScreen(this);
        if (screen != null) this.minecraft.openScreen(screen);
    }

    @Unique
    private void polyplus$addShaderPacksButton() {
        if (!CeraCompat.hasShaderPacks()) return;
        int x = this.width / 2 + 5;
        int y = this.height / 6 + 72 - 6;
        for (int i = 0; i < this.buttons.size(); i++) {
            ButtonWidget button = this.buttons.get(i);
            if (button.id == polyplus$BROADCAST_BUTTON) {
                x = button.x;
                y = button.y;
                this.buttons.remove(i);
                break;
            }
        }
        this.buttons.add(new ButtonWidget(CeraCompat.SHADER_PACKS_BUTTON_ID, x, y, 150, 20, I18n.translate("polyplus.options.shaderPacks")));
    }
}
*///?}
