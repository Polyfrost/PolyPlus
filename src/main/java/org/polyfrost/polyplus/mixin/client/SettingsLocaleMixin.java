package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import java.util.List;
import net.minecraft.client.resource.language.Locale;
import net.minecraft.client.resource.manager.ResourceManager;
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsLegacyOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Locale.class)
public class SettingsLocaleMixin {
    @Inject(method = "reload", at = @At("TAIL"))
    private void polyplus$bumpLanguageRevision(ResourceManager resourceManager, List<String> languages, CallbackInfo ci) {
        SettingsLegacyOptions.languageRevision++;
    }
}
*///?}
