package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if = 1.8.9 {
/*import net.minecraft.client.sound.SoundPool;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticSoundLibrary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public class MixinCosmeticSoundPool {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void polyplus$cosmeticSound(ResourceLocation id, CallbackInfoReturnable<SoundPool> cir) {
        SoundPool own = CosmeticSoundLibrary.pool(id);
        if (own != null) cir.setReturnValue(own);
    }
}
*///?}
