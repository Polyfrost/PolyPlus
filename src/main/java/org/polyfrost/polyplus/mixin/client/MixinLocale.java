package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.resource.language.Locale;
import org.jspecify.annotations.Nullable;
import org.polyfrost.polyplus.client.gui.pausescreen.ClientTranslationsAccess;
import org.polyfrost.polyplus.client.gui.pausescreen.LegacyTranslations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashMap;
import java.util.Map;

@Mixin(Locale.class)
public class MixinLocale implements ClientTranslationsAccess {
    @Shadow
    Map<String, String> translations;

    @Override
    public @Nullable String polyplus$clientTranslation(String key) {
        return translations instanceof LegacyTranslations tracked ? tracked.client(key) : null;
    }

    // OSL shares this map with vanilla, so the replacement has to be a HashMap
    @SuppressWarnings("NonApiType")
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Maps;newHashMap()Ljava/util/HashMap;"))
    private HashMap<String, String> polyplus$trackClientTranslations(HashMap<String, String> original) {
        return new LegacyTranslations();
    }
}
*///?}
