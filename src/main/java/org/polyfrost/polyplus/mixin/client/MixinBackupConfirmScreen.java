package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackupConfirmScreen.class)
public class MixinBackupConfirmScreen {
    @Shadow
    @Final
    @Mutable
    private Runnable onCancel;

    @Shadow
    @Final
    @Mutable
    protected BackupConfirmScreen.Listener onProceed;

    @Unique
    private boolean polyplus$guarded;

    @Unique
    private boolean polyplus$answered;

    @Inject(method = "<init>*", at = @At("RETURN"))
    private void polyplus$answerOnce(CallbackInfo ci) {
        if (polyplus$guarded) return;
        polyplus$guarded = true;
        Runnable cancel = onCancel;
        BackupConfirmScreen.Listener proceed = onProceed;
        onCancel = () -> {
            if (polyplus$claim()) cancel.run();
        };
        onProceed = (backup, eraseCache) -> {
            if (polyplus$claim()) proceed.proceed(backup, eraseCache);
        };
    }

    @Unique
    private boolean polyplus$claim() {
        if (polyplus$answered) return false;
        polyplus$answered = true;
        return true;
    }
}
//?}
