package org.polyfrost.polyplus.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.sounds.SoundEngineExecutor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngineExecutor.class)
public class MixinSoundEngineExecutor {
    //? if >= 1.21.10 {
    @WrapOperation(method = "shutDown", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;interrupt()V", ordinal = 0))
    //?} else {
    /*@WrapOperation(method = "flush", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;interrupt()V", ordinal = 0))
    *///?}
    private void polyplus$unparkInsteadOfInterrupt(Thread thread, Operation<Void> original) {
        LockSupport.unpark(thread);
    }
}
