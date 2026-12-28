package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.Options;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(Options.class)
public abstract class MixinGameOptions {
    @Unique
    private static final String polyplus$STREAM_CATEGORY = "key.categories.stream";

    @Shadow
    public KeyMapping[] keyMappings;

    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Ljava/io/File;)V", at = @At("RETURN"))
    private void polyplus$removeStreamKeys(CallbackInfo ci) {
        List<KeyMapping> kept = new ArrayList<>(this.keyMappings.length);
        for (KeyMapping binding : this.keyMappings) {
            if (polyplus$STREAM_CATEGORY.equals(binding.getCategory())) {
                binding.setKeyCode(0);
            } else {
                kept.add(binding);
            }
        }
        this.keyMappings = kept.toArray(new KeyMapping[0]);
        KeyMapping.getCategories().remove(polyplus$STREAM_CATEGORY);
    }
}
*///?}
