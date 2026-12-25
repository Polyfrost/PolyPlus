package org.polyfrost.polyplus.mixin.client.cosmetics;

import org.polyfrost.polyplus.client.cosmetics.render.CosmeticSoundLibrary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if > 1.8.9 {
import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.client.sounds.SoundBufferLibrary;

import java.util.concurrent.CompletableFuture;
//?} else {
/*import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.ResourceLocation;

import java.net.URL;
*///?}

//? if >= 1.21.11 {
import net.minecraft.resources.Identifier;
//?} elif > 1.8.9 {
/*import net.minecraft.resources.ResourceLocation;
*///?}

//? if > 1.8.9 {
@Mixin(SoundBufferLibrary.class)
//?} else {
/*@Mixin(SoundEngine.class)
*///?}
public class MixinCosmeticSounds {
    //? if > 1.8.9 {
    @Inject(method = "getCompleteBuffer", at = @At("HEAD"), cancellable = true)
    //? if >= 1.21.11 {
    private void polyplus$cosmeticSound(Identifier path, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> cir) {
    //?} else {
    /*private void polyplus$cosmeticSound(ResourceLocation path, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> cir) {
    *///?}
        CompletableFuture<SoundBuffer> own = CosmeticSoundLibrary.buffer(path);
        if (own != null) cir.setReturnValue(own);
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void polyplus$clearCosmeticSounds(CallbackInfo ci) {
        CosmeticSoundLibrary.clearBuffers();
    }
    //?} else {
    /*@Inject(method = "play", at = @At("HEAD"))
    private void polyplus$loadMonoCosmeticSound(SoundInstance sound, CallbackInfo ci) {
        CosmeticSoundLibrary.loadMono((SoundEngine) (Object) this, sound.getLocation());
    }

    @Inject(method = "getSoundUrl", at = @At("HEAD"), cancellable = true)
    private static void polyplus$cosmeticSoundUrl(ResourceLocation path, CallbackInfoReturnable<URL> cir) {
        URL own = CosmeticSoundLibrary.url(path);
        if (own != null) cir.setReturnValue(own);
    }
    *///?}
}
